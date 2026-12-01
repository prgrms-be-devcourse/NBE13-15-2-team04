package com.team04.playlist.collaboration.repository;

import com.team04.playlist.collaboration.entity.Collaborator;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CollaboratorRepository extends JpaRepository<Collaborator, Long> {

    boolean existsByPlaylistIdAndUserId(Long playlistId, Long userId);

    @Query("select c.playlist.id from Collaborator c where c.user.id = :userId and c.playlist.id in :playlistIds")
    List<Long> findPlaylistIdsByUserIdAndPlaylistIdIn(@Param("userId") Long userId,
                                                      @Param("playlistIds") Collection<Long> playlistIds);

    @Query("select c.playlist.id from Collaborator c where c.user.id = :userId")
    List<Long> findPlaylistIdsByUserId(@Param("userId") Long userId);
}
