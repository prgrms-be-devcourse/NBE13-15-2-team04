package com.team04.playlist.user.controller;

import com.team04.playlist.global.response.PageResponse;
import com.team04.playlist.playlist.dto.PlaylistSummaryResponse;
import com.team04.playlist.user.dto.UserNicknameUpdateRequest;
import com.team04.playlist.user.dto.UserResponse;
import com.team04.playlist.user.service.MyPlaylistService;
import com.team04.playlist.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "사용자")
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;
    private final MyPlaylistService myPlaylistService;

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

    @Operation(summary = "내가 만든 플레이리스트", description = "비공개를 포함하고 삭제된 것은 제외합니다. 만든 순서(id 오름차순)로 정렬합니다.")
    @GetMapping("/me/playlists")
    @ResponseStatus(HttpStatus.OK)
    public PageResponse<PlaylistSummaryResponse> getMyPlaylists(
            @AuthenticationPrincipal String userId,
            @Parameter(description = "페이지 번호 (0부터)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기 (최대 50)", example = "20") @RequestParam(defaultValue = "20") int size) {
        return myPlaylistService.getMyPlaylists(toUserId(userId), page, size);
    }

    @Operation(summary = "내가 참여 중인 플레이리스트", description = "편집자로 초대받은 플레이리스트입니다. 비공개를 포함하고 삭제된 것은 제외합니다.")
    @GetMapping("/me/collaborations")
    @ResponseStatus(HttpStatus.OK)
    public PageResponse<PlaylistSummaryResponse> getMyCollaborations(
            @AuthenticationPrincipal String userId,
            @Parameter(description = "페이지 번호 (0부터)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기 (최대 50)", example = "20") @RequestParam(defaultValue = "20") int size) {
        return myPlaylistService.getMyCollaborations(toUserId(userId), page, size);
    }

    // JWT 필터가 넣어 둔 사용자 id(문자열)를 Long으로 바꾼다. (/users/me 는 로그인 필수라 항상 존재)
    private static Long toUserId(String userId) {
        return Long.valueOf(userId);
    }
}
