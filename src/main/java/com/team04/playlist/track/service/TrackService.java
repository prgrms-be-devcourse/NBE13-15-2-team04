package com.team04.playlist.track.service;

import com.team04.playlist.track.client.ItunesClient;
import com.team04.playlist.track.client.ItunesTrack;
import com.team04.playlist.track.dto.TrackSearchResponse;
import com.team04.playlist.track.entity.Track;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TrackService {

    private final ItunesClient itunesClient;

    // 검색어로 iTunes 곡 검색, 필수 정보가 없는 곡은 제외 (검색어·limit 검증은 컨트롤러에서)
    public List<TrackSearchResponse> search(String keyword, Integer limit) {
        int size = (limit == null) ? Track.DEFAULT_SEARCH_LIMIT : limit;

        return itunesClient.search(keyword.trim(), size).stream()
                .filter(ItunesTrack::hasRequiredFields)
                .map(TrackSearchResponse::from)
                .toList();
    }
}
