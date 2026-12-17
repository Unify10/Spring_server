package com.unify.onyak.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

// @Scheduled 사용 (복약 알림). 스레드 하나로 매분 실행된다.
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
