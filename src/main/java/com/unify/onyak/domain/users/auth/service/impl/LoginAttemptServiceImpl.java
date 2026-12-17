package com.unify.onyak.domain.users.auth.service.impl;

import com.unify.onyak.domain.users.auth.service.LoginAttemptService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class LoginAttemptServiceImpl implements LoginAttemptService {

    static final int MAX_FAILED_ATTEMPTS = 10;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private final StringRedisTemplate redisTemplate;

    @Override
    public boolean isBlocked(String email) {
        String count = redisTemplate.opsForValue().get(keyOf(email));
        return count != null && Long.parseLong(count) >= MAX_FAILED_ATTEMPTS;
    }

    @Override
    public void recordFailure(String email) {
        String key = keyOf(email);
        // 만료 시간을 가진 키를 먼저 만들어, 증가 뒤 만료 설정이 빠져 영구 차단되는 일이 없게 한다
        redisTemplate.opsForValue().setIfAbsent(key, "0", WINDOW);
        redisTemplate.opsForValue().increment(key);
    }

    @Override
    public void reset(String email) {
        redisTemplate.delete(keyOf(email));
    }

    private String keyOf(String email) {
        // 대소문자만 바꿔 제한을 피하지 못하게 소문자로 맞춘다
        return "auth:login:attempt:" + email.toLowerCase(Locale.ROOT);
    }
}
