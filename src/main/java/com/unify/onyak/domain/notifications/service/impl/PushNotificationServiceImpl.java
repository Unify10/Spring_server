package com.unify.onyak.domain.notifications.service.impl;

import com.unify.onyak.domain.notifications.entity.PushToken;
import com.unify.onyak.domain.notifications.entity.RecipientType;
import com.unify.onyak.domain.notifications.event.SosCreatedEvent;
import com.unify.onyak.domain.notifications.push.ExpoPushClient;
import com.unify.onyak.domain.notifications.push.ExpoPushMessage;
import com.unify.onyak.domain.notifications.push.ExpoPushTicket;
import com.unify.onyak.domain.notifications.repository.PushTokenRepository;
import com.unify.onyak.domain.notifications.service.PushNotificationService;
import com.unify.onyak.domain.users.auth.entity.User;
import com.unify.onyak.domain.users.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PushNotificationServiceImpl implements PushNotificationService {

    static final String SOS_TITLE = "긴급 SOS";

    private final UserRepository userRepository;
    private final PushTokenRepository pushTokenRepository;
    private final ExpoPushClient expoPushClient;

    @Override
    public void sendSos(SosCreatedEvent event) {
        try {
            // 보호자가 설정에서 SOS 알림을 끈 경우 보내지 않는다 (알림 내역에는 이미 저장돼 있다)
            boolean enabled = userRepository.findById(event.guardianId())
                    .map(User::getSosPushEnabled)
                    .map(Boolean.TRUE::equals)
                    .orElse(false);
            if (!enabled) {
                log.info("SOS 푸시 생략 (알림 꺼짐 또는 보호자 없음) guardianId={}", event.guardianId());
                return;
            }
        } catch (RuntimeException e) {
            log.warn("SOS 푸시 설정 조회 중 오류 guardianId={}", event.guardianId(), e);
            return;
        }

        sendToOwner(RecipientType.GUARDIAN, event.guardianId(), SOS_TITLE, event.message(), sosData(event));
    }

    @Override
    public void sendToOwner(RecipientType ownerType, Long ownerId, String title, String body, Map<String, Object> data) {
        try {
            List<PushToken> tokens = pushTokenRepository.findByOwnerTypeAndOwnerId(ownerType, ownerId);
            if (tokens.isEmpty()) {
                log.info("푸시 생략 (등록된 기기 없음) {}={} type={}", ownerType, ownerId, data.get("type"));
                return;
            }

            List<ExpoPushMessage> messages = tokens.stream()
                    .map(token -> ExpoPushMessage.urgent(token.getToken(), title, body, data))
                    .toList();

            List<ExpoPushTicket> tickets = expoPushClient.send(messages);

            List<String> unregistered = new ArrayList<>();
            int ok = 0;
            for (int i = 0; i < tickets.size(); i++) {
                ExpoPushTicket ticket = tickets.get(i);
                if (ticket.isOk()) {
                    ok++;
                } else if (ticket.isDeviceNotRegistered()) {
                    unregistered.add(messages.get(i).to());
                } else {
                    log.warn("푸시 실패 {}={} type={} reason={}", ownerType, ownerId, data.get("type"), ticket.message());
                }
            }

            // 앱이 지워졌거나 토큰이 바뀐 기기는 다음부터 보내지 않도록 정리한다
            if (!unregistered.isEmpty()) {
                pushTokenRepository.deleteByTokens(unregistered);
            }

            log.info("푸시 발송 {}={} type={} 성공={}/{} 정리한토큰={}",
                    ownerType, ownerId, data.get("type"), ok, tickets.size(), unregistered.size());
        } catch (RuntimeException e) {
            // 푸시는 부가 기능이다. 실패해도 알림 내역 저장과 응답에는 영향을 주지 않는다.
            log.warn("푸시 발송 중 오류 {}={} type={}", ownerType, ownerId, data.get("type"), e);
        }
    }

    // 앱이 알림을 눌렀을 때 화면 이동에 쓰는 값. 앱 API 와 같은 snake_case 로 맞춘다.
    private static Map<String, Object> sosData(SosCreatedEvent event) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("type", "SOS");
        if (event.notificationId() != null) data.put("notification_id", event.notificationId());
        data.put("ward_id", event.wardId());
        if (event.locationLat() != null) data.put("location_lat", event.locationLat());
        if (event.locationLng() != null) data.put("location_lng", event.locationLng());
        return data;
    }
}
