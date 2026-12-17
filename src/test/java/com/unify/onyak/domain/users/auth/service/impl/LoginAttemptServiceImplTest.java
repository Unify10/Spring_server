package com.unify.onyak.domain.users.auth.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LoginAttemptServiceImplTest {

    private static final String KEY = "auth:login:attempt:a@a.com";

    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOperations;
    private LoginAttemptServiceImpl service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        service = new LoginAttemptServiceImpl(redisTemplate);
    }

    @Test
    void 실패는_만료가_걸린_키를_먼저_만든_뒤_센다() {
        service.recordFailure("A@a.com");   // 대소문자만 바꿔 제한을 피하지 못한다

        var order = inOrder(valueOperations);
        order.verify(valueOperations).setIfAbsent(KEY, "0", LoginAttemptServiceImpl.WINDOW);
        order.verify(valueOperations).increment(KEY);
    }

    @Test
    void 실패가_한도에_닿으면_막고_그_전에는_막지_않는다() {
        when(valueOperations.get(KEY)).thenReturn("9");
        assertThat(service.isBlocked("a@a.com")).isFalse();

        when(valueOperations.get(KEY)).thenReturn(String.valueOf(LoginAttemptServiceImpl.MAX_FAILED_ATTEMPTS));
        assertThat(service.isBlocked("a@a.com")).isTrue();
    }

    @Test
    void 기록이_없으면_막지_않고_성공하면_기록을_지운다() {
        when(valueOperations.get(KEY)).thenReturn(null);
        assertThat(service.isBlocked("a@a.com")).isFalse();

        service.reset("a@a.com");
        verify(redisTemplate).delete(KEY);
    }
}
