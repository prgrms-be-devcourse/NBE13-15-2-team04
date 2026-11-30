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
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TrackService {

    // 정렬 키 충돌 시 곡 추가를 다시 시도하는 최대 횟수
    private static final int MAX_ADD_ATTEMPTS = 3;

    private final ItunesClient itunesClient;
    private final TrackRepository trackRepository;
    private final PlaylistTrackRepository playlistTrackRepository;
    private final PlaylistAccessChecker playlistAccessChecker;
    private final TrackPositionGenerator positionGenerator;
    private final TransactionTemplate transactionTemplate;

    // 검색어로 iTunes 곡 검색, 필수 정보가 없는 곡은 제외 (검색어·limit 검증은 컨트롤러에서)
    public List<TrackSearchResponse> search(String keyword, Integer limit) {
        int size = (limit == null) ? Track.DEFAULT_SEARCH_LIMIT : limit;

        return itunesClient.search(keyword.trim(), size).stream()
                .filter(ItunesTrack::hasRequiredFields)
                .map(TrackSearchResponse::from)
                .toList();
    }

    // 플레이리스트 맨 뒤에 곡 추가 (편집 권한: OWNER, COLLABORATOR)
    // iTunes 호출은 DB 트랜잭션 밖에서 하고, 저장만 짧은 트랜잭션으로 처리한다.
    public TrackAddResponse addTrack(Long playlistId, Long userId, Long externalId) {
        playlistAccessChecker.getEditable(playlistId, userId);
        Track track = findOrSaveTrack(externalId);

        // 동시에 같은 자리로 추가되면 정렬 키 유니크 제약에 걸린다 → 마지막 키를 다시 읽어 재시도
        for (int attempt = 1; attempt <= MAX_ADD_ATTEMPTS; attempt++) {
            try {
                return transactionTemplate.execute(status -> appendTrack(playlistId, track, userId));
            } catch (DataIntegrityViolationException e) {
                // 같은 곡이 먼저 담겨서 걸린 것이면 재시도하지 않는다
                if (playlistTrackRepository.existsByPlaylistIdAndTrackId(playlistId, track.getId())) {
                    throw new BusinessException(ErrorCode.TRACK_ALREADY_IN_PLAYLIST);
                }
            }
        }
        throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
    }

    // 트랜잭션 안에서 실행: 중복 확인 → 맨 뒤 정렬 키 계산 → 저장
    private TrackAddResponse appendTrack(Long playlistId, Track track, Long userId) {
        if (playlistTrackRepository.existsByPlaylistIdAndTrackId(playlistId, track.getId())) {
            throw new BusinessException(ErrorCode.TRACK_ALREADY_IN_PLAYLIST);
        }

        String lastPosition = playlistTrackRepository.findTopByPlaylistIdOrderByPositionDesc(playlistId)
                .map(PlaylistTrack::getPosition)
                .orElse(null);
        PlaylistTrack saved = playlistTrackRepository.saveAndFlush(PlaylistTrack.create(
                playlistId, track, positionGenerator.after(lastPosition), userId));

        long order = playlistTrackRepository.countByPlaylistId(playlistId);
        return TrackAddResponse.of(saved, order);
    }

    // 이미 저장된 곡이면 재사용, 없으면 iTunes에서 조회해 저장
    private Track findOrSaveTrack(Long externalId) {
        return trackRepository.findByExternalId(externalId)
                .orElseGet(() -> saveNewTrack(externalId));
    }

    private Track saveNewTrack(Long externalId) {
        ItunesTrack found = itunesClient.lookup(externalId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TRACK_NOT_FOUND));
        try {
            return trackRepository.save(Track.create(
                    found.trackId(),
                    found.trackName(),
                    found.artistName(),
                    found.collectionName(),
                    found.artworkUrl100(),
                    found.previewUrl(),
                    found.trackTimeMillis()
            ));
        } catch (DataIntegrityViolationException e) {
            // 다른 사람이 같은 곡을 먼저 저장했으면 그 곡을 사용한다
            return trackRepository.findByExternalId(externalId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.CONCURRENT_MODIFICATION));
        }
    }
}
