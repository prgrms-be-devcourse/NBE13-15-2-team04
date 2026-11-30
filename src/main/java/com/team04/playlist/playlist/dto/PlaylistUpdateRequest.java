package com.team04.playlist.playlist.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "플레이리스트 수정 요청. 보낸 값만 바뀐다")
public record PlaylistUpdateRequest(

        @Schema(description = "제목 (1~30자, 생략하면 그대로)", example = "수정된 제목")
        @Pattern(regexp = ".*\\S.*", message = "제목을 입력해 주세요.")
        @Size(max = 30, message = "제목은 30자 이하여야 합니다.")
        String title,

        @Schema(description = "설명 (200자 이하, 생략하면 그대로)", example = "수정된 설명")
        @Size(max = 200, message = "설명은 200자 이하여야 합니다.")
        String description,

        @Schema(description = "공개 여부 (생략하면 그대로)", example = "false")
        Boolean isPublic
) {
}