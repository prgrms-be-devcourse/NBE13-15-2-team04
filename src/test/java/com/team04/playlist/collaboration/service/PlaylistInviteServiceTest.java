package com.team04.playlist.collaboration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.team04.playlist.collaboration.dto.InviteAcceptResponse;
import com.team04.playlist.collaboration.dto.InviteInfoResponse;
import com.team04.playlist.collaboration.dto.InviteResponse;
import com.team04.playlist.collaboration.entity.Collaborator;
import com.team04.playlist.collaboration.entity.PlaylistInvite;
import com.team04.playlist.collaboration.repository.CollaboratorRepository;
import com.team04.playlist.collaboration.repository.PlaylistInviteRepository;
import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.playlist.entity.Playlist;
import com.team04.playlist.playlist.entity.PlaylistRole;
import com.team04.playlist.playlist.service.PlaylistAccessChecker;
import com.team04.playlist.user.service.UserService;
import com.team04.playlist.user.entity.Provider;
import com.team04.playlist.user.entity.User;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

class PlaylistInviteServiceTest {

    private static final Long PLAYLIST_ID = 10L;
    private static final Long OWNER_ID = 1L;
    private static final Long GUEST_ID = 2L;
    private static final String TOKEN = "invite-token";

    private final PlaylistInviteRepository inviteRepository = mock(PlaylistInviteRepository.class);
    private final PlaylistAccessChecker accessChecker = mock(PlaylistAccessChecker.class);
    private final InviteTokenGenerator tokenGenerator = mock(InviteTokenGenerator.class);
    private final CollaboratorRepository collaboratorRepository = mock(CollaboratorRepository.class);
    private final UserService userService = mock(UserService.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final PlaylistInviteService inviteService = new PlaylistInviteService(
            inviteRepository, accessChecker, tokenGenerator, collaboratorRepository, userService, entityManager);

    private final User owner = newUser(OWNER_ID);
    private final Playlist playlist = newPlaylist();

    // ===== 링크 생성 =====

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
        given(accessChecker.getOwnedWithLock(PLAYLIST_ID, GUEST_ID)).willThrow(new BusinessException(ErrorCode.NOT_PLAYLIST_OWNER));

        assertError(() -> inviteService.createInvite(PLAYLIST_ID, GUEST_ID), ErrorCode.NOT_PLAYLIST_OWNER);
        verify(inviteRepository, never()).save(any());
    }

    // ===== 초대 정보 조회 =====

    @Test
    @DisplayName("초대 정보: 비공개여도 제목, 만든 사람 닉네임, 만료 시각")
    void getInviteInfo() {
        givenInvite(LocalDateTime.now().plusDays(1));

        InviteInfoResponse response = inviteService.getInviteInfo(TOKEN, GUEST_ID);

        assertThat(response.playlistId()).isEqualTo(PLAYLIST_ID);
        assertThat(response.title()).isEqualTo("제목");
        assertThat(response.ownerNickname()).isEqualTo("user1");
    }

    @Test
    @DisplayName("초대 정보: 비로그인 → 401 UNAUTHORIZED")
    void getInviteInfoWithoutLogin() {
        assertError(() -> inviteService.getInviteInfo(TOKEN, null), ErrorCode.UNAUTHORIZED);
    }

    @Test
    @DisplayName("초대 정보: 없는 토큰(재발급 전 토큰 포함) → 404 INVITE_NOT_FOUND")
    void getInviteInfoNotFound() {
        given(inviteRepository.findByToken(TOKEN)).willReturn(Optional.empty());

        assertError(() -> inviteService.getInviteInfo(TOKEN, GUEST_ID), ErrorCode.INVITE_NOT_FOUND);
    }

    @Test
    @DisplayName("초대 정보: 만료된 링크 → 410 INVITE_EXPIRED")
    void getInviteInfoExpired() {
        givenInvite(LocalDateTime.now().minusSeconds(1));

        assertError(() -> inviteService.getInviteInfo(TOKEN, GUEST_ID), ErrorCode.INVITE_EXPIRED);
    }

