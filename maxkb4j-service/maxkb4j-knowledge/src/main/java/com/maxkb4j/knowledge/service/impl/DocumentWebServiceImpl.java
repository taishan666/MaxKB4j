package com.maxkb4j.knowledge.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.knowledge.dto.DocumentSimple;
import com.maxkb4j.knowledge.dto.ParagraphSimple;
import com.maxkb4j.knowledge.service.IDocumentParseApi;
import com.maxkb4j.knowledge.service.IDocumentSplitApi;
import com.maxkb4j.knowledge.service.IDocumentWebApi;
import com.maxkb4j.knowledge.util.JsoupUtil;
import com.maxkb4j.knowledge.util.WebContentCleaner;
import org.jetbrains.annotations.NotNull;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * @author tarzan
 * @date 2024-12-25 17:00:26
 */
@Service
@RequiredArgsConstructor
public class DocumentWebServiceImpl implements IDocumentWebApi {

    private final IDocumentSplitApi documentSplitApi;
    private final IDocumentParseApi documentParseApi;

    public List<DocumentSimple> getDocumentList(String sourceUrl, String selector, boolean isRecursive) {
        List<DocumentSimple> documentList = new ArrayList<>();
        selector = StringUtils.isBlank(selector) ? "body" : selector;

        // 抓取主页面并去广告清洗
        Document mainDoc = JsoupUtil.getDocument(sourceUrl);
        WebContentCleaner.clean(mainDoc);
        processDocument(mainDoc, sourceUrl, selector, documentList);

        if (isRecursive) {
            Set<String> subLinks = extractSubLinks(mainDoc, sourceUrl);
            for (String subLink : subLinks) {
                Document subDoc = JsoupUtil.getDocument(subLink);
                WebContentCleaner.clean(subDoc);
                processDocument(subDoc, subLink, selector, documentList);
            }
        }
        return documentList;
    }

    public List<DocumentSimple> getWebDocuments(String sourceUrl, String selector, boolean isRecursive) {
        List<DocumentSimple> docs = getDocumentList(sourceUrl, selector, isRecursive);
        for (DocumentSimple doc : docs) {
            String content = doc.getContent();
            List<ParagraphSimple> paragraphs = documentSplitApi.smartSplit(content);
            doc.setParagraphs(paragraphs);
        }
        return docs;
    }


    private void processDocument(Document doc, String url, String selector, List<DocumentSimple> list) {
        Elements elements = doc.select(selector);
        String htmlContent = elements.html();
        if (htmlContent.isBlank()) {
            return;
        }

        // HTML→Markdown 转换
        String mdText = documentParseApi.extractText("file.html",
                new ByteArrayInputStream(htmlContent.getBytes(StandardCharsets.UTF_8)));

        JSONObject meta = new JSONObject();
        meta.put("sourceUrl", url);
        meta.put("selector", selector);
        String title = doc.title().isBlank() ? url : doc.title();
        list.add(new DocumentSimple(title, mdText, meta));
    }

    private Set<String> extractSubLinks(Document doc, String sourceUrl) {
        Set<String> links = new LinkedHashSet<>();
        try {
            URI baseUri = new URI(sourceUrl);
            List<String> baseSegments = getStrings(baseUri);
            int targetDepth = baseSegments.size() + 1;

            String scheme = baseUri.getScheme();
            String origin = scheme + "://" + baseUri.getHost();
            int port = baseUri.getPort();
            // scheme 可能为 null（如无协议形式的 URL），字面量在前避免 NPE
            if (port > 0 && (("http".equals(scheme) && port != 80) ||
                    ("https".equals(scheme) && port != 443))) {
                origin += ":" + port;
            }

            Elements anchorTags = doc.select("a[href]");
            for (Element link : anchorTags) {
                String href = link.attr("href").trim();
                if (!href.startsWith("/")) {
                    continue;
                }
                if (href.contains("?") || href.contains("#")) {
                    continue;
                }
                String cleanHref = href.endsWith("/") ? href.substring(0, href.length() - 1) : href;
                if (cleanHref.isEmpty() || cleanHref.equals("/")) {
                    continue;
                }
                List<String> hrefSegments = new ArrayList<>();
                for (String seg : cleanHref.split("/")) {
                    if (!seg.isEmpty()) {
                        hrefSegments.add(seg);
                    }
                }
                if (hrefSegments.size() != targetDepth) {
                    continue;
                }
                if (hrefSegments.size() < baseSegments.size()) {
                    continue;
                }
                boolean prefixMatch = true;
                for (int i = 0; i < baseSegments.size(); i++) {
                    if (!hrefSegments.get(i).equals(baseSegments.get(i))) {
                        prefixMatch = false;
                        break;
                    }
                }
                if (prefixMatch) {
                    links.add(origin + href);
                }
            }

        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Invalid sourceUrl: " + sourceUrl, e);
        }

        return links;
    }

    private @NotNull List<String> getStrings(URI baseUri) {
        String basePath = baseUri.getPath();
        if (basePath == null || basePath.isEmpty() || basePath.equals("/")) {
            basePath = "";
        } else if (basePath.endsWith("/")) {
            basePath = basePath.substring(0, basePath.length() - 1);
        }
        List<String> baseSegments = new ArrayList<>();
        if (!basePath.isEmpty()) {
            for (String seg : basePath.split("/")) {
                if (!seg.isEmpty()) {
                    baseSegments.add(seg);
                }
            }
        }
        return baseSegments;
    }

}
