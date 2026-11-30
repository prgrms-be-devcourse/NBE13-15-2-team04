package com.team04.playlist.collaboration.service;

import com.team04.playlist.collaboration.dto.InviteResponse;
import com.team04.playlist.collaboration.entity.PlaylistInvite;
import com.team04.playlist.collaboration.repository.PlaylistInviteRepository;
import com.team04.playlist.playlist.service.PlaylistAccessChecker;
import java.time.Duration;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlaylistInviteService {

    // 링크 만료 기간 1일
    private static final Duration INVITE_VALID_DURATION = Duration.ofDays(1);

    private final PlaylistInviteRepository inviteRepository;
    private final PlaylistAccessChecker accessChecker;
    private final InviteTokenGenerator tokenGenerator;

    // 초대 링크 생성. 이미 있으면 새 토큰으로 재발급해서 이전 링크는 못 쓰게 함
    @Transactional
    public InviteResponse createInvite(Long playlistId, Long userId) {
        accessChecker.getOwned(playlistId, userId);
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
}