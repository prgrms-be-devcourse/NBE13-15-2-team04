package com.team04.playlist.track.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// iTunes Search API 응답의 곡 한 건 (필요한 필드만 받음)
@JsonIgnoreProperties(ignoreUnknown = true)
public record ItunesTrack(
        Long trackId,
        String trackName,
        String artistName,
        String collectionName,
        String artworkUrl100,
        String previewUrl,
        Integer trackTimeMillis
) {

    // 우리 서비스에 저장할 수 있는 곡인지 (id, 제목, 가수가 있어야 함)
    public boolean hasRequiredFields() {
        return trackId != null
                && trackName != null && !trackName.isBlank()
                && artistName != null && !artistName.isBlank();
    }
}
