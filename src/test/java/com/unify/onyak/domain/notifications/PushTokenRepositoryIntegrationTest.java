package com.unify.onyak.domain.notifications;

import com.unify.onyak.domain.notifications.entity.PushPlatform;
import com.unify.onyak.domain.notifications.entity.PushToken;
import com.unify.onyak.domain.notifications.entity.RecipientType;
import com.unify.onyak.domain.notifications.repository.PushTokenRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PushTokenRepositoryIntegrationTest {

    @Autowired
    private PushTokenRepository pushTokenRepository;

    // 실제 DB 를 같이 쓰므로 테스트마다 겹치지 않는 토큰·소유자 id 를 쓴다 (@DataJpaTest 가 끝나면 롤백)
    private static String newToken() {
        return "ExponentPushToken[" + UUID.randomUUID() + "]";
    }

    private static long newOwnerId() {
        return 900_000_000L + (long) (Math.random() * 1_000_000);
    }

    @Test
    void 같은_토큰을_다른_계정이_등록하면_소유자가_바뀌고_한_행만_남는다() {
        String token = newToken();
        long guardianId = newOwnerId();
        long wardId = newOwnerId();

        pushTokenRepository.upsert(token, "GUARDIAN", guardianId, "ANDROID");
        pushTokenRepository.upsert(token, "WARD", wardId, "IOS");

        assertTrue(pushTokenRepository.findByOwnerTypeAndOwnerId(RecipientType.GUARDIAN, guardianId).isEmpty());
        List<PushToken> owned = pushTokenRepository.findByOwnerTypeAndOwnerId(RecipientType.WARD, wardId);
        assertEquals(1, owned.size());
        assertEquals(token, owned.get(0).getToken());
        assertEquals(PushPlatform.IOS, owned.get(0).getPlatform());
    }

    @Test
    void 한_계정은_여러_기기_토큰을_가질_수_있다() {
        long guardianId = newOwnerId();

        pushTokenRepository.upsert(newToken(), "GUARDIAN", guardianId, "ANDROID");
        pushTokenRepository.upsert(newToken(), "GUARDIAN", guardianId, "IOS");

        assertEquals(2, pushTokenRepository.findByOwnerTypeAndOwnerId(RecipientType.GUARDIAN, guardianId).size());
    }

    @Test
    void 해제는_본인_토큰만_지운다() {
        String token = newToken();
        long ownerId = newOwnerId();
        pushTokenRepository.upsert(token, "GUARDIAN", ownerId, "ANDROID");

        assertEquals(0, pushTokenRepository.deleteOwned(token, RecipientType.GUARDIAN, ownerId + 1));
        assertEquals(0, pushTokenRepository.deleteOwned(token, RecipientType.WARD, ownerId));
        assertEquals(1, pushTokenRepository.deleteOwned(token, RecipientType.GUARDIAN, ownerId));
        assertTrue(pushTokenRepository.findByOwnerTypeAndOwnerId(RecipientType.GUARDIAN, ownerId).isEmpty());
    }

    @Test
    void 탈퇴_정리는_지정한_소유자들의_토큰만_지운다() {
        long ward1 = newOwnerId();
        long ward2 = newOwnerId();
        long other = newOwnerId();
        pushTokenRepository.upsert(newToken(), "WARD", ward1, "ANDROID");
        pushTokenRepository.upsert(newToken(), "WARD", ward2, "ANDROID");
        pushTokenRepository.upsert(newToken(), "WARD", other, "ANDROID");

        int deleted = pushTokenRepository.deleteAllByOwners(RecipientType.WARD, List.of(ward1, ward2));

        assertEquals(2, deleted);
        assertEquals(1, pushTokenRepository.findByOwnerTypeAndOwnerId(RecipientType.WARD, other).size());
    }

    @Test
    void 만료된_토큰_정리는_지정한_토큰만_지운다() {
        long guardianId = newOwnerId();
        String gone = newToken();
        String alive = newToken();
        pushTokenRepository.upsert(gone, "GUARDIAN", guardianId, "ANDROID");
        pushTokenRepository.upsert(alive, "GUARDIAN", guardianId, "ANDROID");

        assertEquals(1, pushTokenRepository.deleteByTokens(List.of(gone)));

        List<PushToken> left = pushTokenRepository.findByOwnerTypeAndOwnerId(RecipientType.GUARDIAN, guardianId);
        assertEquals(1, left.size());
        assertEquals(alive, left.get(0).getToken());
    }
}
