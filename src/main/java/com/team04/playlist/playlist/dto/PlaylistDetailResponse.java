package com.team04.playlist.playlist.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.team04.playlist.playlist.entity.Playlist;
import com.team04.playlist.playlist.entity.PlaylistRole;
import com.team04.playlist.track.dto.PlaylistTrackResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;

// 상세 조회 응답. 기본 정보 + 내 역할 + 좋아요 여부 + 곡 목록
@Schema(description = "플레이리스트 상세 응답")
public record PlaylistDetailResponse(

        @Schema(description = "플레이리스트 ID", example = "1")
        Long playlistId,

        @Schema(description = "만든 사람 ID", example = "1")
        Long ownerId,

        @Schema(description = "만든 사람 닉네임", example = "user1")
        String ownerNickname,

        @Schema(description = "제목", example = "테스트 플레이리스트 1")
        String title,

        @Schema(description = "설명", example = "테스트 설명")
        String description,

        @Schema(description = "공개 여부", example = "true")
        boolean isPublic,

        @Schema(description = "좋아요 수", example = "3")
        int likeCount,

        @Schema(description = "만든 시각", example = "2026-12-01T12:40:06")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime createdAt,

        @Schema(description = "내 역할 (비로그인이면 VIEWER)", example = "VIEWER")
        PlaylistRole myRole,

        @Schema(description = "내가 좋아요를 눌렀는지 (비로그인이면 false)", example = "false")
        boolean liked,

        @Schema(description = "곡 목록 (순번대로)")
        List<PlaylistTrackResponse> tracks
) {

    public static PlaylistDetailResponse of(Playlist playlist, PlaylistRole myRole, boolean liked,
                                            List<PlaylistTrackResponse> tracks) {
        return new PlaylistDetailResponse(
                playlist.getId(),
                playlist.getOwner().getId(),
                playlist.getOwner().getNickname(),
                playlist.getTitle(),
                playlist.getDescription(),
                playlist.isPublic(),
                playlist.getLikeCount(),
                playlist.getCreatedAt(),
                myRole,
                liked,
                tracks);
    }
}