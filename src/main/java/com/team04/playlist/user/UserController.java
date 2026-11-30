package com.team04.playlist.user;

import com.team04.playlist.user.dto.UserNicknameUpdateRequest;
import com.team04.playlist.user.dto.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "사용자")
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @Operation(summary = "내 정보 조회")
    @GetMapping("/me")
    @ResponseStatus(HttpStatus.OK)
    public UserResponse getMe(@AuthenticationPrincipal String userId) {
        return userService.getMe(toUserId(userId));
    }

    @Operation(summary = "닉네임 수정", description = "닉네임은 앞뒤 공백을 제외하고 2~20자이며, 다른 사용자와 겹칠 수 없습니다.")
    @PatchMapping("/me")
    @ResponseStatus(HttpStatus.OK)
    public UserResponse updateNickname(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody UserNicknameUpdateRequest request) {
        return userService.updateNickname(toUserId(userId), request.nickname());
    }

    // JWT 필터가 넣어 둔 사용자 id(문자열)를 Long으로 바꾼다. (/users/me 는 로그인 필수라 항상 존재)
    private static Long toUserId(String userId) {
        return Long.valueOf(userId);
    }
}
