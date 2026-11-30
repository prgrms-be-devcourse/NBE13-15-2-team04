package com.team04.playlist.playlist.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.team04.playlist.playlist.entity.Playlist;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "플레이리스트 생성·수정 응답")
public record PlaylistResponse(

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

        @Schema(description = "공개 여부", example = "false")
        boolean isPublic,

        @Schema(description = "좋아요 수", example = "0")
        int likeCount,

        @Schema(description = "만든 시각", example = "2026-11-26T12:18:49")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime createdAt
) {

    public static PlaylistResponse from(Playlist playlist) {
        return new PlaylistResponse(
                playlist.getId(),
                playlist.getOwner().getId(),
                playlist.getOwner().getNickname(),
                playlist.getTitle(),
                playlist.getDescription(),
                playlist.isPublic(),
                playlist.getLikeCount(),
                playlist.getCreatedAt());
    }
}