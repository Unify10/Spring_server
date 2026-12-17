package com.unify.onyak.domain.wards.auth.service.impl;

import com.unify.onyak.domain.wards.auth.service.WardLoginAttemptService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class WardLoginAttemptServiceImpl implements WardLoginAttemptService {

    private final StringRedisTemplate redisTemplate;

    @Override
    public void recordFailure(String ip){
        Long count = redisTemplate.opsForValue().increment(keyOf(ip));
        // 특정 ip 실패 횟수 redis에 저장
        if(count == null){
            return;
        }
        if(count == 1L){
            // 첫 실패 시점 부터 5분 뒤에 redis에서 자동 삭제
            redisTemplate.expire(keyOf(ip), Duration.ofMinutes(5));
            return;
        }
        // 첫 실패 때 INCR 직후 EXPIRE 가 실패하면 만료 없는 키가 남아 그 IP 가 영구 차단된다.
        // 만료가 안 걸린 키(-1)를 보면 다시 걸어 준다.
        Long ttl = redisTemplate.getExpire(keyOf(ip));
        if(ttl != null && ttl == -1L){
            redisTemplate.expire(keyOf(ip), Duration.ofMinutes(5));
        }
    }

    @Override
    public boolean isBlocked(String ip){
            String count = redisTemplate.opsForValue().get(keyOf(ip));
            return count != null && Long.parseLong(count) >= 5; // null이 아니고 시도 횟수 5회 이상이면 true 반환
    }

    private String keyOf(String ip){
        return "ward:login:attempt:"+ip;
    }
}
