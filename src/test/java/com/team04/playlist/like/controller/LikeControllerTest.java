package com.team04.playlist.like.controller;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.like.dto.LikeResponse;
import com.team04.playlist.like.service.LikeService;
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
 * 좋아요 API 의 요청·응답 형식(상태 코드, JSON 필드, 에러 형식)을 검증한다.
 * 보안 필터는 끄고(addFilters = false) 로그인 사용자는 SecurityContext 에 직접 넣는다. 비즈니스 로직은 LikeService 테스트가 맡는다.
 */
@WebMvcTest(LikeController.class)
@AutoConfigureMockMvc(addFilters = false)
class LikeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LikeService likeService;

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("좋아요: 200, 좋아요 상태와 좋아요 수를 응답")
    void like() throws Exception {
        given(likeService.like(1L, 10L)).willReturn(LikeResponse.of(10L, true, 5));

        mockMvc.perform(put("/api/v1/playlists/10/like").with(loginUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playlistId").value(10))
                .andExpect(jsonPath("$.liked").value(true))
                .andExpect(jsonPath("$.likeCount").value(5));
    }

    @Test
    @DisplayName("좋아요: 비공개 플레이리스트 → 403 PRIVATE_PLAYLIST 공통 에러 형식")
    void likePrivate() throws Exception {
        given(likeService.like(1L, 10L)).willThrow(new BusinessException(ErrorCode.PRIVATE_PLAYLIST));

        mockMvc.perform(put("/api/v1/playlists/10/like").with(loginUser(1L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("PRIVATE_PLAYLIST"))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @DisplayName("좋아요: 없는 플레이리스트 → 404 PLAYLIST_NOT_FOUND")
    void likeNotFound() throws Exception {
        given(likeService.like(1L, 999L)).willThrow(new BusinessException(ErrorCode.PLAYLIST_NOT_FOUND));

        mockMvc.perform(put("/api/v1/playlists/999/like").with(loginUser(1L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PLAYLIST_NOT_FOUND"));
    }

    @Test
    @DisplayName("좋아요: playlistId 가 숫자가 아니면 서비스까지 가지 않고 400")
    void likeWithInvalidId() throws Exception {
        mockMvc.perform(put("/api/v1/playlists/abc/like").with(loginUser(1L)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("좋아요 취소: 204, 본문 없음, 로그인 사용자 ID 로 서비스 호출")
    void unlike() throws Exception {
        mockMvc.perform(delete("/api/v1/playlists/10/like").with(loginUser(1L)))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(likeService).unlike(1L, 10L);
    }

    @Test
    @DisplayName("좋아요 취소: 삭제된 플레이리스트 → 404 PLAYLIST_NOT_FOUND")
    void unlikeDeleted() throws Exception {
        willThrow(new BusinessException(ErrorCode.PLAYLIST_NOT_FOUND)).given(likeService).unlike(1L, 10L);

        mockMvc.perform(delete("/api/v1/playlists/10/like").with(loginUser(1L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PLAYLIST_NOT_FOUND"));
    }

    private static RequestPostProcessor loginUser(Long userId) {
        return request -> {
            SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                    String.valueOf(userId), null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
            return request;
        };
    }
}
