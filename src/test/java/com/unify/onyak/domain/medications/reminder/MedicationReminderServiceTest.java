package com.unify.onyak.domain.medications.reminder;

import com.unify.onyak.domain.drugs.entity.Drug;
import com.unify.onyak.domain.medications.entity.Medication;
import com.unify.onyak.domain.medications.repository.MedicationCheckRepository;
import com.unify.onyak.domain.medications.repository.MedicationRepository;
import com.unify.onyak.domain.notifications.entity.Notification;
import com.unify.onyak.domain.notifications.entity.NotificationType;
import com.unify.onyak.domain.notifications.entity.RecipientType;
import com.unify.onyak.domain.notifications.repository.NotificationRepository;
import com.unify.onyak.domain.notifications.service.PushNotificationService;
import com.unify.onyak.domain.wards.auth.entity.Ward;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static com.unify.onyak.domain.medications.support.MedicationFixtures.drug;
import static com.unify.onyak.domain.medications.support.MedicationFixtures.medication;
import static com.unify.onyak.domain.medications.support.MedicationFixtures.ward;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class MedicationReminderServiceTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 10);

    MedicationRepository medicationRepository;
    MedicationCheckRepository medicationCheckRepository;
    NotificationRepository notificationRepository;
    PushNotificationService pushNotificationService;
    ValueOperations<String, String> valueOps;
    MedicationReminderService service;

    final Ward ward7 = ward(7L, 3L);
    final Drug tylenol = drug(1L, "195700020", "타이레놀정500밀리그람(아세트아미노펜)", List.of("아세트아미노펜"));
    final Drug amlo = drug(2L, "200000001", "아모디핀정", List.of("암로디핀"));

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        medicationRepository = mock(MedicationRepository.class);
        medicationCheckRepository = mock(MedicationCheckRepository.class);
        notificationRepository = mock(NotificationRepository.class);
        pushNotificationService = mock(PushNotificationService.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        // 기본: 처음 보내는 슬롯
        when(valueOps.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        service = new MedicationReminderService(medicationRepository, medicationCheckRepository,
                notificationRepository, pushNotificationService, redisTemplate);
    }

    private static LocalDateTime at(LocalDate date, int h, int m, int s) {
        return LocalDateTime.of(date, LocalTime.of(h, m, s));
    }

    @Test
    @SuppressWarnings("unchecked")
    void 복용_시각이_되면_피보호자에게_알림을_저장하고_푸시를_보낸다() {
        Medication m = medication(10L, ward7, tylenol, List.of(LocalTime.of(8, 0), LocalTime.of(20, 0)));
        when(medicationRepository.findReminderCandidates(TODAY)).thenReturn(List.of(m));

        service.sendDue(at(TODAY, 8, 0, 3));

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(saved.capture());
        assertThat(saved.getValue().getRecipientType()).isEqualTo(RecipientType.WARD);
        assertThat(saved.getValue().getRecipientId()).isEqualTo(7L);
        assertThat(saved.getValue().getType()).isEqualTo(NotificationType.MED_REMINDER);
        assertThat(saved.getValue().getMessage()).isEqualTo("타이레놀정500밀리그람 1정 드실 시간이에요.");

        ArgumentCaptor<Map<String, Object>> data = ArgumentCaptor.forClass(Map.class);
        verify(pushNotificationService).sendToOwner(eq(RecipientType.WARD), eq(7L),
                eq("복약 시간이에요"), eq("타이레놀정500밀리그람 1정 드실 시간이에요."), data.capture());
        assertThat(data.getValue())
                .containsEntry("type", "MED_REMINDER")
                .containsEntry("ward_id", 7L)
                .containsEntry("medication_ids", List.of(10L))
                .containsEntry("schedule_date", "2026-12-10")
                .containsEntry("schedule_time", "08:00");

        verify(valueOps).setIfAbsent("med:reminder:7:2026-12-10:08:00", "1", MedicationReminderService.SENT_KEY_TTL);
    }

    @Test
    void 복용_시각이_아니면_보내지_않는다() {
        Medication m = medication(10L, ward7, tylenol, List.of(LocalTime.of(8, 0)));
        when(medicationRepository.findReminderCandidates(TODAY)).thenReturn(List.of(m));

        service.sendDue(at(TODAY, 8, 10, 0));

        verifyNoInteractions(notificationRepository, pushNotificationService);
    }

    @Test
    void 같은_시각의_약_여러_개는_알림_하나로_묶는다() {
        Medication m1 = medication(10L, ward7, tylenol, List.of(LocalTime.of(8, 0)));
        Medication m2 = medication(11L, ward7, amlo, List.of(LocalTime.of(8, 0)));
        when(medicationRepository.findReminderCandidates(TODAY)).thenReturn(List.of(m1, m2));

        service.sendDue(at(TODAY, 8, 0, 0));

        verify(notificationRepository, times(1)).save(any());
        verify(pushNotificationService).sendToOwner(eq(RecipientType.WARD), eq(7L), anyString(),
                eq("타이레놀정500밀리그람 1정, 아모디핀정 1정 드실 시간이에요."), anyMap());
    }

    @Test
    void 피보호자가_다르면_각각_보낸다() {
        Ward ward8 = ward(8L, 3L);
        Medication m1 = medication(10L, ward7, tylenol, List.of(LocalTime.of(8, 0)));
        Medication m2 = medication(20L, ward8, tylenol, List.of(LocalTime.of(8, 0)));
        when(medicationRepository.findReminderCandidates(TODAY)).thenReturn(List.of(m1, m2));

        service.sendDue(at(TODAY, 8, 0, 0));

        verify(pushNotificationService).sendToOwner(eq(RecipientType.WARD), eq(7L), anyString(), anyString(), anyMap());
        verify(pushNotificationService).sendToOwner(eq(RecipientType.WARD), eq(8L), anyString(), anyString(), anyMap());
    }

    @Test
    void 이미_보낸_시각이면_다시_보내지_않는다() {
        Medication m = medication(10L, ward7, tylenol, List.of(LocalTime.of(8, 0)));
        when(medicationRepository.findReminderCandidates(TODAY)).thenReturn(List.of(m));
        when(valueOps.setIfAbsent(eq("med:reminder:7:2026-12-10:08:00"), anyString(), any(Duration.class))).thenReturn(false);

        service.sendDue(at(TODAY, 8, 1, 0));

        verifyNoInteractions(notificationRepository, pushNotificationService);
    }

    @Test
    void 몇_분_늦게_실행돼도_놓친_시각을_보낸다() {
        Medication m = medication(10L, ward7, tylenol, List.of(LocalTime.of(8, 0)));
        when(medicationRepository.findReminderCandidates(TODAY)).thenReturn(List.of(m));

        // 08:00 실행을 놓치고 08:04 에 처음 실행 (최근 5분 안)
        service.sendDue(at(TODAY, 8, 4, 0));
        verify(pushNotificationService).sendToOwner(eq(RecipientType.WARD), eq(7L), anyString(), anyString(), anyMap());
    }

    @Test
    void 너무_늦은_시각은_보내지_않는다() {
        Medication m = medication(10L, ward7, tylenol, List.of(LocalTime.of(8, 0)));
        when(medicationRepository.findReminderCandidates(TODAY)).thenReturn(List.of(m));

        service.sendDue(at(TODAY, 8, 5, 0));

        verifyNoInteractions(pushNotificationService);
    }

    @Test
    void 자정을_걸치면_전날_약도_확인한다() {
        LocalDate yesterday = TODAY.minusDays(1);
        Medication m = medication(10L, ward7, tylenol, List.of(LocalTime.of(23, 58)));
        when(medicationRepository.findReminderCandidates(yesterday)).thenReturn(List.of(m));
        when(medicationRepository.findReminderCandidates(TODAY)).thenReturn(List.of(m));

        service.sendDue(at(TODAY, 0, 1, 0));

        verify(valueOps).setIfAbsent(eq("med:reminder:7:2026-12-09:23:58"), anyString(), any(Duration.class));
        verify(pushNotificationService, times(1)).sendToOwner(any(), any(), anyString(), anyString(), anyMap());
    }

    @Test
    void 이미_복약_체크한_약은_알림에서_뺀다() {
        Medication m1 = medication(10L, ward7, tylenol, List.of(LocalTime.of(8, 0)));
        Medication m2 = medication(11L, ward7, amlo, List.of(LocalTime.of(8, 0)));
        when(medicationRepository.findReminderCandidates(TODAY)).thenReturn(List.of(m1, m2));
        when(medicationCheckRepository.existsChecked(eq(10L), eq(LocalTime.of(8, 0)), any(), any())).thenReturn(true);

        service.sendDue(at(TODAY, 8, 0, 0));

        verify(pushNotificationService).sendToOwner(eq(RecipientType.WARD), eq(7L), anyString(),
                eq("아모디핀정 1정 드실 시간이에요."), anyMap());
    }

    @Test
    void 모두_체크했으면_보내지_않고_발송_기록도_남기지_않는다() {
        Medication m = medication(10L, ward7, tylenol, List.of(LocalTime.of(8, 0)));
        when(medicationRepository.findReminderCandidates(TODAY)).thenReturn(List.of(m));
        when(medicationCheckRepository.existsChecked(eq(10L), any(), any(), any())).thenReturn(true);

        service.sendDue(at(TODAY, 8, 0, 0));

        verifyNoInteractions(notificationRepository, pushNotificationService);
        verify(valueOps, never()).setIfAbsent(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void 한_명의_처리가_실패해도_다른_피보호자는_보낸다() {
        Ward ward8 = ward(8L, 3L);
        Medication m1 = medication(10L, ward7, tylenol, List.of(LocalTime.of(8, 0)));
        Medication m2 = medication(20L, ward8, tylenol, List.of(LocalTime.of(8, 0)));
        when(medicationRepository.findReminderCandidates(TODAY)).thenReturn(List.of(m1, m2));
        when(valueOps.setIfAbsent(eq("med:reminder:7:2026-12-10:08:00"), anyString(), any(Duration.class)))
                .thenThrow(new IllegalStateException("redis down"));

        service.sendDue(at(TODAY, 8, 0, 0));

        verify(pushNotificationService, never()).sendToOwner(any(), eq(7L), anyString(), anyString(), anyMap());
        verify(pushNotificationService).sendToOwner(eq(RecipientType.WARD), eq(8L), anyString(), anyString(), anyMap());
    }

    @Test
    void 약_이름의_괄호는_알림에서_뺀다() {
        assertThat(MedicationReminderService.shortName("타이레놀정500밀리그람(아세트아미노펜)")).isEqualTo("타이레놀정500밀리그람");
        assertThat(MedicationReminderService.shortName("아모디핀정")).isEqualTo("아모디핀정");
        assertThat(MedicationReminderService.shortName("(수출명)ABC")).isEqualTo("(수출명)ABC");
        assertThat(MedicationReminderService.shortName(null)).isEqualTo("약");
    }
}
