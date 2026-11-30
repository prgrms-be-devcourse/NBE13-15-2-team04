package com.team04.playlist.library.dto;

import com.team04.playlist.library.entity.Library;
import io.swagger.v3.oas.annotations.media.Schema;

//내 보관함 목록의 항목 하나
@Schema(description = "보관함")
public record LibraryResponse(

        @Schema(description = "보관함 ID", example = "1")
        Long libraryId,

        @Schema(description = "보관함 이름", example = "기본 보관함")
        String name
) {

    public static LibraryResponse from(Library library) {
        return new LibraryResponse(library.getId(), library.getName());
    }
}
