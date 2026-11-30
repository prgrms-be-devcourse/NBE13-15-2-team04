package com.team04.playlist.library.repository;

import com.team04.playlist.library.entity.LibraryPlaylist;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LibraryPlaylistRepository extends JpaRepository<LibraryPlaylist,Long> {

    public boolean existsByLibraryIdAndPlaylistId(Long libraryId, Long playlistId);

    //totalElements, hasNext 필요하니 Page로 받는다
    Page<LibraryPlaylist> findAllByLibraryId(Long libraryId, Pageable pageable);

    long deleteByLibraryIdAndPlaylistId(Long libraryId, Long playlistId);

    //보관함에 담긴 플레이리스트 id 목록 (거르기·페이징은 playlist 쪽에서 한 번에 처리)
    @Query("SELECT lp.playlistId FROM LibraryPlaylist lp WHERE lp.library.id = :libraryId")
    List<Long> findPlaylistIdsByLibraryId(@Param("libraryId") Long libraryId);

    //내 보관함에 담기(멱등). 유니크(library_id, playlist_id) 중복이면 예외 없이 무시 → 동시에 두 번 눌러도 안전
    @Modifying
    @Query(value = "INSERT IGNORE INTO library_playlist (library_id, playlist_id) VALUES (:libraryId, :playlistId)",
            nativeQuery = true)
    int insertIgnore(@Param("libraryId") Long libraryId, @Param("playlistId") Long playlistId);
}
