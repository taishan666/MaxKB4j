package com.maxkb4j.knowledge.service;

import com.maxkb4j.common.domain.dto.KeyAndValue;
import com.maxkb4j.knowledge.dto.ParagraphSimple;

import java.util.List;

public interface IDocumentSplitApi {

    List<ParagraphSimple> split(String docText, String[] patterns, Integer limit,Integer childLength, Boolean autoClean);

    default List<ParagraphSimple> split(String docText, String[] patterns, Integer limit, Boolean autoClean) {
        return split(docText, patterns, limit, null, autoClean);
    }

    List<KeyAndValue> splitPattern();

    List<ParagraphSimple> smartSplit(String text);
}
