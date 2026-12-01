package com.team04.playlist.collaboration.repository;

import com.team04.playlist.collaboration.entity.PlaylistInvite;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlaylistInviteRepository extends JpaRepository<PlaylistInvite, Long> {

    Optional<PlaylistInvite> findByPlaylistId(Long playlistId);

    Optional<PlaylistInvite> findByToken(String token);
}