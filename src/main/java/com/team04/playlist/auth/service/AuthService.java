package com.team04.playlist.auth.service;

import com.team04.playlist.auth.dto.LoginTokens;
import com.team04.playlist.auth.repository.RefreshTokenRepository;
import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.global.security.JwtProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 토큰 발급·재발급·폐기를 담당한다.
 * 리프레시 토큰은 사용자당 하나만 Redis에 저장하고, 재발급할 때마다 새 토큰으로 교체한다. (Refresh Token Rotation)
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final JwtProvider jwtProvider;
    private final RefreshTokenRepository refreshTokenRepository;

    // 액세스·리프레시 토큰을 새로 발급하고, 리프레시 토큰은 저장해 이전 토큰을 무효로 만든다.
    public LoginTokens issueTokens(Long userId) {
        String subject = String.valueOf(userId);
        String accessToken = jwtProvider.createAccess(subject);
        String refreshToken = jwtProvider.createRefresh(subject);
        refreshTokenRepository.save(userId, refreshToken);
        return new LoginTokens(accessToken, refreshToken);
    }

    // 리프레시 토큰이 유효하고 저장된 값과 같을 때만 새 토큰을 발급한다.
    // 서명·만료가 정상이어도 저장된 값과 다르면(이미 교체됐거나 로그아웃·다른 기기 로그인) 거부한다.
    public LoginTokens reissue(String refreshToken) {
        Long userId = userIdOf(refreshToken);
        String saved = refreshTokenRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));
        if (!saved.equals(refreshToken)) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        return issueTokens(userId);
    }

    // 저장된 값과 같은 리프레시 토큰일 때만 삭제한다.
    // 쿠키가 없거나 만료·위조됐거나 이미 교체된 토큰이면 아무것도 하지 않는다. (로그아웃은 항상 성공)
    // 교체된 예전 토큰으로 현재 세션(다른 기기 로그인 등)을 끊을 수 없도록 저장값과 비교한다.
    public void logout(String refreshToken) {
        Long userId;
        try {
            userId = userIdOf(refreshToken);
        } catch (BusinessException ex) {
            return;
        }
        refreshTokenRepository.findByUserId(userId)
                .filter(refreshToken::equals)
                .ifPresent(saved -> refreshTokenRepository.deleteByUserId(userId));
    }

    // 리프레시 토큰 관련 실패는 원인(만료·위조·형식)과 관계없이 INVALID_REFRESH_TOKEN 하나로 처리한다.
    // 재발급에서는 클라이언트가 이 코드를 받으면 다시 로그인하면 된다.
    private Long userIdOf(String refreshToken) {
        try {
            return Long.valueOf(jwtProvider.parseRefresh(refreshToken).getSubject());
        } catch (BusinessException | NumberFormatException ex) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
    }
}
