package com.aiqgen.auth.controller;

import com.aiqgen.auth.dto.*;
import com.aiqgen.auth.service.TeamAdminService;
import com.aiqgen.common.result.PageResult;
import com.aiqgen.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 团队管理接口（仅 admin：团队管理员 / 个人用户管理自己的个人空间）
 */
@Tag(name = "团队管理", description = "团队信息、邀请码与成员管理（管理员）")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class TeamAdminController {

    private final TeamAdminService teamAdminService;

    @Operation(summary = "团队信息（含邀请码）")
    @GetMapping("/team")
    public Result<TeamVO> getTeam() {
        return Result.ok(teamAdminService.getTeam());
    }

    @Operation(summary = "修改团队信息")
    @PutMapping("/team")
    public Result<Void> updateTeam(@Valid @RequestBody TeamUpdateRequest req) {
        teamAdminService.updateTeam(req);
        return Result.ok();
    }

    @Operation(summary = "重置邀请码")
    @PutMapping("/team/invite-code")
    public Result<TeamVO> resetInviteCode() {
        return Result.ok(teamAdminService.resetInviteCode());
    }

    @Operation(summary = "成员分页列表")
    @GetMapping("/users")
    public Result<PageResult<UserVO>> pageUsers(@RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "10") int size) {
        return Result.ok(teamAdminService.pageUsers(keyword, status, page, size));
    }

    @Operation(summary = "新增教师账户（直接启用）")
    @PostMapping("/users")
    public Result<UserVO> createUser(@Valid @RequestBody AdminUserCreateRequest req) {
        return Result.ok(teamAdminService.createUser(req));
    }

    @Operation(summary = "修改成员资料")
    @PutMapping("/users/{id}")
    public Result<Void> updateUser(@PathVariable Long id, @Valid @RequestBody AdminUserUpdateRequest req) {
        teamAdminService.updateUser(id, req);
        return Result.ok();
    }

    @Operation(summary = "成员状态（审核通过 / 启用 / 禁用）")
    @PutMapping("/users/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody UserStatusRequest req) {
        teamAdminService.updateStatus(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除成员（软删）")
    @DeleteMapping("/users/{id}")
    public Result<Void> deleteUser(@PathVariable Long id) {
        teamAdminService.deleteUser(id);
        return Result.ok();
    }
}
