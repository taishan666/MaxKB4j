package com.maxkb4j.knowledge.dto;

import lombok.Data;

import java.util.List;

@Data
public class ProblemBatchAssociation {
    private List<Paragraph> paragraphList;
    private List<String> problemIdList;

    @Data
    public static class Paragraph {
        private String documentId;
        private String paragraphId;
    }
}
