package com.unify.onyak.domain.notifications;

import com.unify.onyak.domain.notifications.controller.PushTokenController;
import com.unify.onyak.domain.notifications.dto.request.PushTokenRegisterRequest;
import com.unify.onyak.domain.notifications.entity.PushPlatform;
import com.unify.onyak.domain.notifications.service.PushTokenService;
import com.unify.onyak.global.config.SecurityConfig;
import com.unify.onyak.global.jwt.JwtAuthenticationEntryPoint;
import com.unify.onyak.global.jwt.JwtProvider;
import com.unify.onyak.global.security.CustomUserDetails;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PushTokenController.class)
@Import({SecurityConfig.class, JwtAuthenticationEntryPoint.class})
class PushTokenControllerTest {

    private static final String TOKEN = "ExponentPushToken[xxxxxxxxxxxxxxxxxxxxxx]";

    @Autowired MockMvc mockMvc;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean PushTokenService pushTokenService;

    private final CustomUserDetails guardian = new CustomUserDetails(3L, "a@a.com", null, "ROLE_GUARDIAN");

    private RequestPostProcessor loggedIn(CustomUserDetails user) {
        return authentication(new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    @Test
    void 미인증_요청은_거부된다() throws Exception {
        mockMvc.perform(post("/push-tokens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + TOKEN + "\",\"platform\":\"ANDROID\"}"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(pushTokenService);
    }

    @Test
    void 로그인한_사용자는_Expo_토큰을_등록한다() throws Exception {
        mockMvc.perform(post("/push-tokens").with(loggedIn(guardian))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + TOKEN + "\",\"platform\":\"IOS\"}"))
                .andExpect(status().isOk());

        verify(pushTokenService).register(eq(guardian), eq(new PushTokenRegisterRequest(TOKEN, PushPlatform.IOS)));
    }

    @Test
    void Expo_형식이_아닌_토큰은_400() throws Exception {
        mockMvc.perform(post("/push-tokens").with(loggedIn(guardian))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"fcm-raw-token-abc\",\"platform\":\"ANDROID\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(pushTokenService);
    }

    @Test
    void 플랫폼이_없거나_모르는_값이면_400() throws Exception {
        mockMvc.perform(post("/push-tokens").with(loggedIn(guardian))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + TOKEN + "\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/push-tokens").with(loggedIn(guardian))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + TOKEN + "\",\"platform\":\"WEB\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(pushTokenService);
    }

    @Test
    void 로그아웃_전에_토큰을_해제한다() throws Exception {
        mockMvc.perform(delete("/push-tokens").with(loggedIn(guardian))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + TOKEN + "\"}"))
                .andExpect(status().isOk());

        verify(pushTokenService).unregister(guardian, TOKEN);
    }
}
