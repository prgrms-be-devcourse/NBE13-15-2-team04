package com.team04.playlist.collaboration.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.team04.playlist.collaboration.entity.Collaborator;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "Collaborator 목록 한 줄")
public record CollaboratorResponse(

        @Schema(description = "사용자 ID", example = "2")
        Long userId,

        @Schema(description = "닉네임", example = "user2")
        String nickname,

        @Schema(description = "Collaborator가 된 시각", example = "2026-11-30T12:22:05")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime joinedAt
) {

    public static CollaboratorResponse from(Collaborator collaborator) {
        return new CollaboratorResponse(
                collaborator.getUser().getId(),
                collaborator.getUser().getNickname(),
                collaborator.getCreatedAt());
    }
}