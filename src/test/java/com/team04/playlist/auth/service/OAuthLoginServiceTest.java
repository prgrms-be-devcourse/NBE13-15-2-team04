package com.team04.playlist.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.team04.playlist.auth.dto.LoginTokens;
import com.team04.playlist.auth.repository.RefreshTokenRepository;
import com.team04.playlist.global.security.JwtProvider;
import com.team04.playlist.library.service.LibraryService;
import com.team04.playlist.user.service.UserService;
import com.team04.playlist.user.entity.Provider;
import com.team04.playlist.user.entity.User;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class OAuthLoginServiceTest {

    private static final String KAKAO_ID = "12345";
    private static final String SECRET = "test-only-jwt-secret-key-for-unit-and-integration-tests";

    private final UserService userService = mock(UserService.class);
    private final RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
    private final LibraryService libraryService = mock(LibraryService.class);
    private final JwtProvider jwtProvider = new JwtProvider(SECRET, 1800, 1209600);
    private final OAuthLoginService oAuthLoginService =
            new OAuthLoginService(userService, new AuthService(jwtProvider, refreshTokenRepository), libraryService);

    @Test
    @DisplayName("이미 가입한 사용자면 새로 가입시키지 않고(기본 보관함도 만들지 않고) 그 회원 id로 토큰을 발급한다")
    void existingUser() {
        given(userService.findByProvider(Provider.KAKAO, KAKAO_ID)).willReturn(Optional.of(userWithId(7L)));

        LoginTokens tokens = oAuthLoginService.login(Provider.KAKAO, KAKAO_ID, "홍길동");

        verify(userService, never()).register(any(), any(), any());
        verify(libraryService, never()).createDefaultLibrary(any());
        assertThat(jwtProvider.parseAccess(tokens.accessToken()).getSubject()).isEqualTo("7");
        assertThat(jwtProvider.parseRefresh(tokens.refreshToken()).getSubject()).isEqualTo("7");
    }

    @Test
    @DisplayName("처음 로그인하면 가입시키고 기본 보관함을 만든 뒤 새 회원 id로 토큰을 발급한다")
    void newUser() {
        given(userService.findByProvider(Provider.KAKAO, KAKAO_ID)).willReturn(Optional.empty());
        given(userService.register(Provider.KAKAO, KAKAO_ID, "홍길동")).willReturn(userWithId(8L));

        LoginTokens tokens = oAuthLoginService.login(Provider.KAKAO, KAKAO_ID, "홍길동");

        verify(userService).register(Provider.KAKAO, KAKAO_ID, "홍길동");
        verify(libraryService).createDefaultLibrary(8L);
        assertThat(jwtProvider.parseAccess(tokens.accessToken()).getSubject()).isEqualTo("8");
    }

    @Test
    @DisplayName("발급한 리프레시 토큰을 회원 id로 저장한다")
    void savesRefreshToken() {
        given(userService.findByProvider(Provider.KAKAO, KAKAO_ID)).willReturn(Optional.of(userWithId(7L)));

        LoginTokens tokens = oAuthLoginService.login(Provider.KAKAO, KAKAO_ID, "홍길동");

        verify(refreshTokenRepository).save(7L, tokens.refreshToken());
    }

    @Test
    @DisplayName("리프레시 토큰 저장에 실패하면 예외를 그대로 던져 로그인이 실패한다 (트랜잭션 롤백)")
    void saveFails() {
        given(userService.findByProvider(Provider.KAKAO, KAKAO_ID)).willReturn(Optional.of(userWithId(7L)));
        willThrow(new IllegalStateException("redis down")).given(refreshTokenRepository).save(any(), any());

        assertThatThrownBy(() -> oAuthLoginService.login(Provider.KAKAO, KAKAO_ID, "홍길동"))
                .isInstanceOf(IllegalStateException.class);
    }

    private static User userWithId(Long id) {
        User user = User.builder()
                .provider(Provider.KAKAO)
                .providerId(KAKAO_ID)
                .nickname("홍길동")
                .build();
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
