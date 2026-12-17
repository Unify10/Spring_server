package com.unify.onyak.domain.notifications.service;

import com.unify.onyak.domain.notifications.entity.RecipientType;
import com.unify.onyak.domain.notifications.event.SosCreatedEvent;

import java.util.Map;

public interface PushNotificationService {

    /** 보호자의 모든 기기로 SOS 푸시를 보낸다. 실패해도 예외를 던지지 않는다. */
    void sendSos(SosCreatedEvent event);

    /**
     * 한 사람(보호자 또는 피보호자)의 모든 기기로 푸시를 보낸다. 실패해도 예외를 던지지 않는다.
     * 알림 수신 설정 확인은 호출하는 쪽에서 한다.
     */
    void sendToOwner(RecipientType ownerType, Long ownerId, String title, String body, Map<String, Object> data);
}
