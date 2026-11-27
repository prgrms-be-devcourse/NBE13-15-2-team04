package com.team04.playlist.track.controller;

import com.team04.playlist.track.dto.TrackSearchResponse;
import com.team04.playlist.track.service.TrackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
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
            @RequestParam String q,
            @Parameter(description = "결과 개수 (기본 20, 최대 50)", example = "20")
            @RequestParam(required = false) Integer limit
    ) {
        return ResponseEntity.ok(trackService.search(q, limit));
    }
}
