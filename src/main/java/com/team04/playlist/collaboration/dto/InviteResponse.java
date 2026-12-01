package com.team04.playlist.collaboration.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.team04.playlist.collaboration.entity.PlaylistInvite;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "초대 링크 생성 응답")
public record InviteResponse(

        @Schema(description = "플레이리스트 ID", example = "1")
        Long playlistId,

        @Schema(description = "초대 토큰 (43자). 초대 주소에 넣어 공유한다", example = "oZcPT5YV_-seMVNVFTSHTrtQwT8KOH3fNKkAQbkiTzE")
        String inviteToken,

        @Schema(description = "만료 시각 (만든 뒤 1일)", example = "2026-11-28T09:56:30")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime expiresAt
) {

    public static InviteResponse from(PlaylistInvite invite) {
        return new InviteResponse(
                invite.getPlaylistId(),
                invite.getToken(),
                invite.getExpiresAt());
    }
}