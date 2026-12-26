package com.aiqgen.paper.dto;

import com.aiqgen.paper.entity.Paper;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 试卷列表视图
 */
@Data
public class PaperVO {

    private Long id;
    private String title;
    private String description;
    private BigDecimal totalScore;
    private String status;
    private Long creatorId;
    private String creatorName;
    private Integer questionCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static PaperVO from(Paper p) {
        PaperVO vo = new PaperVO();
        vo.id = p.getId();
        vo.title = p.getTitle();
        vo.description = p.getDescription();
        vo.totalScore = p.getTotalScore();
        vo.status = p.getStatus();
        vo.creatorId = p.getCreatorId();
        vo.createdAt = p.getCreatedAt();
        vo.updatedAt = p.getUpdatedAt();
        return vo;
    }
}
