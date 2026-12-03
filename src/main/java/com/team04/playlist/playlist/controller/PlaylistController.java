package com.team04.playlist.playlist.controller;

import com.team04.playlist.global.exception.ErrorResponse;
import com.team04.playlist.global.response.PageResponse;
import com.team04.playlist.like.dto.RankingResponse;
import com.team04.playlist.like.service.RankingService;
import com.team04.playlist.playlist.dto.PlaylistCreateRequest;
import com.team04.playlist.playlist.dto.PlaylistDetailResponse;
import com.team04.playlist.playlist.dto.PlaylistResponse;
import com.team04.playlist.playlist.dto.PlaylistSort;
import com.team04.playlist.playlist.dto.PlaylistSummaryResponse;
import com.team04.playlist.playlist.dto.PlaylistUpdateRequest;
import com.team04.playlist.playlist.service.PlaylistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "플레이리스트")
@RestController
@RequestMapping("/api/v1/playlists")
@RequiredArgsConstructor
public class PlaylistController {

    private final PlaylistService playlistService;
    //랭킹 계산·캐시는 like 도메인 (명세 7: 컨트롤러는 playlist, 계산은 like)
    private final RankingService rankingService;

    @Operation(
            summary = "플레이리스트 생성",
            description = "로그인 필요. 제목은 1~30자, 설명은 200자 이하입니다. isPublic을 보내지 않으면 공개로 만듭니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "생성 완료",
                    content = @Content(schema = @Schema(implementation = PlaylistResponse.class))),
            @ApiResponse(responseCode = "400", description = "INVALID_INPUT (제목 없음·30자 초과, 설명 200자 초과)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "UNAUTHORIZED, TOKEN_EXPIRED, INVALID_TOKEN",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "USER_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping
    public ResponseEntity<PlaylistResponse> create(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody PlaylistCreateRequest request) {
        PlaylistResponse response = playlistService.create(toUserId(userId), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(
            summary = "공개 플레이리스트 목록",
            description = "로그인 없이 조회할 수 있습니다. 공개이고 삭제되지 않은 플레이리스트만 페이지 단위로 조회합니다. "
                    + "q를 보내면 제목에 그 글자가 들어간 것만 찾습니다(대소문자 무시).")
    @ApiResponses({
            // content를 비워 두면 반환 타입(PageResponse<PlaylistSummaryResponse>)으로 목록 한 줄 모양까지 문서에 나온다
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "INVALID_INPUT (잘못된 sort, 30자 넘는 q)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping
    public ResponseEntity<PageResponse<PlaylistSummaryResponse>> getPublicPlaylists(
            @Parameter(description = "정렬: latest(최신순), likes(좋아요순)", example = "latest") @RequestParam(defaultValue = "latest") String sort,
            @Parameter(description = "페이지 번호 (0부터)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기 (최대 50)", example = "20") @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "제목 검색어 (30자 이하, 없으면 전체 목록)", example = "출근")
            @Size(max = 30, message = "검색어는 30자 이하여야 합니다.") @RequestParam(required = false) String q) {
        PlaylistSort playlistSort = PlaylistSort.from(sort);
        PageResponse<PlaylistSummaryResponse> response = (q == null || q.isBlank())
                ? playlistService.getPublicPlaylists(playlistSort, page, size)
                : playlistService.searchPublicPlaylists(q, playlistSort, page, size);
        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "좋아요 랭킹 Top 100",
            description = "로그인 없이 조회 가능. 공개·삭제되지 않은 플레이리스트를 좋아요 많은 순(같으면 최신 순)으로 "
                    + "최대 100개 응답합니다. items 의 0번이 1위입니다. 결과는 10분 동안 캐시됩니다.")
    @SecurityRequirements
    @ApiResponse(responseCode = "200", description = "조회 성공",
            content = @Content(schema = @Schema(implementation = RankingResponse.class)))
    @GetMapping("/ranking")
    public ResponseEntity<RankingResponse> getRanking() {
        return ResponseEntity.ok(rankingService.getTop100());
    }

    @Operation(
            summary = "플레이리스트 상세",
            description = "로그인 없이 조회할 수 있습니다(비공개면 Owner·Collaborator만). "
                    + "기본 정보와 내 역할(myRole), 좋아요 여부(liked), 곡 목록(tracks)을 함께 응답합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공",
                    content = @Content(schema = @Schema(implementation = PlaylistDetailResponse.class))),
            @ApiResponse(responseCode = "401", description = "UNAUTHORIZED (비공개 플레이리스트를 로그인 없이 조회)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "PRIVATE_PLAYLIST",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "PLAYLIST_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{playlistId}")
    public ResponseEntity<PlaylistDetailResponse> getDetail(
            @Parameter(description = "조회할 플레이리스트 ID", example = "1") @PathVariable Long playlistId,
            @AuthenticationPrincipal String userId) {
        return ResponseEntity.ok(playlistService.getDetail(playlistId, toUserId(userId)));
    }

    @Operation(
            summary = "플레이리스트 수정",
            description = "Owner만 가능. 보낸 값만 바꾸고, 보내지 않은 값은 그대로 둡니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "수정 완료",
                    content = @Content(schema = @Schema(implementation = PlaylistResponse.class))),
            @ApiResponse(responseCode = "400", description = "INVALID_INPUT (빈 제목·30자 초과, 설명 200자 초과)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "UNAUTHORIZED, TOKEN_EXPIRED, INVALID_TOKEN",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "PRIVATE_PLAYLIST, NOT_PLAYLIST_OWNER",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "PLAYLIST_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PatchMapping("/{playlistId}")
    public ResponseEntity<PlaylistResponse> update(
            @Parameter(description = "수정할 플레이리스트 ID", example = "1") @PathVariable Long playlistId,
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody PlaylistUpdateRequest request) {
        PlaylistResponse response = playlistService.update(playlistId, toUserId(userId), request);
        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "플레이리스트 삭제",
            description = "Owner만 가능. 소프트 삭제라 데이터는 남지만, 이후 모든 조회에서 없는 것으로 취급합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "삭제 완료"),
            @ApiResponse(responseCode = "401", description = "UNAUTHORIZED, TOKEN_EXPIRED, INVALID_TOKEN",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "PRIVATE_PLAYLIST, NOT_PLAYLIST_OWNER",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "PLAYLIST_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @DeleteMapping("/{playlistId}")
    public ResponseEntity<Void> delete(
            @Parameter(description = "삭제할 플레이리스트 ID", example = "1") @PathVariable Long playlistId,
            @AuthenticationPrincipal String userId) {
        playlistService.delete(playlistId, toUserId(userId));
        return ResponseEntity.noContent().build();
    }

    // JWT 필터가 넣어 둔 사용자 id(문자열)를 Long으로. 비로그인이면 null ("anonymousUser"도 비로그인)
    private static Long toUserId(String userId) {
        return userId == null || "anonymousUser".equals(userId) ? null : Long.valueOf(userId);
    }
}
