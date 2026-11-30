package com.team04.playlist.collaboration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.team04.playlist.collaboration.dto.InviteResponse;
import com.team04.playlist.collaboration.entity.PlaylistInvite;
import com.team04.playlist.collaboration.repository.PlaylistInviteRepository;
import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.playlist.service.PlaylistAccessChecker;
import java.time.LocalDateTime;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PlaylistInviteServiceTest {

    private static final Long PLAYLIST_ID = 10L;
    private static final Long OWNER_ID = 1L;
    private static final Long GUEST_ID = 2L;

    private final PlaylistInviteRepository inviteRepository = mock(PlaylistInviteRepository.class);
    private final PlaylistAccessChecker accessChecker = mock(PlaylistAccessChecker.class);
    private final InviteTokenGenerator tokenGenerator = mock(InviteTokenGenerator.class);
    private final PlaylistInviteService inviteService =
            new PlaylistInviteService(inviteRepository, accessChecker, tokenGenerator);

    @Test
    @DisplayName("링크 생성: 처음이면 새로 저장, 만료는 하루 뒤")
    void createInvite() {
        // 검사기는 가짜(mock)라서 예외를 던지도록 정하지 않으면 OWNER 검사를 통과한 것과 같다
        given(tokenGenerator.generate()).willReturn("new-token");
        given(inviteRepository.findByPlaylistId(PLAYLIST_ID)).willReturn(Optional.empty());
        given(inviteRepository.save(any(PlaylistInvite.class))).willAnswer(invocation -> invocation.getArgument(0));

        InviteResponse response = inviteService.createInvite(PLAYLIST_ID, OWNER_ID);

        assertThat(response.playlistId()).isEqualTo(PLAYLIST_ID);
        assertThat(response.inviteToken()).isEqualTo("new-token");
        assertThat(response.expiresAt()).isBetween(
                LocalDateTime.now().plusDays(1).minusMinutes(1), LocalDateTime.now().plusDays(1));
        verify(inviteRepository).save(any(PlaylistInvite.class));
    }

    @Test
    @DisplayName("링크 재발급: 이미 있으면 새 토큰으로 바꾸고 새로 저장하지 않음")
    void reissueInvite() {
        PlaylistInvite existing = PlaylistInvite.create(PLAYLIST_ID, OWNER_ID, "old-token", LocalDateTime.now().plusDays(1));
        given(inviteRepository.findByPlaylistId(PLAYLIST_ID)).willReturn(Optional.of(existing));
        given(tokenGenerator.generate()).willReturn("new-token");

        InviteResponse response = inviteService.createInvite(PLAYLIST_ID, OWNER_ID);

        assertThat(response.inviteToken()).isEqualTo("new-token");
        assertThat(existing.getToken()).isEqualTo("new-token");
        verify(inviteRepository, never()).save(any());
    }

    @Test
    @DisplayName("링크 생성: OWNER가 아니면 검사기 예외 그대로, 저장 안 함")
    void createInviteByNotOwner() {
        given(accessChecker.getOwned(PLAYLIST_ID, GUEST_ID)).willThrow(new BusinessException(ErrorCode.NOT_PLAYLIST_OWNER));

        assertError(() -> inviteService.createInvite(PLAYLIST_ID, GUEST_ID), ErrorCode.NOT_PLAYLIST_OWNER);
        verify(inviteRepository, never()).save(any());
    }

    // ===== 도우미 =====

    private void assertError(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(expected);
    }
}