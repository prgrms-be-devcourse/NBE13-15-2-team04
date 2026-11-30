package com.team04.playlist.auth.dto;

// 로그인 성공 시 발급된 토큰 묶음 (서버 내부 전달용)
// 응답으로 내보낼 때는 accessToken은 TokenResponse 바디로, refreshToken은 쿠키로 나눠서 내려준다.
public record LoginTokens(
        String accessToken,
        String refreshToken
) {
}
