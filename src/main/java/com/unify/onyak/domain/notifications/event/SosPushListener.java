package com.unify.onyak.domain.notifications.event;

import com.unify.onyak.domain.notifications.service.PushNotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * SOS 저장이 커밋된 뒤에만, 요청 스레드와 따로 푸시를 보낸다.
 * - 저장이 롤백되면 푸시도 나가지 않는다.
 * - Expo 가 느리거나 실패해도 SOS 응답과 알림 내역에는 영향이 없다.
 */
@Component
@RequiredArgsConstructor
public class SosPushListener {

    private final PushNotificationService pushNotificationService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSosCreated(SosCreatedEvent event) {
        pushNotificationService.sendSos(event);
    }
}
