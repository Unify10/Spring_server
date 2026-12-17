package com.unify.onyak.domain.notifications.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PushTokenDeleteRequest(
        @NotBlank
        @Size(max = 255)
        @Pattern(regexp = PushTokenRegisterRequest.EXPO_TOKEN, message = "Expo 푸시 토큰 형식이 아닙니다.")
        String token
) {
}
