package com.maxkb4j.trigger.controller;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.util.ClientIpResolver;
import com.maxkb4j.trigger.entity.EventTriggerEntity;
import com.maxkb4j.trigger.enums.TriggerType;
import com.maxkb4j.trigger.service.IEventTriggerService;
import com.maxkb4j.trigger.service.TriggerTaskExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * is_active 为 NULL 的历史数据（或绕过 service 校验的写入）不能让 webhook 抛 NPE，
 * 必须按「未启用」处理。
 */
class WebhookTriggerControllerTest {

    private IEventTriggerService eventTriggerService;
    private TriggerTaskExecutor triggerTaskExecutor;
    private WebhookTriggerController controller;

    @BeforeEach
    void setUp() {
        eventTriggerService = mock(IEventTriggerService.class);
        triggerTaskExecutor = mock(TriggerTaskExecutor.class);
        ClientIpResolver clientIpResolver = mock(ClientIpResolver.class);
        when(clientIpResolver.getIp()).thenReturn("127.0.0.1");
        controller = new WebhookTriggerController(eventTriggerService, triggerTaskExecutor, clientIpResolver);
    }

    @Test
    void nullIsActiveIsRejectedAsDisabled() {
        when(eventTriggerService.getById("trigger-1")).thenReturn(eventTrigger(null));

        R<Boolean> result = controller.webhook("trigger-1", new JSONObject());

        assertThat(result.getData()).isNull();
        assertThat(result.getMessage()).isEqualTo("trigger.event.disabled");
        verifyNoInteractions(triggerTaskExecutor);
    }

    @Test
    void disabledTriggerIsRejected() {
        when(eventTriggerService.getById("trigger-1")).thenReturn(eventTrigger(Boolean.FALSE));

        R<Boolean> result = controller.webhook("trigger-1", new JSONObject());

        assertThat(result.getData()).isNull();
        assertThat(result.getMessage()).isEqualTo("trigger.event.disabled");
        verifyNoInteractions(triggerTaskExecutor);
    }

    private EventTriggerEntity eventTrigger(Boolean isActive) {
        EventTriggerEntity trigger = new EventTriggerEntity();
        trigger.setId("trigger-1");
        trigger.setTriggerType(TriggerType.EVENT.name());
        trigger.setIsActive(isActive);
        return trigger;
    }
}
