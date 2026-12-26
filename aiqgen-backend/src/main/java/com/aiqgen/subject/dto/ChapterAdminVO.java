package com.aiqgen.subject.dto;

import lombok.Data;

/**
 * 管理端章节视图
 */
@Data
public class ChapterAdminVO {

    private Long id;
    private Long subjectId;
    private String name;
    private Integer sort;
    /** platform 平台公共（只读）/ private 空间私有 */
    private String scope;

    public static ChapterAdminVO of(Long id, Long subjectId, String name, Integer sort, String scope) {
        ChapterAdminVO vo = new ChapterAdminVO();
        vo.id = id;
        vo.subjectId = subjectId;
        vo.name = name;
        vo.sort = sort;
        vo.scope = scope;
        return vo;
    }
}
