package com.team04.playlist.collaboration.controller;

import com.team04.playlist.collaboration.dto.InviteAcceptResponse;
import com.team04.playlist.collaboration.dto.InviteInfoResponse;
import com.team04.playlist.collaboration.dto.InviteResponse;
import com.team04.playlist.collaboration.service.PlaylistInviteService;
import com.team04.playlist.global.exception.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "협업")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class PlaylistInviteController {

    private final PlaylistInviteService inviteService;

    @Operation(
            summary = "초대 링크 생성·재발급",
            description = "Owner만 가능. 플레이리스트당 링크는 1개이고, 다시 만들면 새 토큰으로 바뀌어 이전 링크는 쓸 수 없습니다. "
                    + "링크는 만든 뒤 1일이 지나면 만료됩니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "생성(재발급) 완료",
                    content = @Content(schema = @Schema(implementation = InviteResponse.class))),
            @ApiResponse(responseCode = "401", description = "UNAUTHORIZED, TOKEN_EXPIRED, INVALID_TOKEN",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "PRIVATE_PLAYLIST, NOT_PLAYLIST_OWNER",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "PLAYLIST_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/playlists/{playlistId}/invites")
    public ResponseEntity<InviteResponse> createInvite(
            @Parameter(description = "초대할 플레이리스트 ID", example = "1") @PathVariable Long playlistId,
            @AuthenticationPrincipal String userId) {
        InviteResponse response = inviteService.createInvite(playlistId, toUserId(userId));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(
            summary = "초대 정보 조회",
            description = "로그인 필요. 수락하기 전에 어떤 플레이리스트에 초대됐는지 봅니다. "
                    + "토큰을 가진 것이 곧 초대라서 비공개 플레이리스트도 볼 수 있습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공",
                    content = @Content(schema = @Schema(implementation = InviteInfoResponse.class))),
            @ApiResponse(responseCode = "401", description = "UNAUTHORIZED, TOKEN_EXPIRED, INVALID_TOKEN",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "INVITE_NOT_FOUND (재발급 전 토큰 포함), PLAYLIST_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "410", description = "INVITE_EXPIRED",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/invites/{inviteToken}")
    public ResponseEntity<InviteInfoResponse> getInviteInfo(
            @Parameter(description = "초대 토큰 (43자)", example = "oZcPT5YV_-seMVNVFTSHTrtQwT8KOH3fNKkAQbkiTzE")
            @PathVariable String inviteToken,
            @AuthenticationPrincipal String userId) {
        InviteInfoResponse response = inviteService.getInviteInfo(inviteToken, toUserId(userId));
        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "초대 수락",
            description = "로그인 필요. 수락하면 이 플레이리스트의 Collaborator가 됩니다. "
                    + "만료 전까지 여러 명이 수락할 수 있고, Owner 본인이거나 이미 Collaborator면 409입니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "수락 완료",
                    content = @Content(schema = @Schema(implementation = InviteAcceptResponse.class))),
            @ApiResponse(responseCode = "401", description = "UNAUTHORIZED, TOKEN_EXPIRED, INVALID_TOKEN",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "INVITE_NOT_FOUND, PLAYLIST_NOT_FOUND, USER_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "ALREADY_COLLABORATOR",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "410", description = "INVITE_EXPIRED",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/invites/{inviteToken}/accept")
    public ResponseEntity<InviteAcceptResponse> accept(
            @Parameter(description = "초대 토큰 (43자)", example = "oZcPT5YV_-seMVNVFTSHTrtQwT8KOH3fNKkAQbkiTzE")
            @PathVariable String inviteToken,
            @AuthenticationPrincipal String userId) {
        InviteAcceptResponse response = inviteService.accept(inviteToken, toUserId(userId));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // JWT 필터가 넣어 둔 사용자 id(문자열)를 Long으로. 인증 정보가 없으면 null (서비스에서 401)
    private static Long toUserId(String userId) {
        return userId == null ? null : Long.valueOf(userId);
    }
}