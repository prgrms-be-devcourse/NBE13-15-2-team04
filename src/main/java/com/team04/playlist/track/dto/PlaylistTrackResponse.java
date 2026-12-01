package com.team04.playlist.track.dto;

import com.team04.playlist.track.entity.PlaylistTrack;
import com.team04.playlist.track.entity.Track;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

// 플레이리스트에 담긴 곡 응답 (곡 추가 응답, 곡 목록 조회에 사용)
public record PlaylistTrackResponse(
        @Schema(description = "우리 DB의 곡 id (삭제·순서 변경 경로에 사용)", example = "15")
        Long trackId,
        @Schema(description = "플레이리스트 안 순번 (1부터)", example = "6")
        int order,
        @Schema(description = "iTunes 곡 id", example = "1234567890")
        Long externalId,
        @Schema(description = "곡 제목", example = "밤편지")
        String title,
        @Schema(description = "가수", example = "아이유")
        String artist,
        @Schema(description = "앨범", example = "Palette")
        String album,
        @Schema(description = "앨범 표지 이미지 주소")
        String imageUrl,
        @Schema(description = "30초 미리듣기 주소")
        String previewUrl,
        @Schema(description = "곡 길이 (밀리초)", example = "253000")
        Integer durationMs,
        @Schema(description = "곡을 추가한 사용자 id", example = "3")
        Long addedBy,
        @Schema(description = "추가한 시각")
        LocalDateTime addedAt
) {

    public static PlaylistTrackResponse from(PlaylistTrack playlistTrack) {
        return of(playlistTrack, playlistTrack.getPosition());
    }

    // 목록에서는 화면에 보일 순번(1, 2, 3 ...)을 따로 넣는다
    public static PlaylistTrackResponse of(PlaylistTrack playlistTrack, int order) {
        Track track = playlistTrack.getTrack();
        return new PlaylistTrackResponse(
                track.getId(),
                order,
                track.getExternalId(),
                track.getTitle(),
                track.getArtist(),
                track.getAlbum(),
                track.getImageUrl(),
                track.getPreviewUrl(),
                track.getDurationMs(),
                playlistTrack.getAddedBy(),
                playlistTrack.getCreatedAt()
        );
    }
}
