package com.unify.onyak.domain.notifications.dto.request;

import com.unify.onyak.domain.notifications.entity.PushPlatform;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PushTokenRegisterRequest(
        @NotBlank
        @Size(max = 255)
        @Pattern(regexp = PushTokenRegisterRequest.EXPO_TOKEN, message = "Expo 푸시 토큰 형식이 아닙니다.")
        String token,

        @NotNull
        PushPlatform platform
) {
    // ExponentPushToken[xxxx] (구버전 ExpoPushToken[xxxx] 포함)
    public static final String EXPO_TOKEN = "^Expo(nent)?PushToken\\[[^\\]]+]$";
}
