package com.maxkb4j.start.config;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;

/**
 * Jackson 日期反序列化兼容配置。
 * <p>
 * {@code spring.jackson.date-format} 会让 ObjectMapper 固定使用 {@code yyyy-MM-dd HH:mm:ss}
 * 解析 {@link Date}，客户端提交 ISO-8601（如 {@code 2026-12-30T01:04:32.872Z}）时直接返回 400。
 * 这里仅为 {@link Date} 注册宽松反序列化器，序列化格式保持不变，避免影响前端展示。
 *
 * @author tarzan
 */
@Configuration
public class JacksonConfig {

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer flexibleDateDeserializerCustomizer() {
        return builder -> builder.deserializerByType(Date.class, new FlexibleDateDeserializer());
    }

    /**
     * 同时兼容 ISO-8601、{@code yyyy-MM-dd HH:mm:ss} 与毫秒时间戳的日期反序列化器。
     * 不带时区偏移的字符串按 ObjectMapper 配置的时区（spring.jackson.time-zone）解析，
     * 与序列化保持一致。
     */
    public static class FlexibleDateDeserializer extends JsonDeserializer<Date> {

        private static final List<DateTimeFormatter> LOCAL_DATE_TIME_FORMATS = List.of(
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS"),
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
                DateTimeFormatter.ISO_LOCAL_DATE_TIME);

        private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;

        @Override
        public Date deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
            if (p.hasToken(JsonToken.VALUE_NUMBER_INT) || p.hasToken(JsonToken.VALUE_NUMBER_FLOAT)) {
                return new Date(p.getLongValue());
            }
            if (!p.hasToken(JsonToken.VALUE_STRING)) {
                return (Date) ctxt.handleUnexpectedToken(Date.class, p);
            }
            String text = p.getText().trim();
            if (text.isEmpty()) {
                return null;
            }
            Date date = parse(text, zoneOf(ctxt));
            if (date == null) {
                return (Date) ctxt.handleWeirdStringValue(Date.class, text,
                        "日期格式无法解析，仅支持 ISO-8601（如 2026-12-30T01:04:32.872Z）、yyyy-MM-dd HH:mm:ss 与毫秒时间戳");
            }
            return date;
        }

        private static Date parse(String text, ZoneId zone) {
            if (isDigits(text)) {
                try {
                    return new Date(Long.parseLong(text));
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
            // ISO-8601：日期与时间之间可能是空格而非 T
            String iso = text.length() > 10 && text.charAt(10) == ' '
                    ? text.substring(0, 10) + 'T' + text.substring(11)
                    : text;
            try {
                return Date.from(OffsetDateTime.parse(iso, DateTimeFormatter.ISO_OFFSET_DATE_TIME).toInstant());
            } catch (DateTimeParseException ignored) {
                // 继续尝试其他格式
            }
            try {
                return Date.from(ZonedDateTime.parse(iso, DateTimeFormatter.ISO_ZONED_DATE_TIME).toInstant());
            } catch (DateTimeParseException ignored) {
                // 继续尝试其他格式
            }
            for (DateTimeFormatter formatter : LOCAL_DATE_TIME_FORMATS) {
                try {
                    return toDate(LocalDateTime.parse(iso, formatter), zone);
                } catch (DateTimeParseException ignored) {
                    // 继续尝试其他格式
                }
            }
            try {
                return toDate(LocalDate.parse(iso, DATE_FORMAT).atStartOfDay(), zone);
            } catch (DateTimeParseException ignored) {
                return null;
            }
        }

        private static Date toDate(LocalDateTime dateTime, ZoneId zone) {
            return Date.from(dateTime.atZone(zone).toInstant());
        }

        private static boolean isDigits(String text) {
            for (int i = 0; i < text.length(); i++) {
                if (!Character.isDigit(text.charAt(i))) {
                    return false;
                }
            }
            return true;
        }

        private static ZoneId zoneOf(DeserializationContext ctxt) {
            TimeZone timeZone = ctxt.getTimeZone();
            return timeZone != null ? timeZone.toZoneId() : ZoneId.systemDefault();
        }
    }
}
