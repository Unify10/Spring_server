package com.unify.onyak.domain.medications.reminder;

import com.unify.onyak.domain.medications.policy.KoreanDate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 매분 0초(한국 시간)에 복약 알림을 보낸다.
 * medication.reminder.enabled=false 면 등록되지 않는다 (테스트 환경).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "medication.reminder.enabled", havingValue = "true", matchIfMissing = true)
public class MedicationReminderScheduler {

    private final MedicationReminderService medicationReminderService;

    @Scheduled(cron = "0 * * * * *", zone = "Asia/Seoul")
    public void run() {
        try {
            medicationReminderService.sendDue(LocalDateTime.now(KoreanDate.ZONE));
        } catch (RuntimeException e) {
            // 예외가 나도 다음 분 실행은 계속된다. DB 장애 등은 로그로 확인한다.
            log.warn("복약 알림 스케줄 실행 중 오류", e);
        }
    }
}
