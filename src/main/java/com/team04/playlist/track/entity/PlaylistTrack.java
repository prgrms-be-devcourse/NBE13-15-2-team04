package com.team04.playlist.track.entity;

import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        uniqueConstraints = @UniqueConstraint(name = "uk_playlist_track", columnNames = {"playlist_id", "track_id"}),
        indexes = @Index(name = "idx_playlist_position", columnList = "playlist_id, position")
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlaylistTrack {

    // 플레이리스트의 첫 곡 순번 (순번은 1부터 시작)
    public static final int FIRST_POSITION = 1;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 플레이리스트 id
    @Column(nullable = false)
    private Long playlistId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "track_id", nullable = false)
    private Track track;

    // 곡 순번 (1, 2, 3 ...)
    @Column(nullable = false)
    private int position;

    // 곡을 추가한 사용자 id
    @Column(nullable = false)
    private Long addedBy;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private PlaylistTrack(Long playlistId, Track track, int position, Long addedBy) {
        this.playlistId = playlistId;
        this.track = track;
        this.position = position;
        this.addedBy = addedBy;
    }

    // 필수 값을 검증하고 플레이리스트에 담긴 곡을 생성
    public static PlaylistTrack create(Long playlistId, Track track, int position, Long addedBy) {
        if (playlistId == null || track == null || addedBy == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "플레이리스트, 곡, 추가한 사용자는 필수입니다.");
        }
        validatePosition(position);
        return new PlaylistTrack(playlistId, track, position, addedBy);
    }

    // 순번을 바꿔 순서를 옮김
    public void moveTo(int newPosition) {
        validatePosition(newPosition);
        this.position = newPosition;
    }

    private static void validatePosition(int position) {
        if (position < FIRST_POSITION) {
            throw new BusinessException(ErrorCode.INVALID_POSITION);
        }
    }
}
