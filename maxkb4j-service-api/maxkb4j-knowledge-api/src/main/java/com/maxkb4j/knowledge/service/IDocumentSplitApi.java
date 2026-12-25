package com.maxkb4j.knowledge.service;

import com.maxkb4j.common.domain.dto.KeyAndValue;
import com.maxkb4j.knowledge.dto.ParagraphSimple;
import com.maxkb4j.knowledge.dto.Split;

import java.util.List;

public interface IDocumentSplitApi {

    List<ParagraphSimple> split(String docText, String[] patterns, Integer limit,Integer childLength, Boolean autoClean);


    List<KeyAndValue> splitPattern();

    List<ParagraphSimple> smartSplit(String text);

    List<ParagraphSimple> split(String docText, Split split);
}
