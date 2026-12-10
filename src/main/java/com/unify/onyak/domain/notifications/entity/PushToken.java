package com.unify.onyak.domain.notifications.entity;

import com.unify.onyak.global.entity.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 기기별 Expo 푸시 토큰 (onyak.sql 의 push_tokens 테이블).
 * <p>
 * 토큰 하나는 마지막으로 등록한 계정 한 곳에만 속한다. 같은 폰에서 계정을 바꾸면 소유자가 바뀌어
 * 이전 계정의 알림이 그 폰으로 가지 않는다. 한 계정은 여러 기기의 토큰을 가질 수 있다.
 * owner 는 notifications 와 같은 규칙(GUARDIAN = users.id, WARD = wards.id)이고 FK 는 없다.
 */
@Entity
@Table(name = "push_tokens", indexes = @Index(name = "idx_push_tokens_owner", columnList = "owner_type, owner_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PushToken extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 255)
    private String token;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_type", nullable = false, length = 10)
    private RecipientType ownerType;

    @Column(name = "owner_id", nullable = false)
    private Long ownerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PushPlatform platform;
}
