package com.team04.playlist.auth.oauth2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.team04.playlist.auth.cookie.CookieAuthWriter;
import com.team04.playlist.auth.dto.LoginTokens;
import com.team04.playlist.auth.service.OAuthLoginService;
import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.global.security.JwtProvider;
import com.team04.playlist.user.entity.Provider;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;

class KakaoOAuthSuccessHandlerTest {

    private static final String KAKAO_ID = "12345";
    private static final String SECRET = "test-only-jwt-secret-key-for-unit-and-integration-tests";
    private static final String FRONT = "http://localhost:5173";

    private final OAuthLoginService oAuthLoginService = mock(OAuthLoginService.class);
    private final JwtProvider jwtProvider = new JwtProvider(SECRET, 1800, 604800);
    private final KakaoOAuthSuccessHandler handler =
            new KakaoOAuthSuccessHandler(oAuthLoginService, new CookieAuthWriter(false, 604800), new LoginRedirectUrls(FRONT));

    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    @DisplayName("로그인에 성공하면 refresh 토큰을 httpOnly 쿠키로 내려주고 프론트 성공 페이지로 리다이렉트하며 임시 세션을 정리한다")
    void success() throws Exception {
        given(oAuthLoginService.login(Provider.KAKAO, KAKAO_ID, "홍길동")).willReturn(tokensFor(7L));
        MockHttpSession session = (MockHttpSession) request.getSession(true);

        handler.onAuthenticationSuccess(request, response, kakaoAuthentication("홍길동"));

        assertThat(response.getStatus()).isEqualTo(302);
        assertThat(response.getRedirectedUrl()).isEqualTo(FRONT + "/login/success");
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(session.isInvalid()).isTrue();
        // 액세스 토큰은 URL·바디로 내보내지 않는다. 프론트가 reissue 로 받는다.
        assertThat(response.getRedirectedUrl()).doesNotContain("token");
        assertThat(response.getContentAsString()).isEmpty();

        Cookie refresh = response.getCookie("refreshToken");
        assertThat(refresh).isNotNull();
        assertThat(refresh.isHttpOnly()).isTrue();
        assertThat(refresh.getPath()).isEqualTo("/api/v1/auth");
        assertThat(refresh.getMaxAge()).isEqualTo(604800);
        assertThat(jwtProvider.parseRefresh(refresh.getValue()).getSubject()).isEqualTo("7");
    }

    @Test
    @DisplayName("카카오 닉네임이 없으면 null을 넘겨 기본 닉네임은 UserService가 정한다")
    void noNickname() throws Exception {
        given(oAuthLoginService.login(any(), any(), isNull())).willReturn(tokensFor(7L));

        handler.onAuthenticationSuccess(request, response, kakaoAuthentication(null));

        assertThat(response.getRedirectedUrl()).isEqualTo(FRONT + "/login/success");
    }

    @Test
    @DisplayName("로그인 처리 중 BusinessException이 나면 해당 에러 코드와 함께 프론트 실패 페이지로 리다이렉트한다")
    void businessException() throws Exception {
        given(oAuthLoginService.login(any(), any(), any()))
                .willThrow(new BusinessException(ErrorCode.DUPLICATE_NICKNAME));

        handler.onAuthenticationSuccess(request, response, kakaoAuthentication("홍길동"));

        assertFailureRedirect(ErrorCode.DUPLICATE_NICKNAME);
    }

    @Test
    @DisplayName("예상하지 못한 예외는 내부 메시지를 숨기고 INTERNAL_SERVER_ERROR 코드로 실패 페이지에 리다이렉트한다")
    void unexpectedException() throws Exception {
        given(oAuthLoginService.login(any(), any(), any()))
                .willThrow(new IllegalStateException("db connection lost"));

        handler.onAuthenticationSuccess(request, response, kakaoAuthentication("홍길동"));

        assertFailureRedirect(ErrorCode.INTERNAL_SERVER_ERROR);
        assertThat(response.getRedirectedUrl()).doesNotContain("db");
    }

    // 실패하면 토큰 쿠키 없이 에러 코드만 쿼리로 담아 프론트 실패 페이지로 보낸다.
    private void assertFailureRedirect(ErrorCode errorCode) {
        assertThat(response.getStatus()).isEqualTo(302);
        assertThat(response.getRedirectedUrl()).isEqualTo(FRONT + "/login/fail?code=" + errorCode.name());
        assertThat(response.getCookie("refreshToken")).isNull();
    }

    private static OAuth2AuthenticationToken kakaoAuthentication(String nickname) {
        Map<String, Object> profile = nickname == null ? Map.of() : Map.of("nickname", nickname);
        Map<String, Object> attributes = Map.of(
                "id", Long.parseLong(KAKAO_ID),
                "kakao_account", Map.of("profile", profile));
        DefaultOAuth2User oauth2User = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")), attributes, "id");
        return new OAuth2AuthenticationToken(oauth2User, oauth2User.getAuthorities(), "kakao");
    }

    private LoginTokens tokensFor(Long userId) {
        String subject = String.valueOf(userId);
        return new LoginTokens(jwtProvider.createAccess(subject), jwtProvider.createRefresh(subject));
    }
}
