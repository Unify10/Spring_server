package com.unify.onyak.domain.notifications.push;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Map;

/**
 * Expo 가 메시지마다 돌려주는 결과. status 는 "ok" 또는 "error".
 * error 이고 details.error 가 DeviceNotRegistered 면 앱이 지워졌거나 토큰이 바뀐 것이라 토큰을 버린다.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ExpoPushTicket(
        String status,
        String id,
        String message,
        Map<String, Object> details
) {
    public boolean isOk() {
        return "ok".equals(status);
    }

    public boolean isDeviceNotRegistered() {
        return details != null && "DeviceNotRegistered".equals(details.get("error"));
    }
}
