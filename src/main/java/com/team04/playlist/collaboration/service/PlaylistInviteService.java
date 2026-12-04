package com.team04.playlist.collaboration.service;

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
import com.team04.playlist.playlist.service.PlaylistAccessChecker;
import com.team04.playlist.user.service.UserService;
import com.team04.playlist.user.entity.User;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlaylistInviteService {

    // 링크 만료 기간은 1일
    private static final Duration INVITE_VALID_DURATION = Duration.ofDays(1);

    private final PlaylistInviteRepository inviteRepository;
    private final PlaylistAccessChecker accessChecker;
    private final InviteTokenGenerator tokenGenerator;
    private final CollaboratorRepository collaboratorRepository;
    private final UserService userService;
    private final EntityManager entityManager;

    // 초대 링크 생성. 이미 있으면 새 토큰으로 재발급해서 이전 링크는 사용불가
    @Transactional
    public InviteResponse createInvite(Long playlistId, Long userId) {
        // 플레이리스트 행을 잠가서, 같은 플레이리스트의 링크 생성이 동시에 와도 하나씩 처리한다
        // (안 잠그면 둘 다 "링크 없음"을 보고 저장하다 uk_invite_playlist에 걸려 500)
        accessChecker.getOwnedWithLock(playlistId, userId);
        String token = tokenGenerator.generate();
        LocalDateTime expiresAt = LocalDateTime.now().plus(INVITE_VALID_DURATION);

        PlaylistInvite invite = inviteRepository.findByPlaylistId(playlistId)
                .map(existing -> {
                    existing.reissue(userId, token, expiresAt);
                    return existing;
                })
                .orElseGet(() -> inviteRepository.save(PlaylistInvite.create(playlistId, userId, token, expiresAt)));
        return InviteResponse.from(invite);
    }

    // 초대 정보 조회. 토큰을 가진 것이 곧 초대받았다는 뜻이라 비공개 검사는 하지 않는다
    public InviteInfoResponse getInviteInfo(String token, Long userId) {
        requireLogin(userId);
        PlaylistInvite invite = findUsableInvite(token);
        // 플레이리스트 도메인 Service로 읽는다. 삭제됐으면 404
        Playlist playlist = accessChecker.getActive(invite.getPlaylistId());
        return InviteInfoResponse.of(invite, playlist);
    }

    // 초대 수락. 수락한 사람이 이 플레이리스트의 Collaborator가 된다
    @Transactional
    public InviteAcceptResponse accept(String token, Long userId) {
        requireLogin(userId);
        PlaylistInvite invite = findUsableInvite(token);
        Playlist playlist = accessChecker.getActive(invite.getPlaylistId());

        // 이미 Owner이거나 Collaborator면 -> 409
        if (playlist.isOwnedBy(userId)
                || collaboratorRepository.existsByPlaylistIdAndUserId(playlist.getId(), userId)) {
            throw new BusinessException(ErrorCode.ALREADY_COLLABORATOR);
        }

        // 있는지 확인, 없으면 -> 404 USER_NOT_FOUND
        userService.getUserSummary(userId);
        User user = entityManager.getReference(User.class, userId);
        User inviter = entityManager.getReference(User.class, invite.getCreatedBy());
        try {
            collaboratorRepository.save(Collaborator.create(playlist, user, inviter));
        } catch (DataIntegrityViolationException e) {
            // 같은 사람이 동시에 두 번 수락하면 둘 다 위 확인을 통과하고, 늦은 쪽 저장이 uk_collaborator에 걸린다 -> 409
            throw new BusinessException(ErrorCode.ALREADY_COLLABORATOR);
        }
        return InviteAcceptResponse.of(playlist.getId(), userId);
    }

    private void requireLogin(Long userId) {
        if (userId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
    }

    // 토큰으로 찾고, 만료됐으면 막는다
    private PlaylistInvite findUsableInvite(String token) {
        PlaylistInvite invite = inviteRepository.findByToken(token)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVITE_NOT_FOUND));
        if (invite.isExpired(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.INVITE_EXPIRED);
        }
        return invite;
    }
}