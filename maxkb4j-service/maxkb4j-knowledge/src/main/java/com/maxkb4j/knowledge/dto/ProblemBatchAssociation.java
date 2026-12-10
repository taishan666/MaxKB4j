package com.maxkb4j.knowledge.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

import java.util.List;

@Data
public class ProblemBatchAssociation {
    @JsonAlias("paragraph_list")
    private List<Paragraph> paragraphList;
    @JsonAlias("problem_id_list")
    private List<String> problemIdList;

    @Data
    public static class Paragraph {
        private String documentId;
        private String paragraphId;
    }
}
