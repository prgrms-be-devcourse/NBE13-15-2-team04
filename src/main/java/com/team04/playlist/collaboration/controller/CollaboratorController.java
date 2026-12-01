package com.team04.playlist.collaboration.controller;

import com.team04.playlist.collaboration.dto.CollaboratorResponse;
import com.team04.playlist.collaboration.service.CollaboratorService;
import com.team04.playlist.global.exception.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "협업")
@RestController
@RequestMapping("/api/v1/playlists/{playlistId}/collaborators")
@RequiredArgsConstructor
public class CollaboratorController {

    private final CollaboratorService collaboratorService;

    @Operation(
            summary = "Collaborator 목록",
            description = "플레이리스트를 볼 수 있으면 조회할 수 있습니다(공개면 로그인 없이, 비공개면 Owner·Collaborator만). "
                    + "Collaborator가 들어온 순서대로 응답하고, Owner는 목록에 넣지 않습니다.")
    @ApiResponses({
            // content를 비워 두면 반환 타입(List<CollaboratorResponse>)으로 문서에 나온다
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "401", description = "UNAUTHORIZED (비공개 플레이리스트를 로그인 없이 조회)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "PRIVATE_PLAYLIST",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "PLAYLIST_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping
    public ResponseEntity<List<CollaboratorResponse>> getCollaborators(
            @Parameter(description = "플레이리스트 ID", example = "1") @PathVariable Long playlistId,
            @AuthenticationPrincipal String loginUserId) {
        return ResponseEntity.ok(collaboratorService.getCollaborators(playlistId, toUserId(loginUserId)));
    }

    @Operation(
            summary = "Collaborator 강등·나가기",
            description = "로그인 필요. Owner는 Collaborator를 뺄 수 있고(강등), Collaborator는 본인만 나갈 수 있습니다. ")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "강등·나가기 완료"),
            @ApiResponse(responseCode = "401", description = "UNAUTHORIZED, TOKEN_EXPIRED, INVALID_TOKEN",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "PRIVATE_PLAYLIST, NOT_PLAYLIST_OWNER",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "PLAYLIST_NOT_FOUND, COLLABORATOR_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> removeCollaborator(
            @Parameter(description = "플레이리스트 ID", example = "1") @PathVariable Long playlistId,
            @Parameter(description = "뺄 Collaborator의 사용자 ID", example = "2") @PathVariable("userId") Long targetUserId,
            @AuthenticationPrincipal String loginUserId) {
        collaboratorService.removeCollaborator(playlistId, targetUserId, toUserId(loginUserId));
        return ResponseEntity.noContent().build();
    }

    // JWT 필터가 넣어 둔 사용자 id(문자열)를 Long으로. 비로그인이면 null ("anonymousUser"도 비로그인)
    private static Long toUserId(String userId) {
        return userId == null || "anonymousUser".equals(userId) ? null : Long.valueOf(userId);
    }
}