package com.team04.playlist.auth.controller;

import com.team04.playlist.auth.cookie.CookieAuthWriter;
import com.team04.playlist.auth.dto.LoginTokens;
import com.team04.playlist.auth.dto.TokenResponse;
import com.team04.playlist.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "인증")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final CookieAuthWriter cookieAuthWriter;

    @Operation(summary = "토큰 재발급",
            description = "refreshToken 쿠키로 액세스 토큰을 재발급합니다. 리프레시 토큰도 새로 발급해 쿠키로 교체합니다.")
    @SecurityRequirements // 로그인 없이 호출 가능 (리프레시 쿠키로 처리)
    @PostMapping("/reissue")
    @ResponseStatus(HttpStatus.OK)
    public TokenResponse reissue(
            @CookieValue(name = CookieAuthWriter.REFRESH_COOKIE, required = false) String refreshToken,
            HttpServletResponse response) {
        // 쿠키가 없으면 null로 받아 서비스에서 INVALID_REFRESH_TOKEN으로 응답한다.
        LoginTokens tokens = authService.reissue(refreshToken);

        // 토큰이 담긴 응답은 캐시되지 않도록 한다.
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        cookieAuthWriter.writeRefresh(response, tokens.refreshToken());
        return new TokenResponse(tokens.accessToken());
    }

    @Operation(summary = "로그아웃",
            description = "저장된 리프레시 토큰을 폐기하고 refreshToken 쿠키를 삭제합니다. 토큰이 없거나 유효하지 않아도 204로 응답합니다.")
    @SecurityRequirements // 로그인 없이 호출 가능 (리프레시 쿠키로 처리)
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(
            @CookieValue(name = CookieAuthWriter.REFRESH_COOKIE, required = false) String refreshToken,
            HttpServletResponse response) {
        authService.logout(refreshToken);
        // 서버에 저장된 토큰이 없더라도 브라우저의 쿠키는 항상 지운다.
        cookieAuthWriter.clearRefresh(response);
    }
}
