package com.team04.playlist.track.controller;

import com.team04.playlist.track.dto.TrackAddRequest;
import com.team04.playlist.track.dto.TrackMoveRequest;
import com.team04.playlist.track.dto.PlaylistTrackResponse;
import com.team04.playlist.track.service.TrackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 플레이리스트에 담긴 곡 편집 API
@Tag(name = "트랙")
@RestController
@RequestMapping("/api/v1/playlists/{playlistId}/tracks")
@RequiredArgsConstructor
public class PlaylistTrackController {

    private final TrackService trackService;

    @Operation(summary = "곡 추가", description = "플레이리스트 맨 뒤에 곡을 추가합니다. 권한: OWNER, COLLABORATOR")
    @PostMapping
    public ResponseEntity<PlaylistTrackResponse> addTrack(
            @PathVariable Long playlistId,
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody TrackAddRequest request) {
        PlaylistTrackResponse response = trackService.addTrack(playlistId, toUserId(userId), request.externalId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(summary = "곡 제거", description = "플레이리스트에서 곡을 빼고 뒤 곡들의 순번을 한 칸씩 당깁니다. 권한: OWNER, COLLABORATOR")
    @DeleteMapping("/{trackId}")
    public ResponseEntity<Void> removeTrack(
            @PathVariable Long playlistId,
            @PathVariable Long trackId,
            @AuthenticationPrincipal String userId) {
        trackService.removeTrack(playlistId, toUserId(userId), trackId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "곡 순서 변경", description = "곡을 목표 순번으로 옮기고, 바뀐 전체 곡 목록을 순서대로 돌려줍니다. 권한: OWNER, COLLABORATOR")
    @PatchMapping("/{trackId}/position")
    public ResponseEntity<List<PlaylistTrackResponse>> moveTrack(
            @PathVariable Long playlistId,
            @PathVariable Long trackId,
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody TrackMoveRequest request) {
        return ResponseEntity.ok(trackService.moveTrack(playlistId, toUserId(userId), trackId, request.position()));
    }

    // JWT 필터가 넣어 둔 사용자 id(문자열)를 Long으로. 인증 정보가 없으면 null (권한 검사기에서 401)
    private static Long toUserId(String userId) {
        return userId == null ? null : Long.valueOf(userId);
    }
}
