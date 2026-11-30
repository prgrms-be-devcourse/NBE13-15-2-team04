package com.team04.playlist.library.controller;

import com.team04.playlist.global.exception.ErrorResponse;
import com.team04.playlist.global.response.PageResponse;
import com.team04.playlist.library.dto.LibraryPlaylistAddResponse;
import com.team04.playlist.library.dto.LibraryResponse;
import com.team04.playlist.library.service.LibraryService;
import com.team04.playlist.playlist.dto.PlaylistSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "보관함")
@RestController
@RequestMapping("/api/v1/libraries")
@RequiredArgsConstructor

public class LibraryController {

    private final LibraryService libraryService;

    @Operation(summary = "내 보관함 목록", description = "로그인 필요. 로그인한 사용자의 보관함을 페이지 단위로 조회합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공 (content 에 LibraryResponse 목록)",
                    content = @Content(schema = @Schema(implementation = PageResponse.class))),
            @ApiResponse(responseCode = "401", description = "UNAUTHORIZED, TOKEN_EXPIRED, INVALID_TOKEN",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping
    public ResponseEntity<PageResponse<LibraryResponse>> getLibraries(
            @AuthenticationPrincipal String userId,
            @Parameter(description = "페이지 번호 (0부터)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기 (최대 50)", example = "20") @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(libraryService.getLibraries(Long.valueOf(userId), page, size));
    }

    @Operation(
            summary = "보관함에 담긴 플레이리스트",
            description = "보관함 주인만 가능. 내가 볼 수 있는 플레이리스트(공개, 또는 비공개여도 내가 OWNER·COLLABORATOR)만 "
                    + "id 오름차순으로 조회합니다. 삭제된 플레이리스트는 제외됩니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공 (content 에 PlaylistSummaryResponse 목록)",
                    content = @Content(schema = @Schema(implementation = PageResponse.class))),
            @ApiResponse(responseCode = "401", description = "UNAUTHORIZED, TOKEN_EXPIRED, INVALID_TOKEN",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "NOT_LIBRARY_OWNER",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "LIBRARY_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{libraryId}/playlists")
    public ResponseEntity<PageResponse<PlaylistSummaryResponse>> getLibraryPlaylists(
            @AuthenticationPrincipal String userId,
            @Parameter(description = "보관함 ID", example = "1") @PathVariable Long libraryId,
            @Parameter(description = "페이지 번호 (0부터)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기 (최대 50)", example = "20") @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(libraryService.getLibraryPlaylists(Long.valueOf(userId), libraryId, page, size));
    }

    @Operation(
            summary = "보관함에 플레이리스트 담기",
            description = "보관함 주인만 가능. 조회할 수 있는 플레이리스트(공개, 또는 비공개면 OWNER·COLLABORATOR)만 담을 수 있습니다. "
                    + "이미 담긴 플레이리스트를 다시 담아도 200으로 같은 결과를 응답합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "담기 완료",
                    content = @Content(schema = @Schema(implementation = LibraryPlaylistAddResponse.class))),
            @ApiResponse(responseCode = "401", description = "UNAUTHORIZED, TOKEN_EXPIRED, INVALID_TOKEN",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "NOT_LIBRARY_OWNER, PRIVATE_PLAYLIST",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "LIBRARY_NOT_FOUND, PLAYLIST_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PutMapping("/{libraryId}/playlists/{playlistId}")
    public ResponseEntity<LibraryPlaylistAddResponse> addPlaylist(
            @AuthenticationPrincipal String userId,
            @Parameter(description = "보관함 ID", example = "1") @PathVariable Long libraryId,
            @Parameter(description = "담을 플레이리스트 ID", example = "10") @PathVariable Long playlistId) {
        return ResponseEntity.ok(libraryService.addPlaylist(Long.valueOf(userId), libraryId, playlistId));
    }

    @Operation(
            summary = "보관함에서 플레이리스트 빼기",
            description = "보관함 주인만 가능. 담겨 있지 않은 플레이리스트를 빼도 204로 응답합니다. "
                    + "비공개로 바뀌었거나 삭제된 플레이리스트도 뺄 수 있습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "빼기 완료"),
            @ApiResponse(responseCode = "401", description = "UNAUTHORIZED, TOKEN_EXPIRED, INVALID_TOKEN",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "NOT_LIBRARY_OWNER",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "LIBRARY_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @DeleteMapping("/{libraryId}/playlists/{playlistId}")
    public ResponseEntity<Void> removePlaylist(
            @AuthenticationPrincipal String userId,
            @Parameter(description = "보관함 ID", example = "1") @PathVariable Long libraryId,
            @Parameter(description = "뺄 플레이리스트 ID", example = "10") @PathVariable Long playlistId) {
        libraryService.removePlaylist(Long.valueOf(userId), libraryId, playlistId);
        return ResponseEntity.noContent().build();
    }
}
