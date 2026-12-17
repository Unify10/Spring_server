package com.unify.onyak.domain.medications.reminder;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 운영 설정(enabled=true)에서 스케줄러가 매분 실행으로 등록되는지 (시간대는 @Scheduled zone=Asia/Seoul). 실제 발송 로직은 서비스 테스트에서 본다. */
@SpringBootTest(properties = "medication.reminder.enabled=true")
class MedicationReminderSchedulerRegistrationTest {

    @Autowired List<ScheduledTaskHolder> holders;

    // 테스트 중 매분 실행이 실제 DB·Redis 를 건드리지 않도록
    @MockitoBean MedicationReminderService medicationReminderService;

    @Test
    void 매분_실행으로_등록된다() {
        List<CronTrigger> triggers = holders.stream()
                .flatMap(h -> h.getScheduledTasks().stream())
                .map(t -> t.getTask())
                .filter(CronTask.class::isInstance)
                .map(CronTask.class::cast)
                .filter(t -> t.toString().contains("MedicationReminderScheduler"))
                .map(t -> (CronTrigger) t.getTrigger())
                .toList();

        assertThat(triggers).hasSize(1);
        assertThat(triggers.get(0).getExpression()).isEqualTo("0 * * * * *");
    }
}
