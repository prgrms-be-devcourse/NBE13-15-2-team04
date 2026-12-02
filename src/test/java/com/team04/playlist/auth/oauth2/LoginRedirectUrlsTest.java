package com.team04.playlist.auth.oauth2;

import static org.assertj.core.api.Assertions.assertThat;

import com.team04.playlist.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoginRedirectUrlsTest {

    @Test
    @DisplayName("설정한 프론트 주소 뒤에 성공·실패 경로를 붙이고, 실패에는 에러 코드를 쿼리로 넣는다")
    void frontendUrl() {
        LoginRedirectUrls urls = new LoginRedirectUrls("http://localhost:5173");

        assertThat(urls.success()).isEqualTo("http://localhost:5173/login/success");
        assertThat(urls.failure(ErrorCode.OAUTH_LOGIN_FAILED))
                .isEqualTo("http://localhost:5173/login/fail?code=OAUTH_LOGIN_FAILED");
    }

    @Test
    @DisplayName("프론트 주소 끝에 '/'가 있어도 경로가 '//'로 겹치지 않는다")
    void trailingSlash() {
        LoginRedirectUrls urls = new LoginRedirectUrls("http://localhost:5173/");

        assertThat(urls.success()).isEqualTo("http://localhost:5173/login/success");
    }

    @Test
    @DisplayName("프론트 주소가 빈 값이면 같은 출처의 상대 경로로 보낸다 (스프링이 프론트를 함께 서빙하는 배포)")
    void sameOrigin() {
        LoginRedirectUrls urls = new LoginRedirectUrls("");

        assertThat(urls.success()).isEqualTo("/login/success");
        assertThat(urls.failure(ErrorCode.INTERNAL_SERVER_ERROR)).isEqualTo("/login/fail?code=INTERNAL_SERVER_ERROR");
    }
}
