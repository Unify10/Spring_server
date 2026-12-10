package com.unify.onyak.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

// @Async 사용 (SOS 푸시 발송). 스레드 풀은 Spring Boot 기본 applicationTaskExecutor 를 쓴다.
@Configuration
@EnableAsync
public class AsyncConfig {
}
