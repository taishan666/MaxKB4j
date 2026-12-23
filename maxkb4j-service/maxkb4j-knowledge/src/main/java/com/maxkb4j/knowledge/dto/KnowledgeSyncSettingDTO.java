package com.maxkb4j.knowledge.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 知识库定时同步设置入参，字段名与 MaxKB 保持一致。
 * <p>
 * {@code time}、{@code days}、{@code interval_value} 保持宽松类型，
 * 由服务端按 MaxKB 的规则统一校验并规范化，避免非法类型直接触发 500。</p>
 *
 * @author tarzan
 */
@Data
public class KnowledgeSyncSettingDTO {

    /**
     * 是否启用定时同步
     */
    @NotNull(message = "启用状态不能为空")
    private Boolean enabled;

    /**
     * 同步周期类型：daily / weekly / monthly / interval / cron
     */
    @NotBlank(message = "同步周期类型不能为空")
    @JsonProperty("schedule_type")
    private String scheduleType;

    /**
     * 同步时间，支持单个 {@code "HH:mm"} 或 {@code ["HH:mm", ...]}
     */
    private Object time;

    /**
     * 同步日期：按周为 1-7（周一至周日），按月为 1-31
     */
    private List<Object> days;

    /**
     * 间隔单位：minutes / hours
     */
    @JsonProperty("interval_unit")
    private String intervalUnit;

    /**
     * 间隔值
     */
    @JsonProperty("interval_value")
    private Object intervalValue;

    /**
     * Cron 表达式（标准 5 段 crontab）
     */
    @JsonProperty("cron_expression")
    private String cronExpression;

    /**
     * 同步方式：incremental / replace / complete
     */
    @NotBlank(message = "同步方式不能为空")
    @JsonProperty("sync_type")
    private String syncType;
}
