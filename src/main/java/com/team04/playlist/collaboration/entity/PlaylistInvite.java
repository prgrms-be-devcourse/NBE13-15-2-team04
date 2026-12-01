package com.team04.playlist.collaboration.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "playlist_invite")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlaylistInvite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "playlist_id", nullable = false, unique = true)
    private Long playlistId;

    @Column(nullable = false, unique = true, columnDefinition = "VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin")
    private String token;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static PlaylistInvite create(Long playlistId, Long createdBy, String token, LocalDateTime expiresAt) {
        PlaylistInvite invite = new PlaylistInvite();
        invite.playlistId = playlistId;
        invite.createdBy = createdBy;
        invite.token = token;
        invite.expiresAt = expiresAt;
        return invite;
    }

    public void reissue(Long createdBy, String token, LocalDateTime expiresAt) {
        this.createdBy = createdBy;
        this.token = token;
        this.expiresAt = expiresAt;
    }

    public boolean isExpired(LocalDateTime now) {
        return !now.isBefore(expiresAt);
    }
}