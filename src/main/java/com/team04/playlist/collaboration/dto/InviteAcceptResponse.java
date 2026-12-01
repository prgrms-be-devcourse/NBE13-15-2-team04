package com.team04.playlist.collaboration.dto;

import com.team04.playlist.playlist.entity.PlaylistRole;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "초대 수락 응답")
public record InviteAcceptResponse(

        @Schema(description = "플레이리스트 ID", example = "1")
        Long playlistId,

        @Schema(description = "수락한 사용자 ID", example = "2")
        Long userId,

        @Schema(description = "수락 후 역할", example = "COLLABORATOR")
        PlaylistRole role
) {

    public static InviteAcceptResponse of(Long playlistId, Long userId) {
        return new InviteAcceptResponse(playlistId, userId, PlaylistRole.COLLABORATOR);
    }
}