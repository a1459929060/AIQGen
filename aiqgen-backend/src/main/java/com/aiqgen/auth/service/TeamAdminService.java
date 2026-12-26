package com.aiqgen.auth.service;

import com.aiqgen.auth.dto.*;
import com.aiqgen.auth.entity.SysUser;
import com.aiqgen.auth.entity.Team;
import com.aiqgen.auth.mapper.SysUserMapper;
import com.aiqgen.auth.mapper.TeamMapper;
import com.aiqgen.common.context.LoginUser;
import com.aiqgen.common.context.SecurityUtils;
import com.aiqgen.common.enums.ErrorCode;
import com.aiqgen.common.exception.BizException;
import com.aiqgen.common.result.PageResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;

/**
 * 团队管理服务（团队信息/邀请码/成员管理，仅 admin：团队管理员或个人用户）
 * 多租户隔离由 MyBatis-Plus 租户插件对 sys_user 自动追加 team_id 完成。
 */
@Service
@RequiredArgsConstructor
public class TeamAdminService {

    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final TeamMapper teamMapper;
    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public TeamVO getTeam() {
        Team team = currentTeam();
        return TeamVO.from(team);
    }

    public void updateTeam(TeamUpdateRequest req) {
        Team team = currentTeam();
        Team update = new Team();
        update.setId(team.getId());
        update.setName(req.getName());
        teamMapper.updateById(update);
    }

    public TeamVO resetInviteCode() {
        Team team = currentTeam();
        Team update = new Team();
        update.setId(team.getId());
        update.setCode(generateUniqueCode());
        teamMapper.updateById(update);
        team.setCode(update.getCode());
        return TeamVO.from(team);
    }

    public PageResult<UserVO> pageUsers(String keyword, String status, int page, int size) {
        LoginUser current = SecurityUtils.getCurrentUser();
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getTeamId, current.getTeamId())
                .eq(StringUtils.hasText(status), SysUser::getStatus, status)
                .and(StringUtils.hasText(keyword), w -> w
                        .like(SysUser::getUsername, keyword)
                        .or()
                        .like(SysUser::getRealName, keyword))
                .orderByDesc(SysUser::getCreatedAt);
        Page<SysUser> p = userMapper.selectPage(new Page<>(page, size), wrapper);
        PageResult<UserVO> result = new PageResult<>();
        result.setList(p.getRecords().stream().map(UserVO::from).toList());
        result.setTotal(p.getTotal());
        result.setPage((int) p.getCurrent());
        result.setSize((int) p.getSize());
        return result;
    }

    public UserVO createUser(AdminUserCreateRequest req) {
        LoginUser current = SecurityUtils.getCurrentUser();
        Long count = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, req.getUsername()));
        if (count > 0) {
            throw new BizException(ErrorCode.CONFLICT, "用户名已存在");
        }
        SysUser user = new SysUser();
        user.setTeamId(current.getTeamId());
        user.setUsername(req.getUsername());
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setRealName(req.getRealName());
        user.setEmail(req.getEmail());
        user.setPhone(req.getPhone());
        user.setRole("teacher");
        user.setStatus("active");
        userMapper.insert(user);
        return UserVO.from(user);
    }

    public void updateUser(Long id, AdminUserUpdateRequest req) {
        SysUser target = mustFindUser(id);
        SysUser update = new SysUser();
        update.setId(target.getId());
        update.setRealName(req.getRealName());
        update.setEmail(req.getEmail());
        update.setPhone(req.getPhone());
        userMapper.updateById(update);
    }

    public void updateStatus(Long id, UserStatusRequest req) {
        LoginUser current = SecurityUtils.getCurrentUser();
        if (current.getUserId().equals(id)) {
            throw new BizException(ErrorCode.CONFLICT, "不能修改自己的状态");
        }
        SysUser target = mustFindUser(id);
        if ("admin".equals(target.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN, "不能修改管理员的账号状态");
        }
        SysUser update = new SysUser();
        update.setId(target.getId());
        update.setStatus(req.getStatus());
        userMapper.updateById(update);
    }

    public void deleteUser(Long id) {
        LoginUser current = SecurityUtils.getCurrentUser();
        if (current.getUserId().equals(id)) {
            throw new BizException(ErrorCode.CONFLICT, "不能删除自己");
        }
        SysUser target = mustFindUser(id);
        if ("admin".equals(target.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN, "不能删除管理员账号");
        }
        userMapper.deleteById(target.getId());
    }

    // ---------------- 私有方法 ----------------

    private Team currentTeam() {
        LoginUser current = SecurityUtils.getCurrentUser();
        Team team = teamMapper.selectById(current.getTeamId());
        if (team == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "空间不存在");
        }
        return team;
    }

    private SysUser mustFindUser(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "成员不存在");
        }
        return user;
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
}
