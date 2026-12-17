package com.unify.onyak.domain.notifications;

import com.unify.onyak.domain.notifications.event.SosCreatedEvent;
import com.unify.onyak.domain.notifications.service.PushNotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 이벤트가 커밋된 뒤에만, 요청 스레드가 아닌 곳에서 푸시 발송으로 이어지는지 확인한다. */
@SpringBootTest
class SosPushListenerIntegrationTest {

    @Autowired ApplicationEventPublisher eventPublisher;
    @Autowired TransactionTemplate transactionTemplate;

    @MockitoBean PushNotificationService pushNotificationService;

    final SosCreatedEvent event = new SosCreatedEvent(1L, 3L, 7L, "철수님의 긴급 SOS 요청이 발생했습니다.", null, null);

    @Test
    void 커밋되면_다른_스레드에서_푸시를_보낸다() {
        AtomicReference<String> pushThread = new AtomicReference<>();
        doAnswer(inv -> {
            pushThread.set(Thread.currentThread().getName());
            return null;
        }).when(pushNotificationService).sendSos(any());

        transactionTemplate.executeWithoutResult(status -> eventPublisher.publishEvent(event));

        verify(pushNotificationService, timeout(3000)).sendSos(event);
        assertThat(pushThread.get()).isNotEqualTo(Thread.currentThread().getName());
    }

    @Test
    void 롤백되면_푸시를_보내지_않는다() {
        transactionTemplate.executeWithoutResult(status -> {
            eventPublisher.publishEvent(event);
            status.setRollbackOnly();
        });

        verify(pushNotificationService, after(500).never()).sendSos(any());
    }
}
