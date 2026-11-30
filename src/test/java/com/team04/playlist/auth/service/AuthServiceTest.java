package com.team04.playlist.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.team04.playlist.auth.dto.LoginTokens;
import com.team04.playlist.auth.repository.RefreshTokenRepository;
import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.global.security.JwtProvider;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class AuthServiceTest {

    private static final String SECRET = "test-only-jwt-secret-key-for-unit-and-integration-tests";

    private final RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
    private final JwtProvider jwtProvider = new JwtProvider(SECRET, 1800, 1209600);
    private final AuthService authService = new AuthService(jwtProvider, refreshTokenRepository);

    @Test
    @DisplayName("토큰을 발급하면 회원 id를 subject로 담고, 리프레시 토큰을 저장한다")
    void issueTokens() {
        LoginTokens tokens = authService.issueTokens(7L);

        assertThat(jwtProvider.parseAccess(tokens.accessToken()).getSubject()).isEqualTo("7");
        assertThat(jwtProvider.parseRefresh(tokens.refreshToken()).getSubject()).isEqualTo("7");
        verify(refreshTokenRepository).save(7L, tokens.refreshToken());
    }

    @Nested
    @DisplayName("재발급")
    class Reissue {

        @Test
        @DisplayName("저장된 값과 같은 리프레시 토큰이면 새 토큰을 발급하고 저장된 리프레시 토큰을 교체한다")
        void success() {
            String refreshToken = jwtProvider.createRefresh("7");
            given(refreshTokenRepository.findByUserId(7L)).willReturn(Optional.of(refreshToken));

            LoginTokens tokens = authService.reissue(refreshToken);

            assertThat(jwtProvider.parseAccess(tokens.accessToken()).getSubject()).isEqualTo("7");
            assertThat(tokens.refreshToken()).isNotEqualTo(refreshToken);
            verify(refreshTokenRepository).save(7L, tokens.refreshToken());
        }

        @Test
        @DisplayName("저장된 토큰이 없으면 (로그아웃·만료) INVALID_REFRESH_TOKEN")
        void notSaved() {
            String refreshToken = jwtProvider.createRefresh("7");
            given(refreshTokenRepository.findByUserId(7L)).willReturn(Optional.empty());

            expectInvalidRefresh(refreshToken);
        }

        @Test
        @DisplayName("저장된 값과 다르면 (이미 교체된 토큰·다른 기기 로그인) INVALID_REFRESH_TOKEN")
        void notMatched() {
            String oldToken = jwtProvider.createRefresh("7");
            given(refreshTokenRepository.findByUserId(7L)).willReturn(Optional.of(jwtProvider.createRefresh("7")));

            expectInvalidRefresh(oldToken);
        }

        @Test
        @DisplayName("쿠키가 없으면 INVALID_REFRESH_TOKEN")
        void missing() {
            expectInvalidRefresh(null);
        }

        @Test
        @DisplayName("만료된 리프레시 토큰이면 INVALID_REFRESH_TOKEN")
        void expired() {
            String expired = new JwtProvider(SECRET, -10, -10).createRefresh("7");

            expectInvalidRefresh(expired);
        }

        @Test
        @DisplayName("액세스 토큰을 보내면 INVALID_REFRESH_TOKEN")
        void accessToken() {
            expectInvalidRefresh(jwtProvider.createAccess("7"));
        }

        @Test
        @DisplayName("subject가 숫자가 아니면 INVALID_REFRESH_TOKEN")
        void nonNumericSubject() {
            expectInvalidRefresh(jwtProvider.createRefresh("abc"));
        }

        private void expectInvalidRefresh(String refreshToken) {
            assertThatThrownBy(() -> authService.reissue(refreshToken))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode")
                    .isEqualTo(ErrorCode.INVALID_REFRESH_TOKEN);
            verify(refreshTokenRepository, never()).save(any(), any());
        }
    }

    @Nested
    @DisplayName("로그아웃")
    class Logout {

        @Test
        @DisplayName("저장된 값과 같은 리프레시 토큰이면 저장된 토큰을 삭제한다")
        void success() {
            String refreshToken = jwtProvider.createRefresh("7");
            given(refreshTokenRepository.findByUserId(7L)).willReturn(Optional.of(refreshToken));

            authService.logout(refreshToken);

            verify(refreshTokenRepository).deleteByUserId(7L);
        }

        @Test
        @DisplayName("저장된 값과 다른 토큰(이미 교체된 토큰)이면 현재 세션을 지우지 않는다")
        void notMatched() {
            given(refreshTokenRepository.findByUserId(7L)).willReturn(Optional.of(jwtProvider.createRefresh("7")));

            authService.logout(jwtProvider.createRefresh("7"));

            verify(refreshTokenRepository, never()).deleteByUserId(any());
        }

        @Test
        @DisplayName("저장된 토큰이 없어도 예외 없이 끝난다")
        void notSaved() {
            given(refreshTokenRepository.findByUserId(7L)).willReturn(Optional.empty());

            authService.logout(jwtProvider.createRefresh("7"));

            verify(refreshTokenRepository, never()).deleteByUserId(any());
        }

        @Test
        @DisplayName("쿠키가 없거나 만료·위조된 토큰이면 저장소를 건드리지 않고 예외 없이 끝난다")
        void invalidToken() {
            authService.logout(null);
            authService.logout(new JwtProvider(SECRET, -10, -10).createRefresh("7"));
            authService.logout(new JwtProvider("another-secret-key-that-is-long-enough-for-hs256", 1800, 1209600)
                    .createRefresh("7"));
            authService.logout(jwtProvider.createAccess("7"));

            verify(refreshTokenRepository, never()).findByUserId(any());
            verify(refreshTokenRepository, never()).deleteByUserId(any());
        }
    }
}
