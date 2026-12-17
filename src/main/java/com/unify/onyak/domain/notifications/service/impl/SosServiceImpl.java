package com.unify.onyak.domain.notifications.service.impl;

import com.unify.onyak.domain.notifications.entity.Notification;
import com.unify.onyak.domain.notifications.error.exception.WardNotFoundException;
import com.unify.onyak.domain.notifications.service.SosService;
import com.unify.onyak.domain.wards.auth.entity.Ward;

import com.unify.onyak.domain.notifications.repository.NotificationRepository;

import com.unify.onyak.domain.wards.auth.repository.WardRepository;
import com.unify.onyak.domain.notifications.event.SosCreatedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.unify.onyak.domain.notifications.dto.request.SosRequest;

import com.unify.onyak.domain.notifications.error.exception.SosForbiddenException;
import com.unify.onyak.domain.users.auth.entity.Role;

@Service
@RequiredArgsConstructor
public class SosServiceImpl implements SosService {

    private final WardRepository wardRepository;
    private final NotificationRepository notificationRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public void sendSos(Long wardId, Role role, SosRequest request) {
        if (role != Role.WARD) {
            throw new SosForbiddenException();
        }

        Ward ward = wardRepository.findById(wardId)
                .orElseThrow(WardNotFoundException::new);

        Long guardianId = ward.getGuardianId().getId();
        String message = ward.getName() + "님의 긴급 SOS 요청이 발생했습니다.";

        Notification sosNotification = Notification.createSos(
                guardianId,
                message,
                request.locationLat(),
                request.locationLng()
        );

        notificationRepository.save(sosNotification);

        // 푸시는 커밋 후 SosPushListener 가 따로 보낸다 (Expo 장애가 SOS 저장을 막지 않도록)
        eventPublisher.publishEvent(new SosCreatedEvent(
                sosNotification.getId(),
                guardianId,
                wardId,
                message,
                request.locationLat(),
                request.locationLng()
        ));
    }
}
