package com.unify.onyak.domain.users.auth.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.redis.core.RedisHash;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@RedisHash(value = "email_verification", timeToLive = 300)
public class EmailVerification {

    @Id
    private String email;

    private String code;

    private boolean verified;

    // 코드 틀린 횟수. 한도를 넘으면 저장값을 지워 재발송을 강제한다
    private int failedAttempts;

    public EmailVerification(String email, String code, boolean verified) {
        this(email, code, verified, 0);
    }

    public EmailVerification withFailedAttempt() {
        return new EmailVerification(email, code, verified, failedAttempts + 1);
    }
}
