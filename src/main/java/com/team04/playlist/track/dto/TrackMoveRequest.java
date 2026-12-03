package com.team04.playlist.track.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

// 곡 순서 변경 요청
public record TrackMoveRequest(
        @Schema(description = "옮길 목표 순번 (1부터, 곡 수 이하)", example = "2")
        @NotNull(message = "position을 입력해 주세요.")
        @Positive(message = "position은 1 이상이어야 합니다.")
        Integer position
) {
}
