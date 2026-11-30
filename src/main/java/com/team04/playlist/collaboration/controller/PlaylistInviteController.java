package com.team04.playlist.collaboration.controller;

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
            description = "OWNER만 가능. 플레이리스트당 링크는 1개이고, 다시 만들면 새 토큰으로 바뀌어 이전 링크는 쓸 수 없습니다. "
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

    private static Long toUserId(String userId) {
        return userId == null ? null : Long.valueOf(userId);
    }
}
