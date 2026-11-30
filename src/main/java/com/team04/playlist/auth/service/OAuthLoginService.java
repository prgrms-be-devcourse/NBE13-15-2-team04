package com.team04.playlist.auth.service;

import com.team04.playlist.auth.dto.LoginTokens;
import com.team04.playlist.auth.repository.RefreshTokenRepository;
import com.team04.playlist.global.security.JwtProvider;
import com.team04.playlist.library.service.LibraryService;
import com.team04.playlist.user.UserService;
import com.team04.playlist.user.entity.Provider;
import com.team04.playlist.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 소셜 로그인 흐름을 조립하는 상위 서비스.
 * 여러 도메인(user, library)을 엮는 규칙은 여기서만 다루고,
 * UserService·LibraryService는 서로를 참조하지 않도록 한다. (의존 방향: auth → user, library)
 */
@Service
@RequiredArgsConstructor
public class OAuthLoginService {

    private final UserService userService;
    private final JwtProvider jwtProvider;
    private final RefreshTokenRepository refreshTokenRepository;
    private final LibraryService libraryService;

    // 가입된 사용자면 로그인, 처음이면 가입(+ 기본 보관함 생성)한 뒤 토큰을 발급한다.
    // 회원과 기본 보관함 저장은 한 트랜잭션으로 묶어 함께 저장되거나 함께 롤백된다.
    @Transactional
    public LoginTokens login(Provider provider, String providerId, String nickname) {
        User user = userService.findByProvider(provider, providerId)
                .orElseGet(() -> register(provider, providerId, nickname));

        return issueTokens(user.getId());
    }

    private User register(Provider provider, String providerId, String nickname) {
        User user = userService.register(provider, providerId, nickname);
        // TODO: 보관함(LibraryService) 머지 후 기본 보관함 생성
         libraryService.createDefaultLibrary(user.getId());
        return user;
    }

    // 리프레시 토큰은 Redis에 저장해 재발급·로그아웃 때 저장된 값과 비교한다.
    // 사용자당 하나만 저장하므로 다시 로그인하면 이전 리프레시 토큰은 무효가 된다.
    private LoginTokens issueTokens(Long userId) {
        String subject = String.valueOf(userId);
        String accessToken = jwtProvider.createAccess(subject);
        String refreshToken = jwtProvider.createRefresh(subject);
        refreshTokenRepository.save(userId, refreshToken);
        return new LoginTokens(accessToken, refreshToken);
    }
}
