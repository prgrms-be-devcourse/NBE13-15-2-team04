package com.team04.playlist.auth.controller;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * POST /api/v1/auth/reissue 를 보안 필터·Origin 검사·예외 처리까지 포함해 검증한다.
 * Redis 서버 없이 실행, 리프레시 토큰 저장소는 mock으로 바꾼다.
 * 프론트(다른 출처)에서 보내는 요청을 재현하기 위해 CORS·쿠키 허용 출처를 테스트용 프론트 주소로 맞춘다.
 */
@SpringBootTest(properties = {
        "playlist.cors.origin=" + ReissueIntegrationTest.FRONT_ORIGIN,
        "playlist.cookie.allowed-origins=" + ReissueIntegrationTest.FRONT_ORIGIN
})
@AutoConfigureMockMvc
class ReissueIntegrationTest {

    private static final String URI = "/api/v1/auth/reissue";
    static final String FRONT_ORIGIN = "http://localhost:5173";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Value("${playlist.jwt.secret}")
    private String jwtSecret;

    @MockitoBean
    private RefreshTokenRepository refreshTokenRepository;

    @Test
    @DisplayName("유효한 리프레시 쿠키면 200과 새 액세스 토큰을 바디로, 새 리프레시 토큰을 쿠키로 내려준다")
    void success() throws Exception {
        String refreshToken = jwtProvider.createRefresh("7");
        given(refreshTokenRepository.findByUserId(7L)).willReturn(Optional.of(refreshToken));

        mockMvc.perform(reissue().cookie(refreshCookie(refreshToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                        containsString(CookieAuthWriter.REFRESH_COOKIE + "="),
                        containsString("HttpOnly"),
                        containsString("Path=/api/v1/auth"))));

        verify(refreshTokenRepository).save(eq(7L), any());
    }

    @Test
    @DisplayName("만료된 액세스 토큰을 Authorization 헤더에 같이 보내도 재발급된다")
    void withExpiredAccessToken() throws Exception {
        String refreshToken = jwtProvider.createRefresh("7");
        given(refreshTokenRepository.findByUserId(7L)).willReturn(Optional.of(refreshToken));
        String expiredAccess = new JwtProvider(jwtSecret, -10, -10).createAccess("7");

        mockMvc.perform(reissue()
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredAccess)
                        .cookie(refreshCookie(refreshToken)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("리프레시 쿠키가 없으면 401 INVALID_REFRESH_TOKEN")
    void noCookie() throws Exception {
        expectError(mockMvc.perform(reissue()), ErrorCode.INVALID_REFRESH_TOKEN);
    }

    @Test
    @DisplayName("저장된 값과 다른 리프레시 토큰이면 401 INVALID_REFRESH_TOKEN")
    void notMatched() throws Exception {
        given(refreshTokenRepository.findByUserId(7L)).willReturn(Optional.of(jwtProvider.createRefresh("7")));

        expectError(
                mockMvc.perform(reissue().cookie(refreshCookie(jwtProvider.createRefresh("7")))),
                ErrorCode.INVALID_REFRESH_TOKEN);
        verify(refreshTokenRepository, never()).save(any(), any());
    }

    @Test
    @DisplayName("Origin 헤더가 없으면 토큰을 확인하지 않고 403 INVALID_ORIGIN")
    void noOrigin() throws Exception {
        expectError(
                mockMvc.perform(post(URI).cookie(refreshCookie(jwtProvider.createRefresh("7")))),
                ErrorCode.INVALID_ORIGIN);
        verify(refreshTokenRepository, never()).findByUserId(any());
    }

    private static MockHttpServletRequestBuilder reissue() {
        return post(URI).header(HttpHeaders.ORIGIN, FRONT_ORIGIN);
    }

    private static Cookie refreshCookie(String token) {
        return new Cookie(CookieAuthWriter.REFRESH_COOKIE, token);
    }

    private static void expectError(ResultActions result, ErrorCode errorCode) throws Exception {
        result.andExpect(status().is(errorCode.getStatus().value()))
                .andExpect(jsonPath("$.code").value(errorCode.name()))
                .andExpect(jsonPath("$.message").value(errorCode.getMessage()));
    }
}
