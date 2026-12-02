package com.team04.playlist.auth.oauth2;

import com.team04.playlist.global.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 카카오 로그인 실패(사용자 동의 거부, state 불일치, 토큰 교환 실패 등) 시 브라우저를 프론트 실패 페이지로 돌려보낸다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KakaoOAuthFailureHandler implements AuthenticationFailureHandler {

    private final LoginRedirectUrls loginRedirectUrls;

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException {
        // 실패 원인은 응답에 노출하지 않고 로그로만 남긴다.
        log.warn("OAuth2 login failed: {}", exception.getMessage());

        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }

        response.sendRedirect(loginRedirectUrls.failure(ErrorCode.OAUTH_LOGIN_FAILED));
    }
}
