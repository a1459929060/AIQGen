package com.aiqgen.auth.dto;

import com.aiqgen.auth.entity.Team;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 空间（团队/个人）视图
 */
@Data
public class TeamVO {

    private Long id;
    private String name;
    private String code;
    private String type;
    private Long ownerId;
    private String status;
    private LocalDateTime createdAt;

    public static TeamVO from(Team t) {
        TeamVO vo = new TeamVO();
        vo.id = t.getId();
        vo.name = t.getName();
        vo.code = t.getCode();
        vo.type = t.getType();
        vo.ownerId = t.getOwnerId();
        vo.status = t.getStatus();
        vo.createdAt = t.getCreatedAt();
        return vo;
    }
}
