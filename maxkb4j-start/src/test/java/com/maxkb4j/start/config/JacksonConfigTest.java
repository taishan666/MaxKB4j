package com.maxkb4j.start.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.TimeZone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证日期反序列化兼容配置：spring.jackson.date-format 固定格式后仍能接收 ISO-8601 入参，
 * 且序列化输出格式保持不变。
 */
class JacksonConfigTest {

    private static final ZoneId CONFIGURED_ZONE = ZoneId.of("GMT+8");

    private final ObjectMapper objectMapper = buildObjectMapper();

    private static ObjectMapper buildObjectMapper() {
        Jackson2ObjectMapperBuilder builder = Jackson2ObjectMapperBuilder.json()
                .simpleDateFormat("yyyy-MM-dd HH:mm:ss")
                .timeZone(TimeZone.getTimeZone(CONFIGURED_ZONE));
        new JacksonConfig().flexibleDateDeserializerCustomizer().customize(builder);
        return builder.build();
    }

    @Test
    void iso8601WithZ_isAccepted() throws Exception {
        Holder holder = objectMapper.readValue("{\"expireTime\":\"2026-12-30T01:04:32.872Z\"}", Holder.class);
        assertThat(holder.getExpireTime()).isEqualTo(Date.from(Instant.parse("2026-12-30T01:04:32.872Z")));
    }

    @Test
    void iso8601WithOffset_isAccepted() throws Exception {
        Holder holder = objectMapper.readValue("{\"expireTime\":\"2026-12-30T09:04:32+08:00\"}", Holder.class);
        assertThat(holder.getExpireTime()).isEqualTo(Date.from(Instant.parse("2026-12-30T01:04:32Z")));
    }

    @Test
    void legacyFormat_usesConfiguredTimeZone() throws Exception {
        Holder holder = objectMapper.readValue("{\"expireTime\":\"2026-12-30 01:04:32\"}", Holder.class);
        assertThat(holder.getExpireTime())
                .isEqualTo(Date.from(LocalDateTime.of(2026, 12, 30, 1, 4, 32).atZone(CONFIGURED_ZONE).toInstant()));
    }

    @Test
    void epochMillis_isAccepted() throws Exception {
        Holder holder = objectMapper.readValue("{\"expireTime\":1767135872872}", Holder.class);
        assertThat(holder.getExpireTime()).isEqualTo(new Date(1767135872872L));
    }

    @Test
    void invalidString_isRejected() {
        assertThatThrownBy(() -> objectMapper.readValue("{\"expireTime\":\"not-a-date\"}", Holder.class))
                .hasMessageContaining("日期格式无法解析");
    }

    @Test
    void serialization_keepsConfiguredFormat() throws Exception {
        Holder holder = new Holder();
        holder.setExpireTime(Date.from(Instant.parse("2026-12-30T01:04:32Z")));
        assertThat(objectMapper.writeValueAsString(holder)).isEqualTo("{\"expireTime\":\"2026-12-30 09:04:32\"}");
    }

    public static class Holder {

        private Date expireTime;

        public Date getExpireTime() {
            return expireTime;
        }

        public void setExpireTime(Date expireTime) {
            this.expireTime = expireTime;
        }
    }
}
