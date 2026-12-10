package com.unify.onyak.domain.notifications.controller;

import com.unify.onyak.domain.notifications.dto.request.PushTokenDeleteRequest;
import com.unify.onyak.domain.notifications.dto.request.PushTokenRegisterRequest;
import com.unify.onyak.domain.notifications.service.PushTokenService;
import com.unify.onyak.global.response.ApiResponse;
import com.unify.onyak.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/push-tokens")
public class PushTokenController {

    private final PushTokenService pushTokenService;

    // 로그인 직후 / 앱 시작 시 / 토큰이 바뀌었을 때 등록 (같은 토큰을 여러 번 보내도 된다)
    @PostMapping
    public ApiResponse<Void> register(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestBody @Valid PushTokenRegisterRequest request
    ) {
        pushTokenService.register(userDetails, request);
        return ApiResponse.ok(null);
    }

    // 로그아웃 직전에 해제 (POST /auth/logout 보다 먼저 호출해야 access token 이 유효하다)
    @DeleteMapping
    public ApiResponse<Void> unregister(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestBody @Valid PushTokenDeleteRequest request
    ) {
        pushTokenService.unregister(userDetails, request.token());
        return ApiResponse.ok(null);
    }
}
