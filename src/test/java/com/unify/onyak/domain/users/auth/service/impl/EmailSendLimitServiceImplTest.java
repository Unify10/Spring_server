package com.unify.onyak.domain.users.auth.service.impl;

import com.unify.onyak.domain.users.auth.error.exception.EmailSendLimitExceededException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailSendLimitServiceImplTest {

    private static final String KEY = "email:send:verification:test@example.com";

    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private EmailSendLimitServiceImpl emailSendLimitService;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    @DisplayName("5번째 발송까지는 허용하고, 키는 1시간 만료로 만든다")
    void 한도까지는_허용한다() {
        when(valueOperations.increment(KEY)).thenReturn(5L);

        assertThatCode(() -> emailSendLimitService.record("verification", "Test@Example.com"))
                .doesNotThrowAnyException();

        verify(valueOperations).setIfAbsent(KEY, "0", EmailSendLimitServiceImpl.WINDOW);
    }

    @Test
    @DisplayName("6번째 발송은 예외를 던진다")
    void 한도를_넘기면_예외를_던진다() {
        when(valueOperations.increment(KEY)).thenReturn(6L);

        assertThatThrownBy(() -> emailSendLimitService.record("verification", "test@example.com"))
                .isInstanceOf(EmailSendLimitExceededException.class);
    }
}
