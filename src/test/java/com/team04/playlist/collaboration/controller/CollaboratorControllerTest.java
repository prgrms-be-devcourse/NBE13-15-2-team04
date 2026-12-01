package com.team04.playlist.collaboration.controller;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team04.playlist.collaboration.dto.CollaboratorResponse;
import com.team04.playlist.collaboration.service.CollaboratorService;
import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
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

@WebMvcTest(CollaboratorController.class)
@AutoConfigureMockMvc(addFilters = false)
class CollaboratorControllerTest {

    private static final LocalDateTime JOINED_AT = LocalDateTime.of(2026, 11, 30, 10, 0);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CollaboratorService collaboratorService;

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("목록: 비로그인 200, 공동작업자 id·닉네임·참여 시각")
    void getCollaborators() throws Exception {
        given(collaboratorService.getCollaborators(10L, null))
                .willReturn(List.of(new CollaboratorResponse(2L, "user2", JOINED_AT)));

        mockMvc.perform(get("/api/v1/playlists/10/collaborators"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(2))
                .andExpect(jsonPath("$[0].nickname").value("user2"))
                .andExpect(jsonPath("$[0].joinedAt").value("2026-11-30T10:00:00"));
    }

    @Test
    @DisplayName("강등·나가기: 204, 대상 id와 로그인 사용자 id를 나눠서 넘김")
    void removeCollaborator() throws Exception {
        mockMvc.perform(delete("/api/v1/playlists/10/collaborators/2").with(loginUser(1L)))
                .andExpect(status().isNoContent());

        verify(collaboratorService).removeCollaborator(10L, 2L, 1L);
    }

    @Test
    @DisplayName("강등·나가기: OWNER도 본인도 아님 → 403 NOT_PLAYLIST_OWNER")
    void removeCollaboratorByOther() throws Exception {
        willThrow(new BusinessException(ErrorCode.NOT_PLAYLIST_OWNER))
                .given(collaboratorService).removeCollaborator(10L, 2L, 3L);

        mockMvc.perform(delete("/api/v1/playlists/10/collaborators/2").with(loginUser(3L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_PLAYLIST_OWNER"));
    }

    // 필터를 끈 테스트라 JWT 필터 대신 사용자 id(문자열)를 로그인 정보로 직접 넣는다
    private static RequestPostProcessor loginUser(Long userId) {
        return request -> {
            SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                    String.valueOf(userId), null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
            return request;
        };
    }
}