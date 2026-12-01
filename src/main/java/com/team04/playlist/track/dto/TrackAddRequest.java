package com.team04.playlist.track.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

// 곡 추가 요청
public record TrackAddRequest(
        @Schema(description = "곡 검색 결과의 externalId (iTunes trackId)", example = "1234567890")
        @NotNull(message = "externalId를 입력해 주세요.")
        @Positive(message = "externalId가 올바르지 않습니다.")
        Long externalId
) {
}
