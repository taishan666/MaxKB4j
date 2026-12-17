package com.maxkb4j.workflow.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public enum NodeStatus {

    READY(100),
    SUCCESS(200),
    STARTED(202),
    SKIP(205),
    /** 工作流或节点被显式取消，对应 Python 版 Status.CANCELLED。 */
    CANCELLED(300),
    ERROR(500),
    ;

    private final int status;
}
