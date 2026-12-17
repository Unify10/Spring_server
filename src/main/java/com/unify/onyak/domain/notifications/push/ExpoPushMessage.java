package com.unify.onyak.domain.notifications.push;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

/**
 * Expo 푸시 API 요청 한 건 (https://docs.expo.dev/push-notifications/sending-notifications/).
 * Expo 는 camelCase 필드를 받으므로 앱 API 의 SNAKE_CASE 설정과 상관없이 이 이름 그대로 보낸다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ExpoPushMessage(
        String to,
        String title,
        String body,
        Map<String, Object> data,
        String sound,
        String priority,
        String channelId
) {
    // 안드로이드에서 바로 뜨도록 high, 소리는 기본음. 채널은 앱이 만든 기본 채널을 쓴다.
    public static ExpoPushMessage urgent(String to, String title, String body, Map<String, Object> data) {
        return new ExpoPushMessage(to, title, body, data, "default", "high", null);
    }
}
