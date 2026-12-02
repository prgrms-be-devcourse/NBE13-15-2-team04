package com.team04.playlist.user.dto;

import com.team04.playlist.user.entity.User;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 닉네임 수정 요청. 앞뒤 공백은 서비스에서 제거한 뒤 길이를 다시 확인한다.
public record UserNicknameUpdateRequest(
        @NotBlank(message = "닉네임을 입력해 주세요.")
        @Size(min = User.NICKNAME_MIN_LENGTH, max = User.NICKNAME_MAX_LENGTH, message = "닉네임은 2~20자여야 합니다.")
        String nickname
) {
}
