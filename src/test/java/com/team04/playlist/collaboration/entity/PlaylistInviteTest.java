package com.team04.playlist.collaboration.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PlaylistInviteTest {

    private static final Long PLAYLIST_ID = 10L;
    private static final Long OWNER_ID = 1L;
    private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2026, 12, 7, 10, 0);

    @Test
    @DisplayName("생성: 플레이리스트 id, 만든 사람, 토큰, 만료 시각 저장")
    void create() {
        PlaylistInvite invite = PlaylistInvite.create(PLAYLIST_ID, OWNER_ID, "token-1", EXPIRES_AT);

        assertThat(invite.getPlaylistId()).isEqualTo(PLAYLIST_ID);
        assertThat(invite.getCreatedBy()).isEqualTo(OWNER_ID);
        assertThat(invite.getToken()).isEqualTo("token-1");
        assertThat(invite.getExpiresAt()).isEqualTo(EXPIRES_AT);
    }

    @Test
    @DisplayName("재발급: 토큰과 만료 시각이 새 값으로 바뀜")
    void reissue() {
        PlaylistInvite invite = PlaylistInvite.create(PLAYLIST_ID, OWNER_ID, "token-1", EXPIRES_AT);

        invite.reissue(OWNER_ID, "token-2", EXPIRES_AT.plusDays(1));

        assertThat(invite.getToken()).isEqualTo("token-2");
        assertThat(invite.getExpiresAt()).isEqualTo(EXPIRES_AT.plusDays(1));
    }

    @Test
    @DisplayName("만료 여부: 만료 시각 전 false, 같거나 지나면 true")
    void isExpired() {
        PlaylistInvite invite = PlaylistInvite.create(PLAYLIST_ID, OWNER_ID, "token-1", EXPIRES_AT);

        assertThat(invite.isExpired(EXPIRES_AT.minusSeconds(1))).isFalse();
        assertThat(invite.isExpired(EXPIRES_AT)).isTrue();
        assertThat(invite.isExpired(EXPIRES_AT.plusSeconds(1))).isTrue();
    }
}