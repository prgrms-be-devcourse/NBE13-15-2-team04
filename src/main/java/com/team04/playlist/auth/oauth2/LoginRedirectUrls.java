package com.team04.playlist.auth.oauth2;

import com.team04.playlist.global.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 소셜 로그인이 끝난 뒤 브라우저를 돌려보낼 프론트 주소를 만든다.
 * 주소는 설정값(playlist.frontend.url)으로만 정하고, 요청 파라미터로 받지 않는다 (오픈 리다이렉트 방지).
 */
@Component
public class LoginRedirectUrls {

    static final String SUCCESS_PATH = "/login/success";
    static final String FAILURE_PATH = "/login/fail";

    private final String frontendUrl;

    public LoginRedirectUrls(@Value("${playlist.frontend.url}") String frontendUrl) {
        // 끝의 '/'를 지워 경로를 붙일 때 '//'가 생기지 않게 한다. 빈 값이면 같은 출처의 상대 경로가 된다.
        this.frontendUrl = frontendUrl.endsWith("/")
                ? frontendUrl.substring(0, frontendUrl.length() - 1)
                : frontendUrl;
    }

    // 로그인 성공: 프론트는 이 페이지에서 POST /api/v1/auth/reissue 로 액세스 토큰을 받는다.
    public String success() {
        return frontendUrl + SUCCESS_PATH;
    }

    // 로그인 실패: 내부 메시지 대신 에러 코드만 쿼리로 넘긴다.
    public String failure(ErrorCode errorCode) {
        return UriComponentsBuilder.fromUriString(frontendUrl + FAILURE_PATH)
                .queryParam("code", errorCode.name())
                .build()
                .toUriString();
    }
}
