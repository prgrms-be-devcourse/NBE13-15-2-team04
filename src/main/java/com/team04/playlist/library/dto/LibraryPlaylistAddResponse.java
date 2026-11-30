package com.team04.playlist.library.dto;

import io.swagger.v3.oas.annotations.media.Schema;


@Schema(description = "보관함 담기 응답")
public record LibraryPlaylistAddResponse(

        @Schema(description = "보관함 ID", example = "1")
        Long libraryId,

        @Schema(description = "담은 플레이리스트 ID", example = "10")
        Long playlistId
) {

    public static LibraryPlaylistAddResponse of(Long libraryId, Long playlistId) {
        return new LibraryPlaylistAddResponse(libraryId, playlistId);
    }
}
