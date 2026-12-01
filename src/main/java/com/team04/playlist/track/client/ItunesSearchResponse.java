package com.team04.playlist.track.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

// iTunes Search API 응답 전체
@JsonIgnoreProperties(ignoreUnknown = true)
public record ItunesSearchResponse(
        int resultCount,
        List<ItunesTrack> results
) {
}
