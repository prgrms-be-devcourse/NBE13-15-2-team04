package com.team04.playlist.track.repository;

import com.team04.playlist.track.entity.PlaylistTrack;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PlaylistTrackRepository extends JpaRepository<PlaylistTrack, Long> {

    // 같은 곡이 이미 담겼는지 확인
    boolean existsByPlaylistIdAndTrackId(Long playlistId, Long trackId);

    // 플레이리스트에 담긴 특정 곡 조회 (삭제, 순서 변경)
    Optional<PlaylistTrack> findByPlaylistIdAndTrackId(Long playlistId, Long trackId);

    // 플레이리스트의 곡 목록을 순서대로 조회 (곡 정보까지 한 번에 가져옴)
    // 동시에 추가되어 순번이 같으면 먼저 담긴 곡(id가 작은 곡)이 앞에 온다
    @EntityGraph(attributePaths = "track")
    List<PlaylistTrack> findAllByPlaylistIdOrderByPositionAscIdAsc(Long playlistId);

    // 플레이리스트의 마지막 순번 (곡이 없으면 0)
    @Query("select coalesce(max(pt.position), 0) from PlaylistTrack pt where pt.playlistId = :playlistId")
    int findMaxPosition(@Param("playlistId") Long playlistId);

    // 지운 곡 뒤의 곡들을 한 칸씩 앞으로 당김
    @Modifying(clearAutomatically = true)
    @Query("update PlaylistTrack pt set pt.position = pt.position - 1 "
            + "where pt.playlistId = :playlistId and pt.position > :position")
    int shiftPositionsAfter(@Param("playlistId") Long playlistId, @Param("position") int position);
}
