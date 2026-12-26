package com.aiqgen.generate.dto;

import com.aiqgen.generate.entity.GenerateRecord;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 生成记录视图（列表）
 */
@Data
public class RecordVO {

    private Long id;
    private String businessType;
    private Long subjectId;
    private Integer questionCount;
    private Integer successCount;
    private String status;
    private String errorMsg;
    private Integer durationMs;
    private String model;
    private LocalDateTime createdAt;

    public static RecordVO from(GenerateRecord r) {
        RecordVO vo = new RecordVO();
        vo.id = r.getId();
        vo.businessType = r.getBusinessType();
        vo.subjectId = r.getSubjectId();
        vo.questionCount = r.getQuestionCount();
        vo.successCount = r.getSuccessCount();
        vo.status = r.getStatus();
        vo.errorMsg = r.getErrorMsg();
        vo.durationMs = r.getDurationMs();
        vo.model = r.getModel();
        vo.createdAt = r.getCreatedAt();
        return vo;
    }
}
