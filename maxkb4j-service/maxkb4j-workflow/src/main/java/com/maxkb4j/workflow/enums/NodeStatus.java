package com.maxkb4j.workflow.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public enum NodeStatus {

    /*成功*/
    SUCCESS,
    /*失败*/
    FAIL,
    /*运行中*/
    RUNNING,
    /** 运行前 */
    BEFORE_RUNNING,
    /** 取消 */
    CANCELLED,

}
