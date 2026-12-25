package com.maxkb4j.knowledge.vo;

import com.maxkb4j.knowledge.dto.DocStrategy;
import com.maxkb4j.knowledge.dto.ParagraphSplit;
import lombok.Data;

import java.util.List;

@Data
public class DocumentSegmentVO {

    private String name;

    private List<ParagraphSplit> content;

    private String sourceFileId;

    private DocStrategy docStrategy;
}
