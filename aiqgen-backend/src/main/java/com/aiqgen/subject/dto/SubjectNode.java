package com.aiqgen.subject.dto;

import lombok.Data;

/**
 * 学科树节点（教师端浏览/出题选择用）
 */
@Data
public class SubjectNode {

    private Long id;
    private String name;
    private String code;
    /** platform 平台公共 / private 空间私有 */
    private String scope;
    private java.util.List<ChapterNode> chapters = new java.util.ArrayList<>();
}
