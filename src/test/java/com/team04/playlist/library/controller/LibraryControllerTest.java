package com.team04.playlist.library.controller;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.global.response.PageResponse;
import com.team04.playlist.library.dto.LibraryPlaylistAddResponse;
import com.team04.playlist.library.dto.LibraryResponse;
import com.team04.playlist.library.service.LibraryService;
import com.team04.playlist.playlist.dto.PlaylistSummaryResponse;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * 보관함 API 의 요청·응답 형식(상태 코드, 페이지 파라미터 기본값, JSON 필드, 에러 형식)을 검증한다.
 * 보안 필터는 끄고(addFilters = false) 로그인 사용자는 SecurityContext 에 직접 넣는다. 비즈니스 로직은 LibraryService 테스트가 맡는다.
 */
@WebMvcTest(LibraryController.class)
@AutoConfigureMockMvc(addFilters = false)
class LibraryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LibraryService libraryService;

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("보관함 목록: 파라미터 없으면 page 0, size 20 으로 조회하고 PageResponse 형식으로 응답")
    void getLibrariesWithDefaultPage() throws Exception {
        given(libraryService.getLibraries(1L, 0, 20)).willReturn(
                new PageResponse<>(List.of(new LibraryResponse(3L, "기본 보관함")), 0, 20, 1, false));

        mockMvc.perform(get("/api/v1/libraries").with(loginUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].libraryId").value(3))
                .andExpect(jsonPath("$.content[0].name").value("기본 보관함"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    @DisplayName("보관함 목록: page·size 를 넘기면 그대로 서비스에 전달 (범위 보정은 서비스 몫)")
    void getLibrariesWithPage() throws Exception {
        given(libraryService.getLibraries(1L, 2, 100)).willReturn(new PageResponse<>(List.of(), 2, 50, 0, false));

        mockMvc.perform(get("/api/v1/libraries").param("page", "2").param("size", "100").with(loginUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.size").value(50));
    }

    @Test
    @DisplayName("보관함 목록: size 가 숫자가 아니면 400")
    void getLibrariesWithInvalidSize() throws Exception {
        mockMvc.perform(get("/api/v1/libraries").param("size", "many").with(loginUser(1L)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("보관함의 플레이리스트: 200, 플레이리스트 요약 목록")
    void getLibraryPlaylists() throws Exception {
        given(libraryService.getLibraryPlaylists(1L, 3L, 0, 20)).willReturn(new PageResponse<>(
                List.of(new PlaylistSummaryResponse(10L, 2L, "user2", "새벽 감성", true, 7,
                        LocalDateTime.of(2026, 11, 27, 10, 0))),
                0, 20, 1, false));

        mockMvc.perform(get("/api/v1/libraries/3/playlists").with(loginUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].playlistId").value(10))
                .andExpect(jsonPath("$.content[0].ownerNickname").value("user2"))
                .andExpect(jsonPath("$.content[0].title").value("새벽 감성"))
                .andExpect(jsonPath("$.content[0].likeCount").value(7));
    }

    @Test
    @DisplayName("보관함의 플레이리스트: 남의 보관함 → 403 NOT_LIBRARY_OWNER 공통 에러 형식")
    void getLibraryPlaylistsOfOthers() throws Exception {
        given(libraryService.getLibraryPlaylists(2L, 3L, 0, 20))
                .willThrow(new BusinessException(ErrorCode.NOT_LIBRARY_OWNER));

        mockMvc.perform(get("/api/v1/libraries/3/playlists").with(loginUser(2L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("NOT_LIBRARY_OWNER"))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @DisplayName("보관함의 플레이리스트: 없는 보관함 → 404 LIBRARY_NOT_FOUND")
    void getLibraryPlaylistsNotFound() throws Exception {
        given(libraryService.getLibraryPlaylists(1L, 999L, 0, 20))
                .willThrow(new BusinessException(ErrorCode.LIBRARY_NOT_FOUND));

        mockMvc.perform(get("/api/v1/libraries/999/playlists").with(loginUser(1L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("LIBRARY_NOT_FOUND"));
    }

    @Test
    @DisplayName("담기: 200, 보관함 ID 와 플레이리스트 ID 를 응답")
    void addPlaylist() throws Exception {
        given(libraryService.addPlaylist(1L, 3L, 10L)).willReturn(LibraryPlaylistAddResponse.of(3L, 10L));

        mockMvc.perform(put("/api/v1/libraries/3/playlists/10").with(loginUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.libraryId").value(3))
                .andExpect(jsonPath("$.playlistId").value(10));
    }

    @Test
    @DisplayName("담기: 비공개 플레이리스트 → 403 PRIVATE_PLAYLIST")
    void addPrivatePlaylist() throws Exception {
        given(libraryService.addPlaylist(1L, 3L, 10L)).willThrow(new BusinessException(ErrorCode.PRIVATE_PLAYLIST));

        mockMvc.perform(put("/api/v1/libraries/3/playlists/10").with(loginUser(1L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PRIVATE_PLAYLIST"));
    }

    @Test
    @DisplayName("담기: 없는 플레이리스트 → 404 PLAYLIST_NOT_FOUND")
    void addPlaylistNotFound() throws Exception {
        given(libraryService.addPlaylist(1L, 3L, 999L)).willThrow(new BusinessException(ErrorCode.PLAYLIST_NOT_FOUND));

        mockMvc.perform(put("/api/v1/libraries/3/playlists/999").with(loginUser(1L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PLAYLIST_NOT_FOUND"));
    }

    @Test
    @DisplayName("빼기: 204, 본문 없음, 로그인 사용자 ID 로 서비스 호출")
    void removePlaylist() throws Exception {
        mockMvc.perform(delete("/api/v1/libraries/3/playlists/10").with(loginUser(1L)))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(libraryService).removePlaylist(1L, 3L, 10L);
    }

    @Test
    @DisplayName("빼기: 남의 보관함 → 403 NOT_LIBRARY_OWNER")
    void removePlaylistOfOthers() throws Exception {
        willThrow(new BusinessException(ErrorCode.NOT_LIBRARY_OWNER))
                .given(libraryService).removePlaylist(2L, 3L, 10L);

        mockMvc.perform(delete("/api/v1/libraries/3/playlists/10").with(loginUser(2L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_LIBRARY_OWNER"));
    }

    private static RequestPostProcessor loginUser(Long userId) {
        return request -> {
            SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                    String.valueOf(userId), null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
            return request;
        };
    }
}
