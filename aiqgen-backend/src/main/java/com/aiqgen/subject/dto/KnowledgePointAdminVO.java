package com.aiqgen.subject.dto;

import com.aiqgen.subject.entity.KnowledgePoint;
import lombok.Data;

/**
 * 管理端知识点视图
 */
@Data
public class KnowledgePointAdminVO {

    private Long id;
    private Long chapterId;
    private Long subjectId;
    private String name;
    private String description;
    private Integer sort;
    /** platform 平台公共（只读）/ private 空间私有 */
    private String scope;

    public static KnowledgePointAdminVO from(KnowledgePoint kp, String scope) {
        KnowledgePointAdminVO vo = new KnowledgePointAdminVO();
        vo.id = kp.getId();
        vo.chapterId = kp.getChapterId();
        vo.subjectId = kp.getSubjectId();
        vo.name = kp.getName();
        vo.description = kp.getDescription();
        vo.sort = kp.getSort();
        vo.scope = scope;
        return vo;
    }
}
