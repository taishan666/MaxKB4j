package com.maxkb4j.knowledge.service;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.knowledge.consts.KnowledgeType;
import com.maxkb4j.knowledge.dto.KnowledgeSyncSettingDTO;
import com.maxkb4j.knowledge.entity.KnowledgeEntity;
import com.maxkb4j.knowledge.vo.KnowledgeSyncSettingVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link KnowledgeSyncSettingService} 定时同步设置校验与规范化测试。
 */
@ExtendWith(MockitoExtension.class)
class KnowledgeSyncSettingServiceTest {

    private static final String KNOWLEDGE_ID = "knowledge-1";

    @Mock
    private IKnowledgeService knowledgeService;

    @InjectMocks
    private KnowledgeSyncSettingService knowledgeSyncSettingService;

    @Test
    void getSetting_returnsDefaultWhenMetaMissing() {
        when(knowledgeService.getById(KNOWLEDGE_ID)).thenReturn(knowledge(KnowledgeType.WEB, null));

        KnowledgeSyncSettingVO setting = knowledgeSyncSettingService.getSetting(KNOWLEDGE_ID);

        assertThat(setting.getEnabled()).isFalse();
        assertThat(setting.getScheduleType()).isEqualTo("daily");
        assertThat(setting.getTime()).containsExactly("01:00");
        assertThat(setting.getSyncType()).isEqualTo("incremental");
        assertThat(setting.getDays()).isNull();
    }

    @Test
    void getSetting_rejectsUnsupportedKnowledgeType() {
        when(knowledgeService.getById(KNOWLEDGE_ID)).thenReturn(knowledge(KnowledgeType.BASE, null));

        assertThatThrownBy(() -> knowledgeSyncSettingService.getSetting(KNOWLEDGE_ID))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void updateSetting_persistsNormalizedSettingAndKeepsOtherMeta() {
        JSONObject meta = new JSONObject();
        meta.put("sourceUrl", "https://maxkb.cn");
        when(knowledgeService.getById(KNOWLEDGE_ID)).thenReturn(knowledge(KnowledgeType.WEB, meta));

        KnowledgeSyncSettingDTO dto = dto("weekly");
        dto.setEnabled(true);
        dto.setTime(List.of("02:30"));
        dto.setDays(List.of(1, 7));
        dto.setSyncType("replace");

        KnowledgeSyncSettingVO setting = knowledgeSyncSettingService.updateSetting(KNOWLEDGE_ID, dto);

        assertThat(setting.getEnabled()).isTrue();
        assertThat(setting.getScheduleType()).isEqualTo("weekly");
        assertThat(setting.getTime()).containsExactly("02:30");
        assertThat(setting.getDays()).containsExactly(1, 7);
        assertThat(setting.getSyncType()).isEqualTo("replace");

        ArgumentCaptor<KnowledgeEntity> captor = ArgumentCaptor.forClass(KnowledgeEntity.class);
        verify(knowledgeService).updateById(captor.capture());
        JSONObject saved = captor.getValue().getMeta();
        assertThat(saved.getString("sourceUrl")).isEqualTo("https://maxkb.cn");
        JSONObject stored = saved.getJSONObject("sync_setting");
        assertThat(stored.getBooleanValue("enabled")).isTrue();
        assertThat(stored.getString("schedule_type")).isEqualTo("weekly");
        assertThat(stored.getJSONArray("days")).containsExactly(1, 7);
    }

    @Test
    void updateSetting_rejectsTimesCloserThanFiveMinutes() {
        when(knowledgeService.getById(KNOWLEDGE_ID)).thenReturn(knowledge(KnowledgeType.WEB, new JSONObject()));

        KnowledgeSyncSettingDTO dto = dto("daily");
        dto.setTime(List.of("01:00", "01:04"));

        assertThatThrownBy(() -> knowledgeSyncSettingService.updateSetting(KNOWLEDGE_ID, dto))
                .isInstanceOf(ApiException.class);
        verify(knowledgeService, never()).updateById(any());
    }

    @Test
    void updateSetting_rejectsMissingTime() {
        when(knowledgeService.getById(KNOWLEDGE_ID)).thenReturn(knowledge(KnowledgeType.WEB, new JSONObject()));

        KnowledgeSyncSettingDTO dto = dto("daily");

        assertThatThrownBy(() -> knowledgeSyncSettingService.updateSetting(KNOWLEDGE_ID, dto))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void updateSetting_rejectsInvalidCronExpression() {
        when(knowledgeService.getById(KNOWLEDGE_ID)).thenReturn(knowledge(KnowledgeType.WEB, new JSONObject()));

        KnowledgeSyncSettingDTO dto = dto("cron");
        dto.setCronExpression("0 0 1 * * *");

        assertThatThrownBy(() -> knowledgeSyncSettingService.updateSetting(KNOWLEDGE_ID, dto))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void updateSetting_acceptsIntervalAndCron() {
        when(knowledgeService.getById(KNOWLEDGE_ID)).thenReturn(knowledge(KnowledgeType.WORKFLOW, new JSONObject()));

        KnowledgeSyncSettingDTO interval = dto("interval");
        interval.setIntervalUnit("hours");
        interval.setIntervalValue(2);
        assertThat(knowledgeSyncSettingService.updateSetting(KNOWLEDGE_ID, interval).getIntervalValue()).isEqualTo(2);

        KnowledgeSyncSettingDTO cron = dto("cron");
        cron.setCronExpression("30 1 * * 1");
        KnowledgeSyncSettingVO setting = knowledgeSyncSettingService.updateSetting(KNOWLEDGE_ID, cron);
        assertThat(setting.getCronExpression()).isEqualTo("30 1 * * 1");
    }

    @Test
    void updateSetting_rejectsNonIntegerIntervalValue() {
        when(knowledgeService.getById(KNOWLEDGE_ID)).thenReturn(knowledge(KnowledgeType.WEB, new JSONObject()));

        KnowledgeSyncSettingDTO dto = dto("interval");
        dto.setIntervalUnit("minutes");
        dto.setIntervalValue("10");

        assertThatThrownBy(() -> knowledgeSyncSettingService.updateSetting(KNOWLEDGE_ID, dto))
                .isInstanceOf(ApiException.class);
    }

    private KnowledgeSyncSettingDTO dto(String scheduleType) {
        KnowledgeSyncSettingDTO dto = new KnowledgeSyncSettingDTO();
        dto.setEnabled(false);
        dto.setScheduleType(scheduleType);
        dto.setSyncType("incremental");
        return dto;
    }

    private KnowledgeEntity knowledge(int type, JSONObject meta) {
        KnowledgeEntity knowledge = new KnowledgeEntity();
        knowledge.setId(KNOWLEDGE_ID);
        knowledge.setType(type);
        knowledge.setMeta(meta);
        return knowledge;
    }
}
