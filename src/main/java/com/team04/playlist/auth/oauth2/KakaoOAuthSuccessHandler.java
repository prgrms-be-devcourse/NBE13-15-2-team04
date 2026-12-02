package com.team04.playlist.auth.oauth2;


import com.team04.playlist.auth.cookie.CookieAuthWriter;
import com.team04.playlist.auth.dto.LoginTokens;
import com.team04.playlist.auth.service.OAuthLoginService;
import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.user.entity.Provider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Map;

/**
 * 카카오 로그인 성공 후 회원 조회·가입과 토큰 발급을 처리하고, 브라우저를 프론트로 돌려보낸다.
 * 리프레시 토큰만 httpOnly 쿠키로 내려주고, 액세스 토큰은 응답에 담지 않는다.
 * 프론트는 성공 페이지에서 POST /api/v1/auth/reissue 를 호출해 액세스 토큰을 받는다 (URL에 토큰을 노출하지 않기 위해).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KakaoOAuthSuccessHandler implements AuthenticationSuccessHandler {

    private final OAuthLoginService oAuthLoginService;
    private final CookieAuthWriter cookieAuthWriter;
    private final LoginRedirectUrls loginRedirectUrls;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException {
        // OAuth2 로그인 과정에서 state 저장용으로 만든 임시 세션은 더 이상 필요 없다.
        invalidateSession(request);

        OAuth2AuthenticationToken oauth = (OAuth2AuthenticationToken) authentication;
        String kakaoId = oauth.getName();
        if (kakaoId == null || kakaoId.isBlank()) {
            response.sendRedirect(loginRedirectUrls.failure(ErrorCode.OAUTH_LOGIN_FAILED));
            return;
        }

        LoginTokens tokens;
        try {
            tokens = this.oAuthLoginService.login(Provider.KAKAO, kakaoId, nickname(oauth));
        } catch (BusinessException ex) {
            log.warn("OAuth2 login processing failed: {}", ex.getErrorCode());
            response.sendRedirect(loginRedirectUrls.failure(ex.getErrorCode()));
            return;
        } catch (RuntimeException ex) {
            log.error("OAuth2 login processing failed", ex);
            response.sendRedirect(loginRedirectUrls.failure(ErrorCode.INTERNAL_SERVER_ERROR));
            return;
        }

        // 토큰 쿠키가 담긴 응답은 캐시되지 않도록 한다.
        response.setHeader("Cache-Control", "no-store");
        // 쿠키 헤더는 리다이렉트(응답 커밋) 전에 추가해야 응답에 포함된다.
        this.cookieAuthWriter.writeRefresh(response, tokens.refreshToken());
        response.sendRedirect(loginRedirectUrls.success());
    }

    private static void invalidateSession(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    // 카카오 사용자 정보(kakao_account.profile.nickname)에서 닉네임을 읽는다.
    // 없거나 비어 있으면 null을 반환하고, 기본 닉네임은 UserService가 정한다.
    private static String nickname(OAuth2AuthenticationToken oauth) {
        if (!(oauth.getPrincipal().getAttributes().get("kakao_account") instanceof Map<?, ?> account)) {
            return null;
        }
        if (!(account.get("profile") instanceof Map<?, ?> profile)) {
            return null;
        }
        Object name = profile.get("nickname");
        return (name == null || name.toString().isBlank()) ? null : name.toString();
    }
}
