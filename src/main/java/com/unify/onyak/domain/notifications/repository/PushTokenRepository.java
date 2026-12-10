package com.unify.onyak.domain.notifications.repository;

import com.unify.onyak.domain.notifications.entity.PushToken;
import com.unify.onyak.domain.notifications.entity.RecipientType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

public interface PushTokenRepository extends JpaRepository<PushToken, Long> {

    // 같은 토큰이 다시 오면 소유자·플랫폼만 바꾼다. 동시에 두 번 와도 한 행으로 끝난다 (token UNIQUE).
    @Modifying
    @Query(value = """
            INSERT INTO push_tokens (token, owner_type, owner_id, platform, created_at, updated_at)
            VALUES (:token, :ownerType, :ownerId, :platform, now(), now())
            ON CONFLICT (token) DO UPDATE
               SET owner_type = EXCLUDED.owner_type,
                   owner_id   = EXCLUDED.owner_id,
                   platform   = EXCLUDED.platform,
                   updated_at = now()
            """, nativeQuery = true)
    int upsert(@Param("token") String token,
               @Param("ownerType") String ownerType,
               @Param("ownerId") Long ownerId,
               @Param("platform") String platform);

    // 본인 토큰만 지운다. 없으면 0 (이미 해제됐거나 다른 계정으로 넘어간 토큰)
    @Modifying
    @Query("""
            DELETE FROM PushToken p
            WHERE p.token = :token
              AND p.ownerType = :ownerType
              AND p.ownerId = :ownerId
            """)
    int deleteOwned(@Param("token") String token,
                    @Param("ownerType") RecipientType ownerType,
                    @Param("ownerId") Long ownerId);

    // 회원 탈퇴 시 보호자·피보호자 토큰 정리
    @Modifying
    @Query("DELETE FROM PushToken p WHERE p.ownerType = :ownerType AND p.ownerId IN :ownerIds")
    int deleteAllByOwners(@Param("ownerType") RecipientType ownerType,
                          @Param("ownerIds") Collection<Long> ownerIds);

    // 푸시 발송 시 수신자의 기기 목록
    List<PushToken> findByOwnerTypeAndOwnerId(RecipientType ownerType, Long ownerId);

    // Expo 가 DeviceNotRegistered 로 돌려준 토큰 정리 (발송은 트랜잭션 밖에서 돌아서 여기서 연다)
    @Transactional
    @Modifying
    @Query("DELETE FROM PushToken p WHERE p.token IN :tokens")
    int deleteByTokens(@Param("tokens") Collection<String> tokens);
}
