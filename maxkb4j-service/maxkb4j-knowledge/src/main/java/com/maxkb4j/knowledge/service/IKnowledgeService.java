package com.maxkb4j.knowledge.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.knowledge.dto.KnowledgeQuery;
import com.maxkb4j.knowledge.dto.ProblemBatchAssociation;
import com.maxkb4j.knowledge.dto.WebKnowledgeDTO;
import com.maxkb4j.knowledge.entity.KnowledgeEntity;
import com.maxkb4j.knowledge.entity.ParagraphEntity;
import com.maxkb4j.knowledge.vo.KnowledgeListVO;
import com.maxkb4j.knowledge.vo.KnowledgeVO;

import java.util.List;

/**
 * 知识库服务「对内」接口：供 Controller 使用的完整服务契约。
 * 与 {@link IKnowledgeApi}（对外跨模块契约，位于 maxkb4j-knowledge-api）区分。
 */
public interface IKnowledgeService extends IKnowledgeApi, IService<KnowledgeEntity> {

    IPage<KnowledgeVO> pageList(Page<KnowledgeVO> knowledgePage, KnowledgeQuery query);

    KnowledgeVO getKnowledgeById(String id);

    List<ParagraphEntity> getParagraphByProblemId(String knowledgeId, String problemId);

    Boolean deleteById(String id);

    Boolean delMulApplication(List<String> idList);

    KnowledgeEntity createKnowledge(KnowledgeEntity knowledge);

    KnowledgeEntity createKnowledgeWeb(WebKnowledgeDTO knowledge);

    List<KnowledgeListVO> listKnowledge(KnowledgeQuery query);

    void updateKnowledge(String id, KnowledgeEntity knowledge);

    /**
     * 将知识库移动到指定文件夹。
     *
     * @param knowledgeId 知识库 ID
     * @param folderId    目标文件夹 ID
     */
    boolean moveToFolder(String knowledgeId, String folderId);

    boolean batchAssociation(ProblemBatchAssociation dto);


}