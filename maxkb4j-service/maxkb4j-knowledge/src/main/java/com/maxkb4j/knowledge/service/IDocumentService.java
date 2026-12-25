package com.maxkb4j.knowledge.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.maxkb4j.knowledge.dto.DatasetBatchHitHandlingDTO;
import com.maxkb4j.knowledge.dto.DocQuery;
import com.maxkb4j.knowledge.dto.DocumentSimple;
import com.maxkb4j.knowledge.dto.GenerateProblemDTO;
import com.maxkb4j.knowledge.entity.DocumentEntity;
import com.maxkb4j.knowledge.vo.DocumentVO;

import java.util.List;

/**
 * 文档服务「对内」接口：供 Controller 使用的完整服务契约。
 * 与 {@link IDocumentApi}（对外跨模块契约，位于 maxkb4j-knowledge-api）区分。
 */
public interface IDocumentService extends IService<DocumentEntity> {

    boolean batchHitHandling(String knowledgeId, DatasetBatchHitHandlingDTO dto);

    boolean deleteDocByIds(String knowledgeId, List<String> docIds);

    boolean embedByDocIds(String knowledgeId, List<String> docIds, List<String> stateList);

    DocumentEntity getByKnowledgeIdAndId(String knowledgeId, String docId);

    DocumentSimple getSimpleById(String knowledgeId, String docId);

    List<DocumentSimple> listSimpleByIds(String knowledgeId, List<String> docIds);

    boolean cancelTask(String knowledgeId, String docId, int taskType);

    DocumentEntity updateAndGetById(String knowledgeId, String docId, DocumentEntity documentEntity);

    IPage<DocumentVO> getDocByKnowledgeId(String knowledgeId, int current, int size, DocQuery query);

    List<DocumentEntity> listDocByKnowledgeId(String id);

    boolean batchGenerateRelated(String knowledgeId, GenerateProblemDTO dto);

    void updateStatusMetaById(String id);

    void updateStatusById(String id, int type, int status);

    void updateStatusByIds(List<String> ids, int type, int status);

    List<String> getNoActiveDocIds(List<String> knowledgeIds);

    void deleteByKnowledgeIds(List<String> knowledgeIds);

    String getResourceTypeById(String docId);
}