package com.team04.playlist.track.controller;

import com.team04.playlist.track.dto.TrackSearchResponse;
import com.team04.playlist.track.entity.Track;
import com.team04.playlist.track.service.TrackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "트랙")
@RestController
@RequestMapping("/api/v1/tracks")
@RequiredArgsConstructor
public class TrackController {

    private final TrackService trackService;

    @Operation(summary = "곡 검색", description = "iTunes Search API로 곡을 검색합니다. 권한: 로그인")
    @GetMapping("/search")
    public ResponseEntity<List<TrackSearchResponse>> search(
            @Parameter(description = "검색어 (1~50자)", example = "아이유")
            @RequestParam
            @NotBlank(message = "검색어를 입력해 주세요.")
            @Size(max = Track.MAX_KEYWORD_LENGTH, message = "검색어는 50자 이하로 입력해 주세요.")
            String q,
            @Parameter(description = "결과 개수 (기본 20, 최대 50)", example = "20")
            @RequestParam(required = false)
            @Min(value = 1, message = "limit은 1~50 사이로 입력해 주세요.")
            @Max(value = Track.MAX_SEARCH_LIMIT, message = "limit은 1~50 사이로 입력해 주세요.")
            Integer limit
    ) {
        return ResponseEntity.ok(trackService.search(q, limit));
    }
}
