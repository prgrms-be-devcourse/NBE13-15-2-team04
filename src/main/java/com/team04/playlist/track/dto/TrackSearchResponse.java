package com.team04.playlist.track.dto;

import com.team04.playlist.track.client.ItunesTrack;
import io.swagger.v3.oas.annotations.media.Schema;

// 곡 검색 결과 한 건
public record TrackSearchResponse(
        @Schema(description = "iTunes 곡 id (곡 추가 시 사용)", example = "1234567890")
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
        Integer durationMs
) {

    public static TrackSearchResponse from(ItunesTrack track) {
        return new TrackSearchResponse(
                track.trackId(),
                track.trackName(),
                track.artistName(),
                track.collectionName(),
                track.artworkUrl100(),
                track.previewUrl(),
                track.trackTimeMillis()
        );
    }
}
