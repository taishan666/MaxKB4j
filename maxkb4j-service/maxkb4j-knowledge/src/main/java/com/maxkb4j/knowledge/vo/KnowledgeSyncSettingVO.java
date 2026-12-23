package com.maxkb4j.knowledge.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * 知识库定时同步设置返回值，字段名与 MaxKB 保持一致。
 * <p>仅输出当前周期类型需要的字段，与 MaxKB 规范化后的结构一致。</p>
 *
 * @author tarzan
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class KnowledgeSyncSettingVO {

    private Boolean enabled;

    @JsonProperty("schedule_type")
    private String scheduleType;

    @JsonProperty("sync_type")
    private String syncType;

    /**
     * 同步时间，格式 HH:mm
     */
    private List<String> time;

    /**
     * 同步日期：按周为 1-7（周一至周日），按月为 1-31
     */
    private List<Integer> days;

    @JsonProperty("interval_unit")
    private String intervalUnit;

    @JsonProperty("interval_value")
    private Integer intervalValue;

    @JsonProperty("cron_expression")
    private String cronExpression;
}
