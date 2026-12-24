package com.maxkb4j.knowledge.service;

import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.knowledge.dto.ParagraphQuery;
import com.maxkb4j.knowledge.vo.ParagraphRagVO;

import java.util.List;

public interface IRetrieveApi {

     List<ParagraphRagVO> search(List<String> knowledgeIds,List<String> excludeParagraphIds, ParagraphQuery query);

     List<ParagraphRagVO> authSearch(ChatUserType chatUserType, String userId, List<String> knowledgeIds, List<String> excludeParagraphIds, ParagraphQuery query);

}
