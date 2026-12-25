package com.maxkb4j.knowledge.service;

import com.maxkb4j.knowledge.dto.ParagraphSplit;
import com.maxkb4j.knowledge.dto.Split;

import java.util.List;

public interface IDocumentSplitApi {

    List<ParagraphSplit> smartSplit(String text);

    List<ParagraphSplit> split(String docText, Split split);
}
