package com.team04.playlist.playlist.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.team04.playlist.playlist.entity.Playlist;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

// 목록 한 줄
@Schema(description = "플레이리스트 목록 한 줄")
public record PlaylistSummaryResponse(

        @Schema(description = "플레이리스트 ID", example = "1")
        Long playlistId,

        @Schema(description = "만든 사람 ID", example = "1")
        Long ownerId,

        @Schema(description = "만든 사람 닉네임", example = "user1")
        String ownerNickname,

        @Schema(description = "제목", example = "테스트 플레이리스트 1")
        String title,

        @Schema(description = "공개 여부", example = "true")
        boolean isPublic,

        @Schema(description = "좋아요 수", example = "0")
        int likeCount,

        @Schema(description = "만든 시각", example = "2026-11-26T12:18:49")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime createdAt
) {

    public static PlaylistSummaryResponse from(Playlist playlist) {
        return new PlaylistSummaryResponse(
                playlist.getId(),
                playlist.getOwner().getId(),
                playlist.getOwner().getNickname(),
                playlist.getTitle(),
                playlist.isPublic(),
                playlist.getLikeCount(),
                playlist.getCreatedAt());
    }
}