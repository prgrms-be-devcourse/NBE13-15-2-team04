package com.team04.playlist.collaboration.controller;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team04.playlist.collaboration.dto.InviteAcceptResponse;
import com.team04.playlist.collaboration.dto.InviteInfoResponse;
import com.team04.playlist.collaboration.dto.InviteResponse;
import com.team04.playlist.collaboration.service.PlaylistInviteService;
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

@WebMvcTest(PlaylistInviteController.class)
@AutoConfigureMockMvc(addFilters = false)
class PlaylistInviteControllerTest {

    private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2026, 12, 7, 10, 0);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PlaylistInviteService inviteService;

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("링크 생성: 201, 토큰과 만료 시각")
    void createInvite() throws Exception {
        given(inviteService.createInvite(10L, 1L)).willReturn(new InviteResponse(10L, "new-token", EXPIRES_AT));

        mockMvc.perform(post("/api/v1/playlists/10/invites").with(loginUser(1L)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.playlistId").value(10))
                .andExpect(jsonPath("$.inviteToken").value("new-token"))
                .andExpect(jsonPath("$.expiresAt").value("2026-12-07T10:00:00"));
    }

    @Test
    @DisplayName("링크 생성: OWNER 아님 → 403 NOT_PLAYLIST_OWNER")
    void createInviteByNotOwner() throws Exception {
        given(inviteService.createInvite(10L, 2L)).willThrow(new BusinessException(ErrorCode.NOT_PLAYLIST_OWNER));

        mockMvc.perform(post("/api/v1/playlists/10/invites").with(loginUser(2L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_PLAYLIST_OWNER"));
    }

    @Test
    @DisplayName("링크 생성: 헤더 없음 → 401 UNAUTHORIZED")
    void createInviteWithoutLogin() throws Exception {
        given(inviteService.createInvite(10L, null)).willThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        mockMvc.perform(post("/api/v1/playlists/10/invites"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("초대 정보: 200, 제목·만든 사람 닉네임·만료 시각")
    void getInviteInfo() throws Exception {
        given(inviteService.getInviteInfo("token", 2L))
                .willReturn(new InviteInfoResponse(10L, "제목", "user1", EXPIRES_AT));

        mockMvc.perform(get("/api/v1/invites/token").with(loginUser(2L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playlistId").value(10))
                .andExpect(jsonPath("$.title").value("제목"))
                .andExpect(jsonPath("$.ownerNickname").value("user1"))
                .andExpect(jsonPath("$.expiresAt").value("2026-12-07T10:00:00"));
    }

    @Test
    @DisplayName("초대 정보: 만료 → 410 INVITE_EXPIRED")
    void getInviteInfoExpired() throws Exception {
        given(inviteService.getInviteInfo("token", 2L)).willThrow(new BusinessException(ErrorCode.INVITE_EXPIRED));

        mockMvc.perform(get("/api/v1/invites/token").with(loginUser(2L)))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("INVITE_EXPIRED"));
    }

    @Test
    @DisplayName("수락: 201, 역할 COLLABORATOR")
    void accept() throws Exception {
        given(inviteService.accept("token", 2L)).willReturn(InviteAcceptResponse.of(10L, 2L));

        mockMvc.perform(post("/api/v1/invites/token/accept").with(loginUser(2L)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.playlistId").value(10))
                .andExpect(jsonPath("$.userId").value(2))
                .andExpect(jsonPath("$.role").value("COLLABORATOR"));
    }

    @Test
    @DisplayName("수락: 없는 토큰 → 404 INVITE_NOT_FOUND")
    void acceptNotFound() throws Exception {
        given(inviteService.accept("token", 2L)).willThrow(new BusinessException(ErrorCode.INVITE_NOT_FOUND));

        mockMvc.perform(post("/api/v1/invites/token/accept").with(loginUser(2L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INVITE_NOT_FOUND"));
    }

    @Test
    @DisplayName("수락: 이미 공동작업자 → 409 ALREADY_COLLABORATOR")
    void acceptAlreadyCollaborator() throws Exception {
        given(inviteService.accept("token", 2L)).willThrow(new BusinessException(ErrorCode.ALREADY_COLLABORATOR));

        mockMvc.perform(post("/api/v1/invites/token/accept").with(loginUser(2L)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_COLLABORATOR"));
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