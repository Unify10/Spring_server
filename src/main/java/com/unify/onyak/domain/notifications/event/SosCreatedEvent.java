package com.unify.onyak.domain.notifications.event;

/** SOS 알림 내역이 저장된 뒤 푸시 발송에 넘기는 값. */
public record SosCreatedEvent(
        Long notificationId,
        Long guardianId,
        Long wardId,
        String message,
        Double locationLat,
        Double locationLng
) {
}
