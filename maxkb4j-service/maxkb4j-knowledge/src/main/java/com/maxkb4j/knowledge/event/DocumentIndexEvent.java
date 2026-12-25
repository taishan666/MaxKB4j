package com.maxkb4j.knowledge.event;

import com.maxkb4j.knowledge.constant.DocumentResourceType;
import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.util.List;

@Getter
public class DocumentIndexEvent extends ApplicationEvent {

    private final String knowledgeId;
    private final List<String> docIds;
    private final List<String> stateList;

    public DocumentIndexEvent(Object source, String knowledgeId, List<String> docIds, List<String> stateList) {
        super(source);
        this.knowledgeId = knowledgeId;
        this.docIds = docIds;
        this.stateList = stateList;
    }


}
