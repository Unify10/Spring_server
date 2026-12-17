package com.unify.onyak.domain.notifications.service.impl;

import com.unify.onyak.domain.notifications.dto.request.PushTokenRegisterRequest;
import com.unify.onyak.domain.notifications.entity.RecipientType;
import com.unify.onyak.domain.notifications.repository.PushTokenRepository;
import com.unify.onyak.domain.notifications.service.PushTokenService;
import com.unify.onyak.global.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PushTokenServiceImpl implements PushTokenService {

    private final PushTokenRepository pushTokenRepository;

    // 보호자·피보호자 공통. 피보호자 토큰의 userId 는 곧 wardId 다.
    @Override
    @Transactional
    public void register(CustomUserDetails userDetails, PushTokenRegisterRequest request) {
        RecipientType ownerType = RecipientType.from(userDetails.getRoleName());

        pushTokenRepository.upsert(
                request.token(),
                ownerType.name(),
                userDetails.getUserId(),
                request.platform().name()
        );
    }

    // 로그아웃 직전에 앱이 부른다. 본인 토큰이 아니거나 이미 없으면 아무것도 하지 않고 성공으로 끝낸다.
    @Override
    @Transactional
    public void unregister(CustomUserDetails userDetails, String token) {
        RecipientType ownerType = RecipientType.from(userDetails.getRoleName());

        pushTokenRepository.deleteOwned(token, ownerType, userDetails.getUserId());
    }
}
