package com.team04.playlist.track.service;

import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.playlist.service.PlaylistAccessChecker;
import com.team04.playlist.track.client.ItunesClient;
import com.team04.playlist.track.client.ItunesTrack;
import com.team04.playlist.track.dto.PlaylistTrackResponse;
import com.team04.playlist.track.dto.TrackSearchResponse;
import com.team04.playlist.track.entity.PlaylistTrack;
import com.team04.playlist.track.entity.Track;
import com.team04.playlist.track.repository.PlaylistTrackRepository;
import com.team04.playlist.track.repository.TrackRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class TrackService {


    private final ItunesClient itunesClient;
    private final TrackRepository trackRepository;
    private final PlaylistTrackRepository playlistTrackRepository;
    private final PlaylistAccessChecker playlistAccessChecker;
    private final TransactionTemplate transactionTemplate;

    // 검색어로 iTunes 곡 검색, 필수 정보가 없는 곡은 제외 (검색어·limit 검증은 컨트롤러에서)
    public List<TrackSearchResponse> search(String keyword, Integer limit) {
        int size = (limit == null) ? Track.DEFAULT_SEARCH_LIMIT : limit;

        List<ItunesTrack> found = itunesClient.search(keyword.trim(), size).stream()
                .filter(ItunesTrack::hasRequiredFields)
                .toList();

        // US 검색 결과의 id로 KR 스토어를 한 번 더 조회해 한글 제목으로 바꾼다 (KR에 없는 곡은 US 정보 유지, 순서 유지)
        Map<Long, ItunesTrack> korean = itunesClient.lookupKorean(found.stream().map(ItunesTrack::trackId).toList());
        return found.stream()
                .map(track -> korean.getOrDefault(track.trackId(), track))
                .map(TrackSearchResponse::from)
                .toList();
    }

    // 플레이리스트 맨 뒤에 곡 추가 (편집 권한: OWNER, COLLABORATOR)
    // iTunes 호출은 DB 트랜잭션 밖에서 하고, 저장만 짧은 트랜잭션으로 처리한다.
    // 권한은 iTunes 호출 전에 한 번 빠르게 확인하고, 저장 트랜잭션에서 잠금과 함께 다시 확인한다.
    public PlaylistTrackResponse addTrack(Long playlistId, Long userId, Long externalId) {
        playlistAccessChecker.getEditable(playlistId, userId);
        Track track = findOrSaveTrack(externalId);

        try {
            return transactionTemplate.execute(status -> appendTrack(playlistId, track, userId));
        } catch (DataIntegrityViolationException e) {
            // 확인과 저장 사이에 다른 사람이 같은 곡을 먼저 담으면 (playlist_id, track_id) 유니크 제약에 걸린다
            if (playlistTrackRepository.existsByPlaylistIdAndTrackId(playlistId, track.getId())) {
                throw new BusinessException(ErrorCode.TRACK_ALREADY_IN_PLAYLIST);
            }
            throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
        }
    }

    // 트랜잭션 안에서 실행: 플레이리스트 잠금 → 중복 확인 → 마지막 순번 + 1로 저장
    // 잠금 덕분에 같은 플레이리스트의 동시 추가가 줄을 서므로 MAX + 1이 겹치지 않는다
    private PlaylistTrackResponse appendTrack(Long playlistId, Track track, Long userId) {
        playlistAccessChecker.getEditableWithLock(playlistId, userId);
        if (playlistTrackRepository.existsByPlaylistIdAndTrackId(playlistId, track.getId())) {
            throw new BusinessException(ErrorCode.TRACK_ALREADY_IN_PLAYLIST);
        }

        int position = playlistTrackRepository.findMaxPosition(playlistId) + 1;
        PlaylistTrack saved = playlistTrackRepository.saveAndFlush(
                PlaylistTrack.create(playlistId, track, position, userId));
        return PlaylistTrackResponse.from(saved);
    }

    // 플레이리스트에서 곡 제거 후 뒤 곡들의 순번을 한 칸씩 당김 (편집 권한: OWNER, COLLABORATOR)
    // 플레이리스트를 잠근 뒤 처리해 동시 삭제·추가와 순번이 꼬이지 않게 한다
    @Transactional
    public void removeTrack(Long playlistId, Long userId, Long trackId) {
        playlistAccessChecker.getEditableWithLock(playlistId, userId);

        PlaylistTrack playlistTrack = playlistTrackRepository.findByPlaylistIdAndTrackId(playlistId, trackId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TRACK_NOT_IN_PLAYLIST));
        int removedPosition = playlistTrack.getPosition();

        playlistTrackRepository.delete(playlistTrack);
        playlistTrackRepository.flush();
        playlistTrackRepository.shiftPositionsAfter(playlistId, removedPosition);
    }

    // 곡을 목표 순번으로 옮기고, 전체 순번을 1부터 다시 매긴다 (편집 권한: OWNER, COLLABORATOR)
    // 동시 추가로 같은 순번이 겹쳐 있었다면 여기서 함께 정리된다. 바뀐 곡만 변경 감지로 update된다.
    // 플레이리스트를 잠근 뒤 목록을 읽어, 두 사람이 동시에 옮겨도 한 사람씩 차례로 반영된다
    @Transactional
    public List<PlaylistTrackResponse> moveTrack(Long playlistId, Long userId, Long trackId, int newPosition) {
        playlistAccessChecker.getEditableWithLock(playlistId, userId);

        List<PlaylistTrack> tracks = new ArrayList<>(
                playlistTrackRepository.findAllByPlaylistIdOrderByPositionAscIdAsc(playlistId));
        PlaylistTrack target = tracks.stream()
                .filter(pt -> pt.getTrack().getId().equals(trackId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.TRACK_NOT_IN_PLAYLIST));
        if (newPosition < PlaylistTrack.FIRST_POSITION || newPosition > tracks.size()) {
            throw new BusinessException(ErrorCode.INVALID_POSITION);
        }

        tracks.remove(target);
        tracks.add(newPosition - 1, target);
        for (int i = 0; i < tracks.size(); i++) {
            tracks.get(i).moveTo(i + 1);
        }
        return tracks.stream().map(PlaylistTrackResponse::from).toList();
    }

    // 플레이리스트의 곡 목록을 순서대로 조회 (플레이리스트 상세 조회에서 사용)
    // 조회 권한 확인은 호출하는 쪽(플레이리스트 도메인)에서 한다
    @Transactional(readOnly = true)
    public List<PlaylistTrackResponse> getPlaylistTracks(Long playlistId) {
        List<PlaylistTrack> tracks = playlistTrackRepository.findAllByPlaylistIdOrderByPositionAscIdAsc(playlistId);
        return IntStream.range(0, tracks.size())
                .mapToObj(i -> PlaylistTrackResponse.of(tracks.get(i), i + 1))
                .toList();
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
