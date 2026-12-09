package com.maxkb4j.trigger.service.impl;

import com.maxkb4j.application.service.IApplicationService;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.tool.service.IToolService;
import com.maxkb4j.trigger.service.EventTriggerTaskProcessor;
import com.maxkb4j.trigger.service.IEventTriggerTaskService;
import com.maxkb4j.trigger.service.NextRunTimeCalculator;
import com.maxkb4j.user.service.IUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * isActive 为 null 时必须直接拒绝：event_trigger.is_active 是 NOT NULL 列，
 * 写入 NULL 会让列表过滤、调度判定与 webhook 判定全部失效。
 * baseMapper 保持为 null，因此这些用例能通过说明校验发生在任何写库动作之前。
 */
class EventTriggerServiceImplTest {

    private EventTriggerServiceImpl service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        service = new EventTriggerServiceImpl(
                mock(IEventTriggerTaskService.class),
                mock(IUserService.class),
                mock(IApplicationService.class),
                mock(IToolService.class),
                mock(NextRunTimeCalculator.class),
                mock(EventTriggerTaskProcessor.class),
                mock(ObjectProvider.class),
                mock(UserContext.class));
    }

    @Test
    void batchActivateRejectsNullIsActiveForSingleId() {
        assertThatThrownBy(() -> service.batchActivate("trigger-1", null))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void batchActivateRejectsNullIsActiveForIdList() {
        assertThatThrownBy(() -> service.batchActivate(List.of("trigger-1", "trigger-2"), null))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void batchActivateRejectsNullIsActiveBeforeIdValidation() {
        assertThatThrownBy(() -> service.batchActivate("  ", null))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void batchActivateReturnsFalseForBlankIdWhenIsActiveProvided() {
        assertThat(service.batchActivate("  ", Boolean.TRUE)).isFalse();
    }
}