    @Test
    @DisplayName("초대 정보: 플레이리스트가 삭제됨 → 검사기의 404 PLAYLIST_NOT_FOUND 그대로")
    void getInviteInfoDeletedPlaylist() {
        givenInvite(LocalDateTime.now().plusDays(1));
        given(accessChecker.getActive(PLAYLIST_ID)).willThrow(new BusinessException(ErrorCode.PLAYLIST_NOT_FOUND));

        assertError(() -> inviteService.getInviteInfo(TOKEN, GUEST_ID), ErrorCode.PLAYLIST_NOT_FOUND);
    }

    // ===== 초대 수락 =====

    @Test
    @DisplayName("수락: 공동작업자로 저장 (초대한 사람 = 링크를 만든 OWNER)")
    void accept() {
        givenInvite(LocalDateTime.now().plusDays(1));
        User guest = newUser(GUEST_ID);
        given(entityManager.getReference(User.class, GUEST_ID)).willReturn(guest);
        given(entityManager.getReference(User.class, OWNER_ID)).willReturn(owner);

        InviteAcceptResponse response = inviteService.accept(TOKEN, GUEST_ID);

        ArgumentCaptor<Collaborator> saved = ArgumentCaptor.forClass(Collaborator.class);
        verify(collaboratorRepository).save(saved.capture());
        assertThat(saved.getValue().getPlaylist()).isSameAs(playlist);
        assertThat(saved.getValue().getUser()).isSameAs(guest);
        assertThat(saved.getValue().getInvitedBy()).isSameAs(owner);
        assertThat(response.role()).isEqualTo(PlaylistRole.COLLABORATOR);
        verify(userService).getUserSummary(GUEST_ID);
    }

    @Test
    @DisplayName("수락: OWNER 본인 → 409 ALREADY_COLLABORATOR, 저장 안 함")
    void acceptByOwner() {
        givenInvite(LocalDateTime.now().plusDays(1));

        assertError(() -> inviteService.accept(TOKEN, OWNER_ID), ErrorCode.ALREADY_COLLABORATOR);
        verify(collaboratorRepository, never()).save(any());
    }

    @Test
    @DisplayName("수락: 이미 공동작업자 → 409 ALREADY_COLLABORATOR, 저장 안 함")
    void acceptByCollaborator() {
        givenInvite(LocalDateTime.now().plusDays(1));
        given(collaboratorRepository.existsByPlaylistIdAndUserId(PLAYLIST_ID, GUEST_ID)).willReturn(true);

        assertError(() -> inviteService.accept(TOKEN, GUEST_ID), ErrorCode.ALREADY_COLLABORATOR);
        verify(collaboratorRepository, never()).save(any());
    }


    @Test
    @DisplayName("수락: 동시에 두 번 수락해 저장이 uk_collaborator에 걸림 → 409 ALREADY_COLLABORATOR")
    void acceptDuplicatedAtSameTime() {
        givenInvite(LocalDateTime.now().plusDays(1));
        given(collaboratorRepository.save(any())).willThrow(new DataIntegrityViolationException("uk_collaborator"));

        assertError(() -> inviteService.accept(TOKEN, GUEST_ID), ErrorCode.ALREADY_COLLABORATOR);
    }

    // TOKEN으로 10번 플레이리스트의 초대 링크를 찾고, 검사기가 그 플레이리스트를 주도록 설정한다
    private void givenInvite(LocalDateTime expiresAt) {
        PlaylistInvite invite = PlaylistInvite.create(PLAYLIST_ID, OWNER_ID, TOKEN, expiresAt);
        given(inviteRepository.findByToken(TOKEN)).willReturn(Optional.of(invite));
        given(accessChecker.getActive(PLAYLIST_ID)).willReturn(playlist);
    }

    // OWNER_ID가 만든 비공개 10번 플레이리스트. id는 DB가 채우는 값이라 테스트에서는 직접 넣는다
    private Playlist newPlaylist() {
        Playlist playlist = Playlist.create(owner, "제목", null, false);
        ReflectionTestUtils.setField(playlist, "id", PLAYLIST_ID);
        return playlist;
    }

    private static User newUser(Long id) {
        User user = User.builder().provider(Provider.KAKAO).providerId(String.valueOf(id)).nickname("user" + id).build();
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private void assertError(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(expected);
    }
}