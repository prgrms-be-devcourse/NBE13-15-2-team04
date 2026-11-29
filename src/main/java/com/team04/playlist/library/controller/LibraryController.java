package com.team04.playlist.library.controller;

import com.team04.playlist.global.exception.ErrorResponse;
import com.team04.playlist.global.response.PageResponse;
import com.team04.playlist.library.dto.LibraryResponse;
import com.team04.playlist.library.service.LibraryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "보관함")
@RestController
@RequestMapping("/api/v1/libraries")
@RequiredArgsConstructor

public class LibraryController {

    private final LibraryService libraryService;

    @Operation(summary = "내 보관함 목록", description = "로그인 필요. 로그인한 사용자의 보관함을 페이지 단위로 조회합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공 (content 에 LibraryResponse 목록)",
                    content = @Content(schema = @Schema(implementation = PageResponse.class))),
            @ApiResponse(responseCode = "401", description = "UNAUTHORIZED, TOKEN_EXPIRED, INVALID_TOKEN",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping
    public ResponseEntity<PageResponse<LibraryResponse>> getLibraries(
            @AuthenticationPrincipal String userId,
            @Parameter(description = "페이지 번호 (0부터)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기 (최대 50)", example = "20") @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(libraryService.getLibraries(Long.valueOf(userId), page, size));
    }
}
