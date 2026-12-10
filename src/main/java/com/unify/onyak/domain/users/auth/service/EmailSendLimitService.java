package com.unify.onyak.domain.users.auth.service;

public interface EmailSendLimitService {

    void record(String purpose, String email);
}
