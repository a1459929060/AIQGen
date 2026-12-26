package com.aiqgen.subject.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 章节树节点
 */
@Data
public class ChapterNode {

    private Long id;
    private String name;
    private List<KnowledgePointNode> knowledgePoints = new ArrayList<>();
}
