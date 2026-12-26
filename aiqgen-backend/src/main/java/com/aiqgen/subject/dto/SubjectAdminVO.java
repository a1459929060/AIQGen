package com.aiqgen.subject.dto;

import com.aiqgen.subject.entity.Subject;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端学科视图
 */
@Data
public class SubjectAdminVO {

    private Long id;
    private String name;
    private String code;
    private Integer sort;
    private Integer enabled;
    /** platform 平台公共（只读）/ private 空间私有 */
    private String scope;
    private LocalDateTime createdAt;

    public static SubjectAdminVO from(Subject s) {
        SubjectAdminVO vo = new SubjectAdminVO();
        vo.id = s.getId();
        vo.name = s.getName();
        vo.code = s.getCode();
        vo.sort = s.getSort();
        vo.enabled = s.getEnabled();
        vo.scope = s.getTeamId() == null ? "platform" : "private";
        vo.createdAt = s.getCreatedAt();
        return vo;
    }
}
