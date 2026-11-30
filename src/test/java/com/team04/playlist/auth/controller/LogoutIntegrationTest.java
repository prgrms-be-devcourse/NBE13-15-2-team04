package com.team04.playlist.auth.controller;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team04.playlist.auth.cookie.CookieAuthWriter;
import com.team04.playlist.auth.repository.RefreshTokenRepository;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.global.security.JwtProvider;
import jakarta.servlet.http.Cookie;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * POST /api/v1/auth/logout 을 보안 필터·Origin 검사까지 포함해 검증한다.
 * Redis 서버 없이 실행되도록 리프레시 토큰 저장소는 mock으로 바꾼다.
 * 프론트(다른 출처)에서 보내는 요청을 재현하기 위해 CORS·쿠키 허용 출처를 테스트용 프론트 주소로 맞춘다.
 */
@SpringBootTest(properties = {
        "playlist.cors.origin=" + LogoutIntegrationTest.FRONT_ORIGIN,
        "playlist.cookie.allowed-origins=" + LogoutIntegrationTest.FRONT_ORIGIN
})
@AutoConfigureMockMvc
class LogoutIntegrationTest {

    static final String FRONT_ORIGIN = "http://localhost:5173";
    private static final String URI = "/api/v1/auth/logout";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private RefreshTokenRepository refreshTokenRepository;

    @Test
    @DisplayName("유효한 리프레시 쿠키면 저장된 토큰을 삭제하고 204와 함께 쿠키를 지운다")
    void success() throws Exception {
        String refreshToken = jwtProvider.createRefresh("7");
        given(refreshTokenRepository.findByUserId(7L)).willReturn(Optional.of(refreshToken));

        expectCookieCleared(mockMvc.perform(logout().cookie(refreshCookie(refreshToken))));

        verify(refreshTokenRepository).deleteByUserId(7L);
    }

    @Test
    @DisplayName("리프레시 쿠키가 없어도 204와 함께 쿠키를 지운다")
    void noCookie() throws Exception {
        expectCookieCleared(mockMvc.perform(logout()));

        verify(refreshTokenRepository, never()).deleteByUserId(any());
    }

    @Test
    @DisplayName("이미 교체된 예전 토큰이면 저장된 토큰은 지우지 않고 204와 함께 쿠키만 지운다")
    void notMatched() throws Exception {
        given(refreshTokenRepository.findByUserId(7L)).willReturn(Optional.of(jwtProvider.createRefresh("7")));

        expectCookieCleared(mockMvc.perform(logout().cookie(refreshCookie(jwtProvider.createRefresh("7")))));

        verify(refreshTokenRepository, never()).deleteByUserId(any());
    }

    @Test
    @DisplayName("Origin 헤더가 없으면 403 INVALID_ORIGIN이고 저장된 토큰을 지우지 않는다")
    void noOrigin() throws Exception {
        ErrorCode errorCode = ErrorCode.INVALID_ORIGIN;

        mockMvc.perform(post(URI).cookie(refreshCookie(jwtProvider.createRefresh("7"))))
                .andExpect(status().is(errorCode.getStatus().value()))
                .andExpect(jsonPath("$.code").value(errorCode.name()));

        verify(refreshTokenRepository, never()).deleteByUserId(any());
    }

    private static MockHttpServletRequestBuilder logout() {
        return post(URI).header(HttpHeaders.ORIGIN, FRONT_ORIGIN);
    }

    private static Cookie refreshCookie(String token) {
        return new Cookie(CookieAuthWriter.REFRESH_COOKIE, token);
    }

    // 발급할 때와 같은 이름·Path로 Max-Age=0 쿠키를 내려야 브라우저가 지운다.
    private static void expectCookieCleared(ResultActions result) throws Exception {
        result.andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                        containsString(CookieAuthWriter.REFRESH_COOKIE + "="),
                        containsString("Max-Age=0"),
                        containsString("Path=/api/v1/auth"),
                        containsString("HttpOnly"))));
    }
}
