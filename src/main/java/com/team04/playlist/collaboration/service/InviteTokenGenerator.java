package com.team04.playlist.collaboration.service;

import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.stereotype.Component;

// 초대 링크 토큰 생성
@Component
public class InviteTokenGenerator {

    private static final int TOKEN_BYTES = 32;

    private final SecureRandom secureRandom = new SecureRandom();

    // 32바이트 난수 -> URL에 그대로 쓸 수 있는 Base64 문자열
    public String generate() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}