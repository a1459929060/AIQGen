package com.aiqgen.subject.dto;

import com.aiqgen.subject.entity.KnowledgePoint;
import lombok.Data;

/**
 * 知识点检索视图（出题时按学科/章节/关键字检索）
 */
@Data
public class KnowledgePointVO {

    private Long id;
    private Long chapterId;
    private Long subjectId;
    private String name;
    private String description;

    public static KnowledgePointVO from(KnowledgePoint kp) {
        KnowledgePointVO vo = new KnowledgePointVO();
        vo.id = kp.getId();
        vo.chapterId = kp.getChapterId();
        vo.subjectId = kp.getSubjectId();
        vo.name = kp.getName();
        vo.description = kp.getDescription();
        return vo;
    }
}
