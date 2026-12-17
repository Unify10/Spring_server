package com.unify.onyak.domain.notifications.push;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class ExpoPushClientTest {

    static final String URL = "http://expo/push/send";

    @Test
    void 메시지를_camelCase_JSON_배열로_보내고_결과를_순서대로_돌려준다() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ExpoPushClient client = new ExpoPushClient(builder, URL, "");

        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
                .andExpect(jsonPath("$[0].to").value("ExponentPushToken[a]"))
                .andExpect(jsonPath("$[0].title").value("긴급 SOS"))
                .andExpect(jsonPath("$[0].priority").value("high"))
                .andExpect(jsonPath("$[0].data.ward_id").value(7))
                // null 필드는 보내지 않는다
                .andExpect(jsonPath("$[0].channelId").doesNotExist())
                .andRespond(withSuccess("""
                        {"data":[
                          {"status":"ok","id":"t-1"},
                          {"status":"error","message":"not registered","details":{"error":"DeviceNotRegistered"}}
                        ]}
                        """, MediaType.APPLICATION_JSON));

        List<ExpoPushTicket> tickets = client.send(List.of(
                ExpoPushMessage.urgent("ExponentPushToken[a]", "긴급 SOS", "철수님", Map.of("ward_id", 7)),
                ExpoPushMessage.urgent("ExponentPushToken[b]", "긴급 SOS", "철수님", Map.of("ward_id", 7))
        ));

        assertThat(tickets).hasSize(2);
        assertThat(tickets.get(0).isOk()).isTrue();
        assertThat(tickets.get(1).isOk()).isFalse();
        assertThat(tickets.get(1).isDeviceNotRegistered()).isTrue();
        server.verify();
    }

    @Test
    void 액세스_토큰이_있으면_Bearer_헤더를_붙인다() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ExpoPushClient client = new ExpoPushClient(builder, URL, "secret-token");

        server.expect(requestTo(URL))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer secret-token"))
                .andRespond(withSuccess("{\"data\":[{\"status\":\"ok\"}]}", MediaType.APPLICATION_JSON));

        client.send(List.of(ExpoPushMessage.urgent("ExponentPushToken[a]", "t", "b", Map.of())));

        server.verify();
    }

    @Test
    void 백_개가_넘으면_나눠서_보낸다() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ExpoPushClient client = new ExpoPushClient(builder, URL, "");

        String hundredOk = "{\"data\":[" + String.join(",", java.util.Collections.nCopies(100, "{\"status\":\"ok\"}")) + "]}";
        server.expect(requestTo(URL))
                .andExpect(jsonPath("$.length()").value(100))
                .andRespond(withSuccess(hundredOk, MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL))
                .andExpect(jsonPath("$.length()").value(1))
                .andRespond(withSuccess("{\"data\":[{\"status\":\"ok\"}]}", MediaType.APPLICATION_JSON));

        List<ExpoPushMessage> messages = IntStream.range(0, 101)
                .mapToObj(i -> ExpoPushMessage.urgent("ExponentPushToken[" + i + "]", "t", "b", Map.of()))
                .toList();

        assertThat(client.send(messages)).hasSize(101);
        server.verify();
    }

    @Test
    void Expo가_5xx면_예외를_던진다() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ExpoPushClient client = new ExpoPushClient(builder, URL, "");

        server.expect(times(1), requestTo(URL)).andRespond(withServerError());

        assertThatThrownBy(() -> client.send(List.of(ExpoPushMessage.urgent("ExponentPushToken[a]", "t", "b", Map.of()))))
                .isInstanceOf(RuntimeException.class);
    }
}
