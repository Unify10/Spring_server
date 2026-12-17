package com.unify.onyak.domain.notifications;

import com.unify.onyak.domain.notifications.dto.request.PushTokenRegisterRequest;
import com.unify.onyak.domain.notifications.entity.PushPlatform;
import com.unify.onyak.domain.notifications.entity.RecipientType;
import com.unify.onyak.domain.notifications.repository.PushTokenRepository;
import com.unify.onyak.domain.notifications.service.impl.PushTokenServiceImpl;
import com.unify.onyak.global.security.CustomUserDetails;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PushTokenServiceTest {

    private static final String TOKEN = "ExponentPushToken[xxxxxxxxxxxxxxxxxxxxxx]";

    @Mock private PushTokenRepository pushTokenRepository;

    @InjectMocks
    private PushTokenServiceImpl pushTokenService;

    @Test
    void 보호자_토큰은_GUARDIAN_users_id로_등록한다() {
        CustomUserDetails guardian = new CustomUserDetails(3L, "a@a.com", null, "ROLE_GUARDIAN");

        pushTokenService.register(guardian, new PushTokenRegisterRequest(TOKEN, PushPlatform.ANDROID));

        verify(pushTokenRepository).upsert(TOKEN, "GUARDIAN", 3L, "ANDROID");
    }

    @Test
    void 피보호자_토큰은_WARD_wards_id로_등록한다() {
        CustomUserDetails ward = new CustomUserDetails(7L, "7", null, "ROLE_WARD");

        pushTokenService.register(ward, new PushTokenRegisterRequest(TOKEN, PushPlatform.IOS));

        verify(pushTokenRepository).upsert(TOKEN, "WARD", 7L, "IOS");
    }

    @Test
    void 해제는_요청한_계정의_토큰만_지운다() {
        CustomUserDetails guardian = new CustomUserDetails(3L, "a@a.com", null, "ROLE_GUARDIAN");

        pushTokenService.unregister(guardian, TOKEN);

        verify(pushTokenRepository).deleteOwned(TOKEN, RecipientType.GUARDIAN, 3L);
    }
}
