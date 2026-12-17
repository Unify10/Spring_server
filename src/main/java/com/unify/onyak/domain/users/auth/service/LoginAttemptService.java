package com.unify.onyak.domain.users.auth.service;

// 이메일 로그인 비밀번호 대입 방지 — 같은 이메일로 연속 실패한 횟수를 센다
public interface LoginAttemptService {
    boolean isBlocked(String email);

    void recordFailure(String email);

    void reset(String email);
}
