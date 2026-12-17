package com.unify.onyak.domain.notifications.service;

import com.unify.onyak.domain.notifications.dto.request.PushTokenRegisterRequest;
import com.unify.onyak.global.security.CustomUserDetails;

public interface PushTokenService {

    void register(CustomUserDetails userDetails, PushTokenRegisterRequest request);

    void unregister(CustomUserDetails userDetails, String token);
}
