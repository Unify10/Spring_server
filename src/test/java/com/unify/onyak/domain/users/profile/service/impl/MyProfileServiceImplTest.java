package com.unify.onyak.domain.users.profile.service.impl;

import com.unify.onyak.domain.users.auth.entity.Gender;
import com.unify.onyak.domain.users.auth.entity.Role;
import com.unify.onyak.domain.users.auth.entity.User;
import com.unify.onyak.domain.users.auth.repository.UserRepository;
import com.unify.onyak.domain.users.profile.dto.response.MyProfileResponse;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MyProfileServiceImplTest {

    @Test
    void 저장된_신장과_체중을_함께_돌려준다() {
        User user = mock(User.class);
        when(user.getId()).thenReturn(3L);
        when(user.getEmailVerified()).thenReturn(true);
        when(user.getBirthDate()).thenReturn(LocalDate.of(2000, 1, 1));
        when(user.getWeight()).thenReturn(60.5f);
        when(user.getHeight()).thenReturn(162.3f);
        when(user.getGender()).thenReturn(Gender.F);

        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findById(3L)).thenReturn(Optional.of(user));

        MyProfileResponse response = new MyProfileServiceImpl(userRepository).getMyProfile(3L, Role.GUARDIAN);

        assertThat(response.weight()).isEqualTo(60.5f);
        assertThat(response.height()).isEqualTo(162.3f);
    }

    @Test
    void 신장을_아직_입력하지_않았으면_응답에서_빠진다() {
        User user = mock(User.class);
        when(user.getId()).thenReturn(3L);
        when(user.getEmailVerified()).thenReturn(false);
        when(user.getHeight()).thenReturn(null); // mock 은 Float 기본값으로 0.0 을 주므로 명시

        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findById(3L)).thenReturn(Optional.of(user));

        MyProfileResponse response = new MyProfileServiceImpl(userRepository).getMyProfile(3L, Role.GUARDIAN);

        // @JsonInclude(NON_NULL) 이라 null 이면 JSON 에 height 키가 없다 (weight 와 같은 규칙)
        assertThat(response.height()).isNull();
    }
}
