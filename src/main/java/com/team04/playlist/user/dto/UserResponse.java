package com.team04.playlist.user.dto;

import com.team04.playlist.user.entity.Provider;
import com.team04.playlist.user.entity.User;
import java.time.LocalDateTime;

// 내 정보 조회·닉네임 수정 응답
public record UserResponse(
        Long userId,
        String nickname,
        Provider provider,
        LocalDateTime createdAt
) {
    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getNickname(), user.getProvider(), user.getCreatedAt());
    }
}
