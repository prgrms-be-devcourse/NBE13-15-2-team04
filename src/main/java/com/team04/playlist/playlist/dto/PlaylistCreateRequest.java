package com.team04.playlist.playlist.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "플레이리스트 생성 요청")
public record PlaylistCreateRequest(

        @Schema(description = "제목 (1~30자)", example = "테스트 플레이리스트 1")
        @NotBlank(message = "제목을 입력해 주세요.")
        @Size(max = 30, message = "제목은 30자 이하여야 합니다.")
        String title,

        @Schema(description = "설명 (200자 이하, 생략 가능)", example = "테스트 설명")
        @Size(max = 200, message = "설명은 200자 이하여야 합니다.")
        String description,

        @Schema(description = "공개 여부 (생략하면 공개)", example = "true")
        Boolean isPublic
) {

    // isPublic을 보내지 않았으면 공개 (요청 필드가 아니라 Swagger에서는 숨김)
    @Schema(hidden = true)
    public boolean isPublicOrDefault() {
        return isPublic == null || isPublic;
    }
}