package com.maxkb4j.knowledge.service;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.knowledge.consts.KnowledgeType;
import com.maxkb4j.knowledge.dto.KnowledgeSyncSettingDTO;
import com.maxkb4j.knowledge.entity.KnowledgeEntity;
import com.maxkb4j.knowledge.vo.KnowledgeSyncSettingVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 知识库定时同步设置服务。
 * <p>
 * 负责读写保存在 {@code knowledge.meta.sync_setting} 中的定时同步配置，
 * 校验与规范化规则与 MaxKB 的 {@code normalize_knowledge_sync_setting} 保持一致：
 * 周期类型、同步方式、时间/日期/间隔/Cron 表达式合法性，以及最小同步间隔（5 分钟）。</p>
 *
 * @author tarzan
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeSyncSettingService {

    private static final String META_SYNC_SETTING = "sync_setting";
    private static final String FIELD_ENABLED = "enabled";
    private static final String FIELD_SCHEDULE_TYPE = "schedule_type";
    private static final String FIELD_SYNC_TYPE = "sync_type";
    private static final String FIELD_TIME = "time";
    private static final String FIELD_DAYS = "days";
    private static final String FIELD_INTERVAL_UNIT = "interval_unit";
    private static final String FIELD_INTERVAL_VALUE = "interval_value";
    private static final String FIELD_CRON_EXPRESSION = "cron_expression";

    private static final String SCHEDULE_DAILY = "daily";
    private static final String SCHEDULE_WEEKLY = "weekly";
    private static final String SCHEDULE_MONTHLY = "monthly";
    private static final String SCHEDULE_INTERVAL = "interval";
    private static final String SCHEDULE_CRON = "cron";

    private static final Set<String> SCHEDULE_TYPES =
            Set.of(SCHEDULE_DAILY, SCHEDULE_WEEKLY, SCHEDULE_MONTHLY, SCHEDULE_INTERVAL, SCHEDULE_CRON);
    /** 需要指定同步时间的周期类型 */
    private static final Set<String> TIME_SCHEDULE_TYPES = Set.of(SCHEDULE_DAILY, SCHEDULE_WEEKLY, SCHEDULE_MONTHLY);
    /** 需要指定同步日期的周期类型 */
    private static final Set<String> DAY_SCHEDULE_TYPES = Set.of(SCHEDULE_WEEKLY, SCHEDULE_MONTHLY);
    private static final Set<String> SYNC_TYPES = Set.of("incremental", "replace", "complete");
    private static final Set<String> INTERVAL_UNITS = Set.of("minutes", "hours");
    /** 支持定时同步的知识库类型：Web 站点类型与工作流类型 */
    private static final Set<Integer> SCHEDULED_KNOWLEDGE_TYPES = Set.of(KnowledgeType.WEB, KnowledgeType.WORKFLOW);

    private static final Pattern TIME_PATTERN = Pattern.compile("^([01]\\d|2[0-3]):([0-5]\\d)$");
    private static final Pattern DIGITS_PATTERN = Pattern.compile("^\\d+$");
    /** Spring Cron 的星期取值：1-7 对应周一至周日 */
    private static final List<String> WEEKDAY_NAMES = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");
    private static final int WEEKLY_MAX_DAY = 7;
    private static final int MONTHLY_MAX_DAY = 31;
    /** 标准 crontab 表达式字段数：分 时 日 月 周 */
    private static final int CRONTAB_FIELD_COUNT = 5;
    private static final Duration MIN_SYNC_INTERVAL = Duration.ofMinutes(5);
    /** 最小同步间隔校验时最多向后推演的触发次数 */
    private static final int FREQUENCY_CHECK_LIMIT = 512;

    private final IKnowledgeService knowledgeService;

    /**
     * 查询定时同步设置，缺失时返回默认配置
     *
     * @param knowledgeId 知识库ID
     */
    public KnowledgeSyncSettingVO getSetting(String knowledgeId) {
        KnowledgeEntity knowledge = getScheduledKnowledge(knowledgeId);
        JSONObject meta = knowledge.getMeta();
        Object stored = meta == null ? null : meta.get(META_SYNC_SETTING);
        return normalize(fromJson(asJsonObject(stored)));
    }

    /**
     * 更新定时同步设置
     *
     * @param knowledgeId 知识库ID
     * @param dto         定时同步设置
     */
    @Transactional(rollbackFor = Exception.class)
    public KnowledgeSyncSettingVO updateSetting(String knowledgeId, KnowledgeSyncSettingDTO dto) {
        KnowledgeEntity knowledge = getScheduledKnowledge(knowledgeId);
        RawSetting raw = fromDto(dto);
        validateRequired(raw);
        KnowledgeSyncSettingVO setting = normalize(raw);
        // meta 为整体覆盖，需保留 sourceUrl / selector 等既有字段
        JSONObject meta = knowledge.getMeta() == null ? new JSONObject() : knowledge.getMeta();
        meta.put(META_SYNC_SETTING, toJson(setting));
        KnowledgeEntity update = new KnowledgeEntity();
        update.setId(knowledgeId);
        update.setMeta(meta);
        knowledgeService.updateById(update);
        return setting;
    }

    private KnowledgeEntity getScheduledKnowledge(String knowledgeId) {
        KnowledgeEntity knowledge = knowledgeService.getById(knowledgeId);
        if (knowledge == null) {
            throw new ApiException("knowledge.not.exists");
        }
        if (knowledge.getType() == null || !SCHEDULED_KNOWLEDGE_TYPES.contains(knowledge.getType())) {
            throw new ApiException("knowledge.sync.setting.not.supported");
        }
        return knowledge;
    }

    /**
     * 校验各周期类型的必填项，与 MaxKB 的 KnowledgeSyncSettingRequest.validate 保持一致
     */
    private void validateRequired(RawSetting raw) {
        String scheduleType = raw.scheduleType();
        if (TIME_SCHEDULE_TYPES.contains(scheduleType) && isEmptyTime(raw.time())) {
            throw new ApiException("knowledge.sync.setting.time.required");
        }
        if (DAY_SCHEDULE_TYPES.contains(scheduleType) && (raw.days() == null || raw.days().isEmpty())) {
            throw new ApiException("knowledge.sync.setting.days.required");
        }
        if (SCHEDULE_INTERVAL.equals(scheduleType)
                && (isBlank(raw.intervalUnit()) || raw.intervalValue() == null)) {
            throw new ApiException("knowledge.sync.setting.interval.required");
        }
        if (SCHEDULE_CRON.equals(scheduleType) && isBlank(raw.cronExpression())) {
            throw new ApiException("knowledge.sync.setting.cron.expression.required");
        }
    }

    /**
     * 规范化并校验定时同步设置
     */
    private KnowledgeSyncSettingVO normalize(RawSetting raw) {
        String scheduleType = raw.scheduleType();
        if (!SCHEDULE_TYPES.contains(scheduleType)) {
            throw new ApiException("knowledge.sync.setting.schedule.type.invalid");
        }
        if (!SYNC_TYPES.contains(raw.syncType())) {
            throw new ApiException("knowledge.sync.setting.sync.type.invalid");
        }
        KnowledgeSyncSettingVO setting = new KnowledgeSyncSettingVO();
        setting.setEnabled(Boolean.TRUE.equals(raw.enabled()));
        setting.setScheduleType(scheduleType);
        setting.setSyncType(raw.syncType());
        if (TIME_SCHEDULE_TYPES.contains(scheduleType)) {
            setting.setTime(normalizeTimes(raw.time()));
            if (DAY_SCHEDULE_TYPES.contains(scheduleType)) {
                int maxDay = SCHEDULE_WEEKLY.equals(scheduleType) ? WEEKLY_MAX_DAY : MONTHLY_MAX_DAY;
                setting.setDays(normalizeDays(raw.days(), maxDay));
            }
        } else if (SCHEDULE_INTERVAL.equals(scheduleType)) {
            applyInterval(raw, setting);
        } else {
            setting.setCronExpression(normalizeCronExpression(raw.cronExpression()));
        }
        validateMinFrequency(triggers(setting));
        return setting;
    }

    private List<String> normalizeTimes(Object time) {
        List<Object> values;
        if (time instanceof String single) {
            values = List.of(single);
        } else if (time instanceof List<?> list) {
            values = new ArrayList<>(list);
        } else {
            throw new ApiException("knowledge.sync.setting.time.invalid");
        }
        if (values.isEmpty()) {
            throw new ApiException("knowledge.sync.setting.time.invalid");
        }
        List<String> times = new ArrayList<>(values.size());
        for (Object value : values) {
            if (!(value instanceof String text) || !TIME_PATTERN.matcher(text).matches()) {
                throw new ApiException("knowledge.sync.setting.time.invalid");
            }
            times.add(text);
        }
        return times;
    }

    private List<Integer> normalizeDays(List<Object> days, int maxDay) {
        if (days == null || days.isEmpty()) {
            throw new ApiException("knowledge.sync.setting.days.invalid", maxDay);
        }
        List<Integer> normalized = new ArrayList<>(days.size());
        for (Object day : days) {
            if (day instanceof Boolean) {
                throw new ApiException("knowledge.sync.setting.days.invalid", maxDay);
            }
            String text = String.valueOf(day);
            if (!DIGITS_PATTERN.matcher(text).matches()) {
                throw new ApiException("knowledge.sync.setting.days.invalid", maxDay);
            }
            int value;
            try {
                value = Integer.parseInt(text);
            } catch (NumberFormatException e) {
                throw new ApiException("knowledge.sync.setting.days.invalid", maxDay);
            }
            if (value < 1 || value > maxDay) {
                throw new ApiException("knowledge.sync.setting.days.invalid", maxDay);
            }
            normalized.add(value);
        }
        return normalized;
    }

    private void applyInterval(RawSetting raw, KnowledgeSyncSettingVO setting) {
        Object value = raw.intervalValue();
        boolean isInteger = value instanceof Integer || value instanceof Long;
        if (!INTERVAL_UNITS.contains(raw.intervalUnit()) || value instanceof Boolean || !isInteger) {
            throw new ApiException("knowledge.sync.setting.interval.invalid");
        }
        long interval = ((Number) value).longValue();
        if (interval > Integer.MAX_VALUE) {
            throw new ApiException("knowledge.sync.setting.interval.invalid");
        }
        setting.setIntervalUnit(raw.intervalUnit());
        setting.setIntervalValue((int) interval);
    }

    private String normalizeCronExpression(String cronExpression) {
        String expression = cronExpression == null ? "" : cronExpression.trim();
        if (expression.isEmpty()) {
            throw new ApiException("knowledge.sync.setting.cron.expression.required");
        }
        parseCrontab(expression);
        return expression;
    }

    /**
     * 解析标准 5 段 crontab 表达式，Spring Cron 需要补齐秒字段
     */
    private CronExpression parseCrontab(String expression) {
        if (expression.split("\\s+").length != CRONTAB_FIELD_COUNT) {
            throw new ApiException("knowledge.sync.setting.cron.expression.invalid");
        }
        try {
            return CronExpression.parse("0 " + expression);
        } catch (IllegalArgumentException e) {
            throw new ApiException("knowledge.sync.setting.cron.expression.invalid");
        }
    }

    /**
     * 按周期类型构建触发时间序列：Cron 一个触发器，时间类型每个时间点一个触发器
     */
    private List<FireSource> triggers(KnowledgeSyncSettingVO setting) {
        List<FireSource> sources = new ArrayList<>();
        if (SCHEDULE_CRON.equals(setting.getScheduleType())) {
            sources.add(new CronFireSource(parseCrontab(setting.getCronExpression())));
        } else if (SCHEDULE_INTERVAL.equals(setting.getScheduleType())) {
            Duration interval = "hours".equals(setting.getIntervalUnit())
                    ? Duration.ofHours(setting.getIntervalValue())
                    : Duration.ofMinutes(setting.getIntervalValue());
            sources.add(new IntervalFireSource(interval));
        } else {
            for (String time : setting.getTime()) {
                sources.add(new CronFireSource(CronExpression.parse(cronOfTime(setting, time))));
            }
        }
        return sources;
    }

    private String cronOfTime(KnowledgeSyncSettingVO setting, String time) {
        String hour = time.substring(0, 2);
        String minute = time.substring(3, 5);
        if (SCHEDULE_WEEKLY.equals(setting.getScheduleType())) {
            String days = setting.getDays().stream().distinct()
                    .map(day -> WEEKDAY_NAMES.get(day - 1)).collect(Collectors.joining(","));
            return "0 " + minute + " " + hour + " * * " + days;
        }
        if (SCHEDULE_MONTHLY.equals(setting.getScheduleType())) {
            String days = setting.getDays().stream().distinct()
                    .map(String::valueOf).collect(Collectors.joining(","));
            return "0 " + minute + " " + hour + " " + days + " * *";
        }
        return "0 " + minute + " " + hour + " * * *";
    }

    /**
     * 校验相邻两次触发间隔不小于 5 分钟
     */
    private void validateMinFrequency(List<FireSource> sources) {
        LocalDateTime now = LocalDateTime.now();
        List<LocalDateTime> nextFires = new ArrayList<>(sources.size());
        for (FireSource source : sources) {
            nextFires.add(source.next(now));
        }
        LocalDateTime previous = null;
        for (int i = 0; i < FREQUENCY_CHECK_LIMIT; i++) {
            int index = -1;
            LocalDateTime fire = null;
            for (int j = 0; j < nextFires.size(); j++) {
                LocalDateTime candidate = nextFires.get(j);
                if (candidate == null) {
                    continue;
                }
                if (fire == null || candidate.isBefore(fire)) {
                    fire = candidate;
                    index = j;
                }
            }
            if (index < 0) {
                break;
            }
            if (previous != null && Duration.between(previous, fire).compareTo(MIN_SYNC_INTERVAL) < 0) {
                throw new ApiException("knowledge.sync.setting.min.frequency");
            }
            previous = fire;
            nextFires.set(index, sources.get(index).next(fire));
        }
    }

    private RawSetting fromDto(KnowledgeSyncSettingDTO dto) {
        return new RawSetting(dto.getEnabled(), dto.getScheduleType(), dto.getTime(), dto.getDays(),
                dto.getIntervalUnit(), dto.getIntervalValue(), dto.getCronExpression(), dto.getSyncType());
    }

    private RawSetting fromJson(JSONObject stored) {
        JSONObject setting = stored == null || stored.isEmpty() ? defaultSetting() : stored;
        return new RawSetting(setting.getBooleanValue(FIELD_ENABLED), setting.getString(FIELD_SCHEDULE_TYPE),
                setting.get(FIELD_TIME), toList(setting.get(FIELD_DAYS)), setting.getString(FIELD_INTERVAL_UNIT),
                setting.get(FIELD_INTERVAL_VALUE), setting.getString(FIELD_CRON_EXPRESSION),
                setting.getString(FIELD_SYNC_TYPE));
    }

    private JSONObject defaultSetting() {
        JSONObject setting = new JSONObject();
        setting.put(FIELD_ENABLED, false);
        setting.put(FIELD_SCHEDULE_TYPE, SCHEDULE_DAILY);
        setting.put(FIELD_TIME, List.of("01:00"));
        setting.put(FIELD_SYNC_TYPE, "incremental");
        return setting;
    }

    private JSONObject toJson(KnowledgeSyncSettingVO setting) {
        JSONObject json = new JSONObject();
        json.put(FIELD_ENABLED, setting.getEnabled());
        json.put(FIELD_SCHEDULE_TYPE, setting.getScheduleType());
        json.put(FIELD_SYNC_TYPE, setting.getSyncType());
        if (setting.getTime() != null) {
            json.put(FIELD_TIME, setting.getTime());
        }
        if (setting.getDays() != null) {
            json.put(FIELD_DAYS, setting.getDays());
        }
        if (setting.getIntervalUnit() != null) {
            json.put(FIELD_INTERVAL_UNIT, setting.getIntervalUnit());
        }
        if (setting.getIntervalValue() != null) {
            json.put(FIELD_INTERVAL_VALUE, setting.getIntervalValue());
        }
        if (setting.getCronExpression() != null) {
            json.put(FIELD_CRON_EXPRESSION, setting.getCronExpression());
        }
        return json;
    }

    private JSONObject asJsonObject(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            return null;
        }
        JSONObject json = new JSONObject();
        map.forEach((key, item) -> {
            if (key != null) {
                json.put(String.valueOf(key), item);
            }
        });
        return json;
    }

    private List<Object> toList(Object value) {
        if (!(value instanceof List<?> list)) {
            return null;
        }
        return new ArrayList<>(list);
    }

    private boolean isEmptyTime(Object time) {
        if (time == null) {
            return true;
        }
        if (time instanceof String text) {
            return text.isBlank();
        }
        if (time instanceof List<?> list) {
            return list.isEmpty();
        }
        return false;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /**
     * 待规范化的原始设置，兼容数据库存储与接口入参两种来源
     */
    private record RawSetting(Boolean enabled, String scheduleType, Object time, List<Object> days,
                              String intervalUnit, Object intervalValue, String cronExpression, String syncType) {
    }

    /**
     * 触发时间序列，用于校验最小同步间隔
     */
    private interface FireSource {

        LocalDateTime next(LocalDateTime after);
    }

    private record CronFireSource(CronExpression expression) implements FireSource {

        @Override
        public LocalDateTime next(LocalDateTime after) {
            // 补 1 秒，保证严格取下一次触发时间（所有表达式秒字段均为 0）
            return expression.next(after.plusSeconds(1));
        }
    }

    private record IntervalFireSource(Duration interval) implements FireSource {

        @Override
        public LocalDateTime next(LocalDateTime after) {
            return after.plus(interval);
        }
    }
}
