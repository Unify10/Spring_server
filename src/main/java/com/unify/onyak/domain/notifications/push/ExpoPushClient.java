package com.unify.onyak.domain.notifications.push;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Expo 푸시 서버 호출. 서버는 Firebase 키 없이 Expo 토큰과 메시지만 보낸다
 * (FCM 자격 증명은 앱 쪽 EAS 프로젝트에 등록한다).
 * <p>
 * 실패는 예외로 던진다. 호출하는 쪽(PushNotificationService)이 잡아서 로그만 남긴다.
 */
@Component
public class ExpoPushClient {

    // Expo 가 한 요청에 받는 최대 메시지 수
    static final int MAX_BATCH = 100;
    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    private final RestClient restClient;

    @Autowired
    public ExpoPushClient(@Value("${expo.push.url}") String url,
                          @Value("${expo.push.access-token:}") String accessToken) {
        this(RestClient.builder().requestFactory(timeoutRequestFactory()), url, accessToken);
    }

    // 테스트에서 MockRestServiceServer 를 붙인 builder 를 넘기려고 열어둔다.
    ExpoPushClient(RestClient.Builder builder, String url, String accessToken) {
        builder.baseUrl(url).defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
        // Expo 프로젝트에서 "Enhanced security for push" 를 켰을 때만 필요하다
        if (StringUtils.hasText(accessToken)) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
        }
        this.restClient = builder.build();
    }

    private static SimpleClientHttpRequestFactory timeoutRequestFactory() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT);
        factory.setReadTimeout(READ_TIMEOUT);
        return factory;
    }

    /** 메시지 순서대로 결과(ticket)를 돌려준다. */
    public List<ExpoPushTicket> send(List<ExpoPushMessage> messages) {
        List<ExpoPushTicket> tickets = new ArrayList<>();
        for (int from = 0; from < messages.size(); from += MAX_BATCH) {
            List<ExpoPushMessage> chunk = messages.subList(from, Math.min(from + MAX_BATCH, messages.size()));

            ExpoPushResponse response = restClient.post()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(chunk)
                    .retrieve()
                    .body(ExpoPushResponse.class);

            if (response == null || response.data() == null || response.data().size() != chunk.size()) {
                throw new IllegalStateException("Expo 푸시 응답을 해석하지 못했습니다.");
            }
            tickets.addAll(response.data());
        }
        return tickets;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ExpoPushResponse(List<ExpoPushTicket> data) {
    }
}
