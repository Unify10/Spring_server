package com.unify.onyak.domain.users.auth.service.impl;

import com.unify.onyak.domain.users.auth.error.exception.EmailSendLimitExceededException;
import com.unify.onyak.domain.users.auth.service.EmailSendLimitService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class EmailSendLimitServiceImpl implements EmailSendLimitService {

    static final int MAX_SEND_COUNT = 5;
    static final Duration WINDOW = Duration.ofHours(1);

    private final StringRedisTemplate redisTemplate;

    @Override
    public void record(String purpose, String email) {
        // 대소문자만 바꿔 제한을 피하지 못하게 소문자로 맞춘다
        String key = "email:send:" + purpose + ":" + email.toLowerCase(Locale.ROOT);

        // 첫 발송 시점부터 1시간 뒤에 자동 삭제되도록, 만료 시간을 가진 키를 먼저 만든다
        redisTemplate.opsForValue().setIfAbsent(key, "0", WINDOW);
        Long count = redisTemplate.opsForValue().increment(key);

        if (count != null && count > MAX_SEND_COUNT) {
            throw new EmailSendLimitExceededException();
        }
    }
}
