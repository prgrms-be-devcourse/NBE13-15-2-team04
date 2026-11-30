package com.team04.playlist.track.service;

import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.playlist.service.PlaylistAccessChecker;
import com.team04.playlist.track.client.ItunesClient;
import com.team04.playlist.track.client.ItunesTrack;
import com.team04.playlist.track.dto.TrackAddResponse;
import com.team04.playlist.track.dto.TrackSearchResponse;
import com.team04.playlist.track.entity.PlaylistTrack;
import com.team04.playlist.track.entity.Track;
import com.team04.playlist.track.repository.PlaylistTrackRepository;
import com.team04.playlist.track.repository.TrackRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TrackService {

    private final ItunesClient itunesClient;
    private final TrackRepository trackRepository;
    private final PlaylistTrackRepository playlistTrackRepository;
    private final PlaylistAccessChecker playlistAccessChecker;
    private final TrackPositionGenerator positionGenerator;

    // 검색어로 iTunes 곡 검색, 필수 정보가 없는 곡은 제외 (검색어·limit 검증은 컨트롤러에서)
    public List<TrackSearchResponse> search(String keyword, Integer limit) {
        int size = (limit == null) ? Track.DEFAULT_SEARCH_LIMIT : limit;

        return itunesClient.search(keyword.trim(), size).stream()
                .filter(ItunesTrack::hasRequiredFields)
                .map(TrackSearchResponse::from)
                .toList();
    }

    // 플레이리스트 맨 뒤에 곡 추가 (편집 권한: OWNER, COLLABORATOR)
    @Transactional
    public TrackAddResponse addTrack(Long playlistId, Long userId, Long externalId) {
        playlistAccessChecker.getEditable(playlistId, userId);

        Track track = findOrSaveTrack(externalId);
        if (playlistTrackRepository.existsByPlaylistIdAndTrackId(playlistId, track.getId())) {
            throw new BusinessException(ErrorCode.TRACK_ALREADY_IN_PLAYLIST);
        }

        String lastPosition = playlistTrackRepository.findTopByPlaylistIdOrderByPositionDesc(playlistId)
                .map(PlaylistTrack::getPosition)
                .orElse(null);
        PlaylistTrack playlistTrack = PlaylistTrack.create(
                playlistId, track, positionGenerator.after(lastPosition), userId);

        PlaylistTrack saved = saveOrConflict(playlistTrack);
        long order = playlistTrackRepository.countByPlaylistId(playlistId);
        return TrackAddResponse.of(saved, order);
    }

    // 이미 저장된 곡이면 재사용, 없으면 iTunes에서 조회해 저장
    private Track findOrSaveTrack(Long externalId) {
        return trackRepository.findByExternalId(externalId)
                .orElseGet(() -> {
                    ItunesTrack found = itunesClient.lookup(externalId)
                            .orElseThrow(() -> new BusinessException(ErrorCode.TRACK_NOT_FOUND));
                    return trackRepository.save(Track.create(
                            found.trackId(),
                            found.trackName(),
                            found.artistName(),
                            found.collectionName(),
                            found.artworkUrl100(),
                            found.previewUrl(),
                            found.trackTimeMillis()
                    ));
                });
    }

    // 동시에 같은 자리로 추가되면 유니크 제약(같은 곡, 같은 정렬 키)에 걸림 → 409
    private PlaylistTrack saveOrConflict(PlaylistTrack playlistTrack) {
        try {
            return playlistTrackRepository.saveAndFlush(playlistTrack);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
        }
    }
}
