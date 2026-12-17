package com.unify.onyak.domain.medications.reminder;

import com.unify.onyak.domain.drugs.entity.Drug;
import com.unify.onyak.domain.drugs.repository.DrugRepository;
import com.unify.onyak.domain.medications.entity.Medication;
import com.unify.onyak.domain.medications.repository.MedicationRepository;
import com.unify.onyak.domain.users.auth.entity.Gender;
import com.unify.onyak.domain.users.auth.entity.User;
import com.unify.onyak.domain.users.auth.repository.UserRepository;
import com.unify.onyak.domain.wards.auth.entity.Ward;
import com.unify.onyak.domain.wards.auth.repository.WardRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** 복약 알림 후보 조회 쿼리가 실제 DB 에서 조건대로 걸러내는지. */
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class MedicationReminderCandidatesIntegrationTest {

    static final LocalDate DAY = LocalDate.of(2026, 12, 10);
    static final List<LocalTime> EIGHT = List.of(LocalTime.of(8, 0));

    @Autowired MedicationRepository medicationRepository;
    @Autowired DrugRepository drugRepository;
    @Autowired UserRepository userRepository;
    @Autowired WardRepository wardRepository;

    User guardian;

    @BeforeEach
    void setUp() {
        guardian = userRepository.saveAndFlush(User.createLocal(
                "guardian-" + UUID.randomUUID() + "@test.com", "password-hash", "보호자", "010-0000-0000",
                LocalDate.of(1990, 1, 1), 70.0f, 175.0f, Gender.M, null, true, true, true));
    }

    private Ward ward(boolean medicationPushEnabled) {
        return wardRepository.saveAndFlush(Ward.createLocal(guardian, "피보호자", LocalDate.of(1948, 1, 1),
                50.0f, 160.0f, Gender.F, false, medicationPushEnabled, true));
    }

    private Drug drug() {
        String seq = String.valueOf(Math.abs(UUID.randomUUID().getMostSignificantBits()) % 1_000_000_000L);
        return drugRepository.saveAndFlush(Drug.create(seq, "테스트정" + seq, List.of("성분"), "제약사", null, null, null));
    }

    private Medication save(Ward ward, LocalDate start, boolean pushEnabled) {
        return medicationRepository.saveAndFlush(Medication.create(ward, drug(), "1정", start, EIGHT, pushEnabled));
    }

    private List<Long> candidateIds() {
        return medicationRepository.findReminderCandidates(DAY).stream().map(Medication::getId).toList();
    }

    @Test
    void 복용_중이고_알림이_켜진_약만_고른다() {
        Ward on = ward(true);
        Ward off = ward(false);

        Medication ok = save(on, DAY.minusDays(3), true);
        Medication medPushOff = save(on, DAY.minusDays(3), false);
        Medication wardPushOff = save(off, DAY.minusDays(3), true);
        Medication notStarted = save(on, DAY.plusDays(1), true);
        Medication startsToday = save(on, DAY, true);

        Medication stopped = save(on, DAY.minusDays(10), true);
        stopped.stop(DAY.minusDays(1));
        medicationRepository.saveAndFlush(stopped);

        List<Long> ids = candidateIds();

        assertThat(ids).contains(ok.getId(), startsToday.getId());
        assertThat(ids).doesNotContain(medPushOff.getId(), wardPushOff.getId(), notStarted.getId(), stopped.getId());
    }

    @Test
    void 조회한_약은_약과_피보호자를_바로_쓸_수_있다() {
        Ward on = ward(true);
        Medication ok = save(on, DAY, true);

        Medication found = medicationRepository.findReminderCandidates(DAY).stream()
                .filter(m -> m.getId().equals(ok.getId()))
                .findFirst()
                .orElseThrow();

        assertThat(found.getWard().getId()).isEqualTo(on.getId());
        assertThat(found.getDrug().getName()).startsWith("테스트정");
        assertThat(found.getScheduleTimes()).containsExactly(LocalTime.of(8, 0));
    }
}
