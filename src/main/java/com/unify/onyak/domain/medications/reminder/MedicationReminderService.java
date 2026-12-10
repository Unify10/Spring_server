package com.unify.onyak.domain.medications.reminder;

import com.unify.onyak.domain.medications.entity.Medication;
import com.unify.onyak.domain.medications.policy.KoreanDate;
import com.unify.onyak.domain.medications.repository.MedicationCheckRepository;
import com.unify.onyak.domain.medications.repository.MedicationRepository;
import com.unify.onyak.domain.notifications.entity.Notification;
import com.unify.onyak.domain.notifications.entity.RecipientType;
import com.unify.onyak.domain.notifications.repository.NotificationRepository;
import com.unify.onyak.domain.notifications.service.PushNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 복용 시각이 된 약을 찾아 피보호자에게 알림 내역을 남기고 푸시를 보낸다.
 * <ul>
 *   <li>시각은 한국 시간 기준. 서버 시계(UTC)와 상관없다.</li>
 *   <li>최근 {@value #LOOKBACK_MINUTES}분을 함께 훑어서 재시작·지연으로 놓친 분도 보낸다.</li>
 *   <li>같은 피보호자·날짜·시각은 Redis 키로 한 번만 보낸다 (재시작, 중복 실행 대비).</li>
 *   <li>같은 시각의 약 여러 개는 알림 하나로 묶는다.</li>
 *   <li>이미 복약 체크한 약은 뺀다.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MedicationReminderService {

    static final int LOOKBACK_MINUTES = 5;
    static final Duration SENT_KEY_TTL = Duration.ofDays(2);
    static final String TITLE = "복약 시간이에요";
    static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private final MedicationRepository medicationRepository;
    private final MedicationCheckRepository medicationCheckRepository;
    private final NotificationRepository notificationRepository;
    private final PushNotificationService pushNotificationService;
    private final StringRedisTemplate redisTemplate;

    /** @param now 한국 시간 현재 시각 */
    public void sendDue(LocalDateTime now) {
        LocalDateTime end = now.truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime start = end.minusMinutes(LOOKBACK_MINUTES - 1);

        // 자정을 걸치면 날짜가 둘이 된다
        Map<LocalDate, List<Medication>> candidatesByDate = new LinkedHashMap<>();
        for (LocalDateTime slot = start; !slot.isAfter(end); slot = slot.plusMinutes(1)) {
            candidatesByDate.computeIfAbsent(slot.toLocalDate(), medicationRepository::findReminderCandidates);
        }

        // (피보호자, 날짜시각) 별로 약을 모은다. 시간 순으로 보낸다.
        Map<LocalDateTime, Map<Long, List<Medication>>> due = new TreeMap<>();
        for (LocalDateTime slot = start; !slot.isAfter(end); slot = slot.plusMinutes(1)) {
            LocalTime time = slot.toLocalTime();
            for (Medication medication : candidatesByDate.get(slot.toLocalDate())) {
                if (isScheduledAt(medication, time)) {
                    due.computeIfAbsent(slot, k -> new LinkedHashMap<>())
                            .computeIfAbsent(medication.getWard().getId(), k -> new ArrayList<>())
                            .add(medication);
                }
            }
        }

        due.forEach((slot, byWard) -> byWard.forEach((wardId, medications) -> {
            try {
                remind(wardId, slot, medications);
            } catch (RuntimeException e) {
                // 한 명 실패가 다른 피보호자 알림을 막지 않도록
                log.warn("복약 알림 처리 중 오류 wardId={} at={}", wardId, slot, e);
            }
        }));
    }

    private void remind(Long wardId, LocalDateTime slot, List<Medication> medications) {
        List<Medication> notChecked = medications.stream()
                .filter(m -> !alreadyChecked(m, slot))
                .toList();
        if (notChecked.isEmpty()) {
            return;
        }

        // 먼저 키를 잡은 실행만 보낸다
        Boolean claimed = redisTemplate.opsForValue().setIfAbsent(sentKey(wardId, slot), "1", SENT_KEY_TTL);
        if (!Boolean.TRUE.equals(claimed)) {
            return;
        }

        String body = message(notChecked);
        Notification notification = notificationRepository.save(Notification.createMedReminder(wardId, body));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("type", "MED_REMINDER");
        if (notification != null && notification.getId() != null) {
            data.put("notification_id", notification.getId());
        }
        data.put("ward_id", wardId);
        data.put("medication_ids", notChecked.stream().map(Medication::getId).toList());
        data.put("schedule_date", slot.toLocalDate().toString());
        data.put("schedule_time", slot.toLocalTime().format(HH_MM));

        pushNotificationService.sendToOwner(RecipientType.WARD, wardId, TITLE, body, data);
    }

    private boolean alreadyChecked(Medication medication, LocalDateTime slot) {
        LocalDate date = slot.toLocalDate();
        OffsetDateTime from = date.atStartOfDay(KoreanDate.ZONE).toOffsetDateTime();
        OffsetDateTime to = date.plusDays(1).atStartOfDay(KoreanDate.ZONE).toOffsetDateTime();
        return medicationCheckRepository.existsChecked(medication.getId(), scheduledTime(medication, slot.toLocalTime()), from, to);
    }

    private static boolean isScheduledAt(Medication medication, LocalTime time) {
        return scheduledTime(medication, time) != null;
    }

    // 저장된 시각(초 포함 가능)을 그대로 돌려줘야 복약 체크 조회가 맞는다
    private static LocalTime scheduledTime(Medication medication, LocalTime minute) {
        return medication.getScheduleTimes().stream()
                .filter(t -> t.truncatedTo(ChronoUnit.MINUTES).equals(minute))
                .findFirst()
                .orElse(null);
    }

    static String sentKey(Long wardId, LocalDateTime slot) {
        return "med:reminder:" + wardId + ":" + slot.toLocalDate() + ":" + slot.toLocalTime().format(HH_MM);
    }

    /** 예: "타이레놀정500밀리그람 1정, 아모디핀정 1정 드실 시간이에요." */
    static String message(List<Medication> medications) {
        List<String> items = medications.stream()
                .map(m -> (shortName(m.getDrug().getName()) + " " + m.getDosage()).trim())
                .toList();
        return String.join(", ", items) + " 드실 시간이에요.";
    }

    // 허가 품목명 뒤의 괄호(성분 등)는 알림에서 뺀다
    static String shortName(String name) {
        if (name == null) {
            return "약";
        }
        int paren = name.indexOf('(');
        String trimmed = (paren > 0 ? name.substring(0, paren) : name).trim();
        return trimmed.isEmpty() ? name.trim() : trimmed;
    }
}
