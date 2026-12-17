package com.unify.onyak.domain.users.auth.service.impl;

import com.unify.onyak.domain.users.auth.entity.EmailVerification;
import com.unify.onyak.domain.users.auth.error.exception.EmailCodeAttemptsExceededException;
import com.unify.onyak.domain.users.auth.error.exception.EmailCodeMismatchException;
import com.unify.onyak.domain.users.auth.error.exception.EmailSendFailedException;
import com.unify.onyak.domain.users.auth.policy.UserValidationPolicy;
import com.unify.onyak.domain.users.auth.repository.EmailVerificationRepository;
import com.unify.onyak.domain.users.auth.service.EmailSendLimitService;
import com.unify.onyak.domain.users.auth.service.EmailVerificationService;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;

@Slf4j
@RequiredArgsConstructor
@Service
public class EmailVerificationServiceImpl implements EmailVerificationService {

    private static final String CODE_CHARACTERS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final int CODE_LENGTH = 6;
    static final int MAX_FAILED_ATTEMPTS = 5;
    private static final SecureRandom RANDOM = new SecureRandom();
    private final EmailVerificationRepository emailVerificationRepository;
    private final JavaMailSender emailSender;
    private final UserValidationPolicy userValidationPolicy;
    private final EmailSendLimitService emailSendLimitService;

    @Override
    public void sendCode(String email) {
        userValidationPolicy.validateDuplicateEmail(email);
        emailSendLimitService.record("verification", email);

        String code = generateRandomCode(CODE_LENGTH);

        sendMail(email, "[온약] 회원님의 인증코드는 " + code + "입니다", buildVerificationEmailHtml(code));

        emailVerificationRepository.save(new EmailVerification(email, code, false));
    }

    @Override
    public void verifyCode(String email, String code) {
        // email 은 @Id 라 보조 색인이 없다. 파생 쿼리(existsByEmailAndCode)는 항상 false 가 되므로
        // id 로 직접 조회한 뒤 코드를 비교한다.
        EmailVerification stored = emailVerificationRepository.findById(email)
                .orElseThrow(EmailCodeMismatchException::new);

        if (!sameCode(stored.getCode(), code)) {
            // 6자리 코드를 계속 찍어 맞히지 못하게, 5번 틀리면 코드를 버리고 재발송을 요구한다
            EmailVerification failed = stored.withFailedAttempt();
            if (failed.getFailedAttempts() >= MAX_FAILED_ATTEMPTS) {
                emailVerificationRepository.deleteById(email);
                throw new EmailCodeAttemptsExceededException();
            }
            emailVerificationRepository.save(failed);
            throw new EmailCodeMismatchException();
        }

        emailVerificationRepository.save(new EmailVerification(email, code, true));
    }

    private void sendMail(String email, String title, String content) {
        MimeMessage message = emailSender.createMimeMessage();

        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, true);
            helper.setTo(email);
            helper.setSubject(title);
            helper.setText(content, true);// true를 설정해서 HTML을 사용 가능하게 함
            helper.setReplyTo("dowan1220@dgsw.hs.kr");
            emailSender.send(message);
        } catch (MessagingException | MailException e) {
            log.error("이메일 인증코드 발송 실패 email={}", email, e);
            throw new EmailSendFailedException();
        }
    }

    private String buildVerificationEmailHtml(String code) {
        return """
                <div style="background-color:#f2f3f5; padding:40px 0; font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;">
                  <div style="max-width:480px; margin:0 auto; background-color:#ffffff; border-radius:8px; overflow:hidden;">
                    <div style="background-color:#f2f3f5; padding:32px 0; text-align:center;">
                      <span style="font-size:22px; font-weight:700; color:#111111;">온약</span>
                    </div>
                    <div style="padding:32px;">
                      <p style="font-size:15px; color:#333333; line-height:1.6; margin:0 0 24px;">
                        아래 인증코드를 회원가입 화면에 입력해주세요.
                      </p>
                      <div style="background-color:#f2f3f5; border-radius:6px; padding:24px; text-align:center; margin-bottom:24px;">
                        <span style="font-size:32px; font-weight:700; letter-spacing:4px; color:#111111;">%s</span>
                      </div>
                      <p style="font-size:13px; color:#767676; line-height:1.6; margin:0;">
                        이 코드는 5분간 유효하며, 다른 사람과 절대 공유하지 마세요.<br/>
                        본인이 요청하지 않았다면 이 메일을 무시해도 됩니다.
                      </p>
                    </div>
                  </div>
                </div>
                """.formatted(code);
    }

    //
    private String generateRandomCode(int length) {
        StringBuilder sb = new StringBuilder();
        // 인증코드는 예측할 수 없어야 하므로 SecureRandom 을 쓴다 (ThreadLocalRandom 은 출력에서 다음 값을 추정할 수 있다)
        for (int i = 0; i < length; i++) {
            sb.append(CODE_CHARACTERS.charAt(RANDOM.nextInt(CODE_CHARACTERS.length())));
        }

        return sb.toString();
    }

    private static boolean sameCode(String expected, String actual) {
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
    }
}
