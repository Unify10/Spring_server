package com.unify.onyak.domain.notifications;

import com.unify.onyak.domain.notifications.entity.PushToken;
import com.unify.onyak.domain.notifications.entity.RecipientType;
import com.unify.onyak.domain.notifications.event.SosCreatedEvent;
import com.unify.onyak.domain.notifications.push.ExpoPushClient;
import com.unify.onyak.domain.notifications.push.ExpoPushMessage;
import com.unify.onyak.domain.notifications.push.ExpoPushTicket;
import com.unify.onyak.domain.notifications.repository.PushTokenRepository;
import com.unify.onyak.domain.notifications.service.impl.PushNotificationServiceImpl;
import com.unify.onyak.domain.users.auth.entity.User;
import com.unify.onyak.domain.users.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class PushNotificationServiceTest {

    UserRepository userRepository;
    PushTokenRepository pushTokenRepository;
    ExpoPushClient expoPushClient;
    PushNotificationServiceImpl service;

    final SosCreatedEvent event = new SosCreatedEvent(11L, 3L, 7L, "철수님의 긴급 SOS 요청이 발생했습니다.", 35.1, 128.9);

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        pushTokenRepository = mock(PushTokenRepository.class);
        expoPushClient = mock(ExpoPushClient.class);
        service = new PushNotificationServiceImpl(userRepository, pushTokenRepository, expoPushClient);
    }

    private void guardianWithSosPush(Boolean enabled) {
        User guardian = mock(User.class);
        when(guardian.getSosPushEnabled()).thenReturn(enabled);
        when(userRepository.findById(3L)).thenReturn(Optional.of(guardian));
    }

    private static PushToken token(String value) {
        PushToken token = mock(PushToken.class);
        when(token.getToken()).thenReturn(value);
        return token;
    }

    @Test
    @SuppressWarnings("unchecked")
    void 보호자의_모든_기기로_SOS_푸시를_보낸다() {
        guardianWithSosPush(true);
        List<PushToken> tokens = List.of(token("ExponentPushToken[a]"), token("ExponentPushToken[b]"));
        when(pushTokenRepository.findByOwnerTypeAndOwnerId(RecipientType.GUARDIAN, 3L)).thenReturn(tokens);
        when(expoPushClient.send(anyList())).thenReturn(List.of(
                new ExpoPushTicket("ok", "t1", null, null),
                new ExpoPushTicket("ok", "t2", null, null)));

        service.sendSos(event);

        ArgumentCaptor<List<ExpoPushMessage>> captor = ArgumentCaptor.forClass(List.class);
        verify(expoPushClient).send(captor.capture());
        List<ExpoPushMessage> sent = captor.getValue();

        assertThat(sent).extracting(ExpoPushMessage::to)
                .containsExactly("ExponentPushToken[a]", "ExponentPushToken[b]");
        ExpoPushMessage first = sent.get(0);
        assertThat(first.title()).isEqualTo("긴급 SOS");
        assertThat(first.body()).isEqualTo(event.message());
        assertThat(first.priority()).isEqualTo("high");
        assertThat(first.data()).containsAllEntriesOf(Map.of(
                "type", "SOS",
                "notification_id", 11L,
                "ward_id", 7L,
                "location_lat", 35.1,
                "location_lng", 128.9));

        verify(pushTokenRepository, never()).deleteByTokens(any());
    }

    @Test
    void 등록되지_않은_기기_토큰은_지운다() {
        guardianWithSosPush(true);
        List<PushToken> tokens = List.of(token("ExponentPushToken[a]"), token("ExponentPushToken[gone]"));
        when(pushTokenRepository.findByOwnerTypeAndOwnerId(RecipientType.GUARDIAN, 3L)).thenReturn(tokens);
        when(expoPushClient.send(anyList())).thenReturn(List.of(
                new ExpoPushTicket("ok", "t1", null, null),
                new ExpoPushTicket("error", null, "not registered", Map.of("error", "DeviceNotRegistered"))));

        service.sendSos(event);

        verify(pushTokenRepository).deleteByTokens(List.of("ExponentPushToken[gone]"));
    }

    @Test
    void 다른_이유로_실패한_토큰은_지우지_않는다() {
        guardianWithSosPush(true);
        List<PushToken> tokens = List.of(token("ExponentPushToken[a]"));
        when(pushTokenRepository.findByOwnerTypeAndOwnerId(RecipientType.GUARDIAN, 3L)).thenReturn(tokens);
        when(expoPushClient.send(anyList())).thenReturn(List.of(
                new ExpoPushTicket("error", null, "rate limited", Map.of("error", "MessageRateExceeded"))));

        service.sendSos(event);

        verify(pushTokenRepository, never()).deleteByTokens(any());
    }

    @Test
    void 보호자가_SOS_알림을_껐으면_보내지_않는다() {
        guardianWithSosPush(false);

        service.sendSos(event);

        verifyNoInteractions(pushTokenRepository, expoPushClient);
    }

    @Test
    void 등록된_기기가_없으면_보내지_않는다() {
        guardianWithSosPush(true);
        when(pushTokenRepository.findByOwnerTypeAndOwnerId(RecipientType.GUARDIAN, 3L)).thenReturn(List.of());

        service.sendSos(event);

        verifyNoInteractions(expoPushClient);
    }

    @Test
    void Expo_호출이_실패해도_예외를_밖으로_던지지_않는다() {
        guardianWithSosPush(true);
        List<PushToken> tokens = List.of(token("ExponentPushToken[a]"));
        when(pushTokenRepository.findByOwnerTypeAndOwnerId(RecipientType.GUARDIAN, 3L)).thenReturn(tokens);
        when(expoPushClient.send(anyList())).thenThrow(new IllegalStateException("expo down"));

        assertThatCode(() -> service.sendSos(event)).doesNotThrowAnyException();
        verify(pushTokenRepository, never()).deleteByTokens(any());
    }
}
