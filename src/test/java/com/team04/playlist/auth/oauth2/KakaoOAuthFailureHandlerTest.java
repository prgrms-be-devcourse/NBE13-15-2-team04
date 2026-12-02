package com.team04.playlist.auth.oauth2;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;

class KakaoOAuthFailureHandlerTest {

    private static final String FRONT = "http://localhost:5173";

    private final KakaoOAuthFailureHandler handler = new KakaoOAuthFailureHandler(new LoginRedirectUrls(FRONT));

    @Test
    @DisplayName("소셜 로그인에 실패하면 OAUTH_LOGIN_FAILED 코드로 프론트 실패 페이지에 리다이렉트하고 실패 원인은 노출하지 않는다")
    void failure() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockHttpSession session = (MockHttpSession) request.getSession(true);
        var exception = new OAuth2AuthenticationException(
                new OAuth2Error("invalid_token_response"), "secret internal detail");

        handler.onAuthenticationFailure(request, response, exception);

        assertThat(response.getStatus()).isEqualTo(302);
        assertThat(response.getRedirectedUrl()).isEqualTo(FRONT + "/login/fail?code=OAUTH_LOGIN_FAILED");
        assertThat(session.isInvalid()).isTrue();
        assertThat(response.getRedirectedUrl()).doesNotContain("secret");
        assertThat(response.getContentAsString()).isEmpty();
    }
}
