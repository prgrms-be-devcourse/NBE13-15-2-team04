package com.team04.playlist.collaboration.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.team04.playlist.collaboration.entity.PlaylistInvite;
import com.team04.playlist.playlist.entity.Playlist;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "초대 정보 조회 응답")
public record InviteInfoResponse(

        @Schema(description = "플레이리스트 ID", example = "1")
        Long playlistId,

        @Schema(description = "플레이리스트 제목", example = "테스트 플레이리스트 1")
        String title,

        @Schema(description = "만든 사람(OWNER) 닉네임", example = "user1")
        String ownerNickname,

        @Schema(description = "링크 만료 시각", example = "2026-11-28T09:56:31")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime expiresAt
) {

    public static InviteInfoResponse of(PlaylistInvite invite, Playlist playlist) {
        return new InviteInfoResponse(
                playlist.getId(),
                playlist.getTitle(),
                playlist.getOwner().getNickname(),
                invite.getExpiresAt());
    }
}