package com.aiqgen.auth.service;

import com.aiqgen.auth.dto.*;
import com.aiqgen.auth.entity.SysUser;
import com.aiqgen.auth.entity.Team;
import com.aiqgen.auth.mapper.SysUserMapper;
import com.aiqgen.auth.mapper.TeamMapper;
import com.aiqgen.auth.support.JwtUtil;
import com.aiqgen.common.context.LoginUser;
import com.aiqgen.common.context.SecurityUtils;
import com.aiqgen.common.enums.ErrorCode;
import com.aiqgen.common.exception.BizException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.LocalDateTime;

/**
 * 认证服务：注册三入口 / 登录 / 当前信息 / 改资料 / 改密码
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final SysUserMapper userMapper;
    private final TeamMapper teamMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Transactional
    public LoginResponse register(RegisterRequest req) {
        String type = req.getRegisterType();
        checkUsernameUnique(req.getUsername());

        SysUser user = new SysUser();
        user.setUsername(req.getUsername());
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setRealName(req.getRealName());
        user.setEmail(req.getEmail());
        user.setPhone(req.getPhone());

        Team team;
        switch (type) {
            case "personal" -> {
                team = newTeam(req.getRealName(), "personal");
                teamMapper.insert(team);
                user.setTeamId(team.getId());
                user.setRole("admin");
                user.setStatus("active");
            }
            case "create-team" -> {
                if (!StringUtils.hasText(req.getTeamName())) {
                    throw new BizException(ErrorCode.PARAM_ERROR, "创建团队时团队名称不能为空");
                }
                team = newTeam(req.getTeamName(), "team");
                teamMapper.insert(team);
                user.setTeamId(team.getId());
                user.setRole("admin");
                user.setStatus("active");
            }
            case "join-team" -> {
                if (!StringUtils.hasText(req.getInviteCode())) {
                    throw new BizException(ErrorCode.PARAM_ERROR, "加入团队时邀请码不能为空");
                }
                team = teamMapper.selectOne(new LambdaQueryWrapper<Team>()
                        .eq(Team::getCode, req.getInviteCode()));
                if (team == null) {
                    throw new BizException(ErrorCode.NOT_FOUND, "邀请码不存在，请与团队管理员确认");
                }
                if (!"team".equals(team.getType())) {
                    throw new BizException(ErrorCode.PARAM_ERROR, "该邀请码不属于团队空间");
                }
                user.setTeamId(team.getId());
                user.setRole("teacher");
                user.setStatus("pending");
            }
            default -> throw new BizException(ErrorCode.PARAM_ERROR, "注册方式不合法");
        }

        userMapper.insert(user);
        if (!"join-team".equals(type)) {
            team.setOwnerId(user.getId());
            teamMapper.updateById(team);
        }
        // 加入团队：注册后为待审核状态，不签发 token（审核通过后通过登录获取）
        if ("join-team".equals(type)) {
            return LoginResponse.of(null, UserVO.from(user), TeamVO.from(team));
        }
        return LoginResponse.of(jwtUtil.generate(toLoginUser(user)), UserVO.from(user), TeamVO.from(team));
    }

    public LoginResponse login(LoginRequest req) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, req.getUsername()));
        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        if ("disabled".equals(user.getStatus())) {
            throw new BizException(ErrorCode.FORBIDDEN, "账号已被禁用，请联系团队管理员");
        }
        if ("pending".equals(user.getStatus())) {
            throw new BizException(ErrorCode.FORBIDDEN, "账号待团队管理员审核，请稍后再试");
        }
        Team team = teamMapper.selectById(user.getTeamId());

        SysUser update = new SysUser();
        update.setId(user.getId());
        update.setLastLoginAt(LocalDateTime.now());
        userMapper.updateById(update);
        user.setLastLoginAt(update.getLastLoginAt());

        return LoginResponse.of(jwtUtil.generate(toLoginUser(user)), UserVO.from(user), TeamVO.from(team));
    }

    public MeVO me() {
        LoginUser current = SecurityUtils.getCurrentUser();
        SysUser user = userMapper.selectById(current.getUserId());
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        Team team = teamMapper.selectById(user.getTeamId());
        MeVO vo = new MeVO();
        vo.setUser(UserVO.from(user));
        vo.setTeam(TeamVO.from(team));
        return vo;
    }

    public void updateProfile(ProfileUpdateRequest req) {
        LoginUser current = SecurityUtils.getCurrentUser();
        SysUser update = new SysUser();
        update.setId(current.getUserId());
        update.setRealName(req.getRealName());
        update.setEmail(req.getEmail());
        update.setPhone(req.getPhone());
        userMapper.updateById(update);
    }

    public void changePassword(ChangePasswordRequest req) {
        LoginUser current = SecurityUtils.getCurrentUser();
        SysUser user = userMapper.selectById(current.getUserId());
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        if (!passwordEncoder.matches(req.getOldPassword(), user.getPassword())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "原密码不正确");
        }
        SysUser update = new SysUser();
        update.setId(user.getId());
        update.setPassword(passwordEncoder.encode(req.getNewPassword()));
        userMapper.updateById(update);
    }

    // ---------------- 私有方法 ----------------

    private void checkUsernameUnique(String username) {
        Long count = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username));
        if (count > 0) {
            throw new BizException(ErrorCode.CONFLICT, "用户名已存在，请更换一个未注册过的用户名后重试");
        }
    }

    private Team newTeam(String name, String type) {
        Team team = new Team();
        team.setName(name);
        team.setType(type);
        team.setStatus("active");
        team.setCode(generateUniqueCode());
        return team;
    }

    private String generateUniqueCode() {
        SecureRandom random = new SecureRandom();
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder(8);
            for (int i = 0; i < 8; i++) {
                sb.append(CODE_CHARS.charAt(random.nextInt(CODE_CHARS.length())));
            }
            String code = sb.toString();
            Long count = teamMapper.selectCount(new LambdaQueryWrapper<Team>().eq(Team::getCode, code));
            if (count == 0) {
                return code;
            }
        }
        throw new BizException(ErrorCode.SYSTEM_ERROR, "邀请码生成失败，请重试");
    }

    private LoginUser toLoginUser(SysUser user) {
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(user.getId());
        loginUser.setUsername(user.getUsername());
        loginUser.setRole(user.getRole());
        loginUser.setTeamId(user.getTeamId());
        return loginUser;
    }
}
