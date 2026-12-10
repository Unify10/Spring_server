package com.unify.onyak.domain.notifications.service;

import com.unify.onyak.domain.notifications.event.SosCreatedEvent;

public interface PushNotificationService {

    /** 보호자의 모든 기기로 SOS 푸시를 보낸다. 실패해도 예외를 던지지 않는다. */
    void sendSos(SosCreatedEvent event);
}
