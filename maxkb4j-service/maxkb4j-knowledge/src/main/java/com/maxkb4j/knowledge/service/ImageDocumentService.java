package com.maxkb4j.knowledge.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.domain.dto.OssFile;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.exception.FileLimitExceededException;
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.common.util.MimeTypeUtils;
import com.maxkb4j.core.assistant.Assistant;
import com.maxkb4j.core.langchain4j.AiServiceFactory;
import com.maxkb4j.knowledge.consts.KnowledgeType;
import com.maxkb4j.knowledge.dto.DocumentProcessDTO;
import com.maxkb4j.knowledge.dto.DocumentSimple;
import com.maxkb4j.knowledge.dto.ImageBatchCreateDTO;
import com.maxkb4j.knowledge.dto.ImagePreviewImportDraft;
import com.maxkb4j.knowledge.dto.ImagePreviewParagraphDTO;
import com.maxkb4j.knowledge.dto.ParagraphSimple;
import com.maxkb4j.knowledge.entity.DocumentEntity;
import com.maxkb4j.knowledge.entity.KnowledgeEntity;
import com.maxkb4j.knowledge.mapper.KnowledgeMapper;
import com.maxkb4j.knowledge.vo.DocumentVO;
import com.maxkb4j.knowledge.vo.ImagePreviewVO;
import com.maxkb4j.model.service.IModelProviderApi;
import com.maxkb4j.oss.service.IOssFileApi;
import dev.langchain4j.data.message.Content;
import dev.langchain4j.data.message.ImageContent;
import dev.langchain4j.model.chat.ChatModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 图片文档服务：对应 Python 的 ImageDocumentView.Preview / BatchCreate。
 *
 * <p>预览阶段复用已上传的 OSS 文件，识别结果只作为预览返回；批量创建阶段才落库为
 * resourceType=image 的文档与段落。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImageDocumentService {

    private static final String RESOURCE_TYPE_IMAGE = "image";
    private static final Set<String> SUPPORTED_IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "bmp");
    private static final int ZIP_ENTRY_COUNT_LIMIT = 1000;
    private static final long ZIP_ENTRY_SIZE_LIMIT = 100L * 1024 * 1024;
    private static final String RECOGNITION_PROMPT = """
            请分析这张图片，提取可用于知识库的文本信息。只返回如下 JSON，不要输出其他内容：
            {"caption":"图片简短标题","ocr_text":"图片中的文字","description":"图片内容描述"}
            """;

    private final IOssFileApi ossFileApi;
    private final KnowledgeMapper knowledgeMapper;
    private final IModelProviderApi modelProviderApi;
    private final DocumentWriteService documentWriteService;
    private final IDocumentService documentService;

    /**
     * 生成图片预览：POST .../document/image/preview
     */
    public List<ImagePreviewVO> preview(String knowledgeId, DocumentProcessDTO dto) throws IOException {
        if (dto == null || CollectionUtils.isEmpty(dto.getFileIdList())) {
            throw new ApiException("common.illegal.argument");
        }
        if (new HashSet<>(dto.getFileIdList()).size() != dto.getFileIdList().size()) {
            throw new ApiException("knowledge.document.file.duplicate");
        }
        DocumentProcessDTO.DocStrategy strategy = normalizeStrategy(dto.getDocStrategy());
        List<ImageFile> images = loadImages(knowledgeId, dto.getFileIdList());
        List<ImagePreviewVO> result = new ArrayList<>();
        for (ImageFile image : images) {
            ImagePreviewVO vo = new ImagePreviewVO();
            vo.setName(stripExtension(image.name()));
            vo.setSourceFileId(image.sourceFileId());
            vo.setResourceType(RESOURCE_TYPE_IMAGE);
            vo.setDocStrategy(strategy);
            vo.setContent(buildParagraphs(image, strategy, null));
            result.add(vo);
        }
        return result;
    }

    /**
     * 导入图片预览并创建文档：PUT .../document/image/batch_create
     */
    @Transactional(rollbackFor = Exception.class)
    public List<DocumentVO> batchCreate(String knowledgeId, ImageBatchCreateDTO dto) throws IOException {
        if (dto == null || CollectionUtils.isEmpty(dto.getFileIdList())) {
            throw new ApiException("common.illegal.argument");
        }
        LinkedHashSet<String> orderedIds = new LinkedHashSet<>(dto.getFileIdList());
        Map<String, ImagePreviewImportDraft> drafts = resolveDrafts(dto.getPreviewList(), orderedIds);
        DocumentProcessDTO.DocStrategy strategy = normalizeStrategy(dto.getDocStrategy());
        List<ImageFile> images = loadImages(knowledgeId, new ArrayList<>(orderedIds));

        List<DocumentSimple> docs = new ArrayList<>();
        for (ImageFile image : images) {
            ImagePreviewImportDraft draft = drafts.get(image.sourceFileId());
            List<ParagraphSimple> paragraphs = draft == null
                    ? buildParagraphs(image, strategy, null)
                    : toParagraphs(draft.getContent());
            DocumentSimple doc = new DocumentSimple();
            doc.setName(stripExtension(image.name()));
            doc.setSourceFileId(image.sourceFileId());
            JSONObject meta = new JSONObject();
            meta.put("imageFileId", image.sourceFileId());
            doc.setMeta(meta);
            doc.setParagraphs(paragraphs);
            docs.add(doc);
        }
        if (docs.isEmpty()) {
            throw new ApiException("knowledge.document.import.no.paragraphs");
        }

        List<String> docIds = documentWriteService.batchCreateImageDocs(
                knowledgeId, KnowledgeType.BASE, RESOURCE_TYPE_IMAGE, docs);
        List<DocumentVO> result = new ArrayList<>();
        for (int i = 0; i < docIds.size(); i++) {
            DocumentEntity entity = documentService.getByKnowledgeIdAndId(knowledgeId, docIds.get(i));
            if (entity == null) {
                continue;
            }
            DocumentVO vo = BeanUtil.copy(entity, DocumentVO.class);
            vo.setParagraphCount(docs.get(i).getParagraphs().size());
            result.add(vo);
        }
        return result;
    }

    private Map<String, ImagePreviewImportDraft> resolveDrafts(List<ImagePreviewImportDraft> previewList,
                                                                Set<String> orderedIds) {
        if (CollectionUtils.isEmpty(previewList)) {
            return Map.of();
        }
        Set<String> draftKeys = previewList.stream()
                .map(ImagePreviewImportDraft::getSourceFileId)
                .collect(Collectors.toSet());
        if (draftKeys.size() != previewList.size() || !draftKeys.equals(orderedIds)) {
            throw new ApiException("common.illegal.argument");
        }
        return previewList.stream().collect(Collectors.toMap(
                ImagePreviewImportDraft::getSourceFileId, Function.identity(),
                (a, b) -> a, LinkedHashMap::new));
    }

    private List<ParagraphSimple> buildParagraphs(ImageFile image, DocumentProcessDTO.DocStrategy strategy,
                                                   ImagePreviewParagraphDTO draft) {
        if (draft != null) {
            return List.of(ParagraphSimple.builder()
                    .title(draft.getTitle())
                    .content(draft.getContent() == null ? "" : draft.getContent())
                    .problemList(draft.getProblemList())
                    .build());
        }
        String title = stripExtension(image.name());
        Recognition recognition = recognize(image, strategy);
        String content = recognition == null || StringUtils.isBlank(recognition.text()) ? title : recognition.text();
        return List.of(ParagraphSimple.builder().title(title).content(content).build());
    }

    private List<ParagraphSimple> toParagraphs(List<ImagePreviewParagraphDTO> paragraphs) {
        List<ParagraphSimple> result = new ArrayList<>();
        for (ImagePreviewParagraphDTO p : paragraphs) {
            result.add(ParagraphSimple.builder()
                    .title(p.getTitle())
                    .content(p.getContent() == null ? "" : p.getContent())
                    .problemList(p.getProblemList())
                    .build());
        }
        return result;
    }

    private Recognition recognize(ImageFile image, DocumentProcessDTO.DocStrategy strategy) {
        DocumentProcessDTO.Visual visual = strategy == null ? null : strategy.getVisual();
        if (visual == null || !Boolean.TRUE.equals(visual.getEnabled())
                || StringUtils.isBlank(visual.getModelId())) {
            return null;
        }
        try {
            ChatModel chatModel = modelProviderApi.buildChatModel(visual.getModelId(), new JSONObject());
            String base64 = Base64.getEncoder().encodeToString(image.bytes());
            List<Content> contents = List.of(ImageContent.from(base64, mimeType(image.name())));
            Assistant assistant = AiServiceFactory.builder(Assistant.class).chatModel(chatModel).build();
            String text = assistant.chat(RECOGNITION_PROMPT, contents).content();
            JSONObject json = JSON.parseObject(stripCodeFence(text));
            if (json == null) {
                return null;
            }
            String caption = json.getString("caption");
            String ocrText = json.getString("ocr_text");
            String description = json.getString("description");
            String joined = List.of(caption, ocrText, description).stream()
                    .filter(StringUtils::isNotBlank)
                    .collect(Collectors.joining("\n"));
            return new Recognition(joined);
        } catch (Exception e) {
            log.warn("图片识别失败，使用文件名作为段落内容: {}, {}", image.name(), e.getMessage());
            return null;
        }
    }

    private List<ImageFile> loadImages(String knowledgeId, List<String> fileIds) throws IOException {
        KnowledgeEntity knowledge = knowledgeMapper.selectById(knowledgeId);
        if (Objects.isNull(knowledge)) {
            throw new ApiException("knowledge.not.exists");
        }
        if (fileIds.size() > knowledge.getFileCountLimit()) {
            throw new FileLimitExceededException("common.file.limit.exceeded");
        }
        long fileSizeLimitBytes = (long) knowledge.getFileSizeLimit() * 1024 * 1024;
        List<ImageFile> images = new ArrayList<>();
        for (String fileId : fileIds) {
            OssFile ossFile = ossFileApi.getFile(fileId);
            if (ossFile == null || StringUtils.isBlank(ossFile.getName())) {
                throw new ApiException("knowledge.document.file.not.exists");
            }
            byte[] bytes = ossFileApi.getBytes(fileId);
            if (bytes.length > fileSizeLimitBytes) {
                throw new FileLimitExceededException("common.file.limit.exceeded");
            }
            String name = ossFile.getName();
            if (name.toLowerCase().endsWith(".zip")) {
                images.addAll(expandZip(bytes));
            } else {
                if (!isImage(name)) {
                    throw new ApiException("knowledge.document.file.format.not.support");
                }
                images.add(new ImageFile(fileId, name, bytes));
            }
        }
        return images;
    }

    private List<ImageFile> expandZip(byte[] bytes) throws IOException {
        List<ImageFile> images = new ArrayList<>();
        int entryCount = 0;
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                if (++entryCount > ZIP_ENTRY_COUNT_LIMIT) {
                    throw new FileLimitExceededException("common.file.zip.entry.count.exceeded", ZIP_ENTRY_COUNT_LIMIT);
                }
                byte[] entryBytes = zis.readAllBytes();
                if (entryBytes.length > ZIP_ENTRY_SIZE_LIMIT) {
                    throw new FileLimitExceededException("common.file.zip.entry.size.exceeded",
                            ZIP_ENTRY_SIZE_LIMIT / 1024 / 1024);
                }
                String entryName = entry.getName();
                if (!isImage(entryName)) {
                    throw new ApiException("knowledge.document.file.format.not.support");
                }
                String storedId = ossFileApi.storeFile(entryBytes, entryName, mimeType(entryName));
                images.add(new ImageFile(storedId, entryName, entryBytes));
            }
        }
        return images;
    }

    private DocumentProcessDTO.DocStrategy normalizeStrategy(DocumentProcessDTO.DocStrategy input) {
        DocumentProcessDTO.DocStrategy strategy = input == null ? new DocumentProcessDTO.DocStrategy() : input;
        DocumentProcessDTO.Split split = strategy.getSplit() == null
                ? new DocumentProcessDTO.Split() : strategy.getSplit();
        if (StringUtils.isBlank(split.getMode())) {
            split.setMode("smart");
        }
        if (split.getLimit() == null) {
            split.setLimit(4096);
        }
        if (split.getChildLength() == null) {
            split.setChildLength(256);
        }
        if (split.getAutoClean() == null) {
            split.setAutoClean(true);
        }
        strategy.setSplit(split);

        DocumentProcessDTO.Visual visual = strategy.getVisual() == null
                ? new DocumentProcessDTO.Visual() : strategy.getVisual();
        if (visual.getEnabled() == null) {
            visual.setEnabled(false);
        }
        if (StringUtils.isBlank(visual.getStrategy())) {
            visual.setStrategy("model");
        }
        strategy.setVisual(visual);

        DocumentProcessDTO.Index index = strategy.getIndex() == null
                ? new DocumentProcessDTO.Index() : strategy.getIndex();
        if (index.getTitleAsQuestion() == null) {
            index.setTitleAsQuestion(false);
        }
        strategy.setIndex(index);
        return strategy;
    }

    private static String stripCodeFence(String text) {
        if (StringUtils.isBlank(text)) {
            return text;
        }
        String result = text.trim();
        if (result.startsWith("```")) {
            int firstLine = result.indexOf('\n');
            if (firstLine > 0) {
                result = result.substring(firstLine + 1);
            }
            int lastFence = result.lastIndexOf("```");
            if (lastFence >= 0) {
                result = result.substring(0, lastFence);
            }
        }
        return result.trim();
    }

    private static boolean isImage(String name) {
        if (StringUtils.isBlank(name)) {
            return false;
        }
        int dot = name.lastIndexOf('.');
        return dot > 0 && SUPPORTED_IMAGE_EXTENSIONS.contains(name.substring(dot + 1).toLowerCase());
    }

    private static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(dot + 1).toLowerCase() : "";
    }

    private static String mimeType(String name) {
        String extension = extension(name);
        if ("webp".equals(extension)) {
            return "image/webp";
        }
        if ("bmp".equals(extension)) {
            return "image/bmp";
        }
        return MimeTypeUtils.getMimeType(extension);
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private record ImageFile(String sourceFileId, String name, byte[] bytes) {
    }

    private record Recognition(String text) {
    }
}
