package com.team04.playlist.collaboration.repository;

import com.team04.playlist.collaboration.entity.Collaborator;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CollaboratorRepository extends JpaRepository<Collaborator, Long> {

    boolean existsByPlaylistIdAndUserId(Long playlistId, Long userId);

    @Query("select c.playlist.id from Collaborator c where c.user.id = :userId and c.playlist.id in :playlistIds")
    List<Long> findPlaylistIdsByUserIdAndPlaylistIdIn(@Param("userId") Long userId,
                                                      @Param("playlistIds") Collection<Long> playlistIds);

    // Collaborator 목록. 들어온 순서대로, user 조인으로 닉네임 N+1 방지
    @EntityGraph(attributePaths = "user")
    List<Collaborator> findAllByPlaylistIdOrderByIdAsc(Long playlistId);

    // 작업 권한 없애기, 나가기. 지운 행 수를 돌려줌
    @Modifying
    @Query("delete from Collaborator c where c.playlist.id = :playlistId and c.user.id = :userId")
    int deleteByPlaylistIdAndUserId(@Param("playlistId") Long playlistId, @Param("userId") Long userId);
}
    @Query("select c.playlist.id from Collaborator c where c.user.id = :userId")
    List<Long> findPlaylistIdsByUserId(@Param("userId") Long userId);
}
