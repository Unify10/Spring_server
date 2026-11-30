package com.unify.onyak.domain.users.auth.service.impl;

import com.unify.onyak.domain.users.auth.error.exception.EmailSendLimitExceededException;
import com.unify.onyak.domain.users.auth.policy.UserValidationPolicy;
import com.unify.onyak.domain.users.auth.repository.EmailVerificationRepository;
import com.unify.onyak.domain.users.auth.service.EmailSendLimitService;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceImplTest {

    private static final String EMAIL = "test@example.com";

    @Mock private EmailVerificationRepository emailVerificationRepository;
    @Mock private JavaMailSender emailSender;
    @Mock private UserValidationPolicy userValidationPolicy;
    @Mock private EmailSendLimitService emailSendLimitService;

    @InjectMocks
    private EmailVerificationServiceImpl emailVerificationService;

    @Test
    @DisplayName("발송 횟수를 넘기면 메일을 보내지 않고 코드도 덮어쓰지 않는다")
    void 발송_횟수를_넘기면_보내지_않는다() {
        doThrow(new EmailSendLimitExceededException())
                .when(emailSendLimitService).record("verification", EMAIL);

        assertThatThrownBy(() -> emailVerificationService.sendCode(EMAIL))
                .isInstanceOf(EmailSendLimitExceededException.class);

        verify(emailSender, never()).send(any(MimeMessage.class));
        verify(emailVerificationRepository, never()).save(any());
    }
}
