package com.team04.playlist.playlist.repository;

import com.team04.playlist.playlist.entity.Playlist;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlaylistRepository extends JpaRepository<Playlist, Long> {

    // 삭제되지 않은 플레이리스트만 찾음. 삭제된 것은 없는것으로 취급
    // 응답에 주인 닉네임을 거의 항상 쓰므로 주인(users)을 조인해서 한 번에 가져온다 (닉네임 조회 쿼리가 따로 나가지 않게)
    @EntityGraph(attributePaths = "owner")
    Optional<Playlist> findByIdAndDeletedAtIsNull(Long id);

    // 위와 같지만 행을 잠근다 (SELECT ... FOR UPDATE). 트랜잭션이 끝날 때까지 같은 플레이리스트의 다른 잠금 요청은 대기
    // 곡 추가·삭제·순서 변경이 같은 플레이리스트에서 동시에 일어나 순번이 꼬이는 것을 막는다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Playlist p where p.id = :id and p.deletedAt is null")
    Optional<Playlist> findByIdForUpdate(@Param("id") Long id);

    // 공개 목록 조회. owner 조인으로 닉네임 N+1 방지
    @EntityGraph(attributePaths = "owner")
    Page<Playlist> findByIsPublicTrueAndDeletedAtIsNull(Pageable pageable);

    // 제목 검색. 공개·삭제 안 된 것 중 제목에 pattern이 들어간 것 (대소문자 무시)
    @EntityGraph(attributePaths = "owner")
    @Query(value = "select p from Playlist p where p.isPublic = true and p.deletedAt is null "
            + "and lower(p.title) like :pattern escape '!'",
            countQuery = "select count(p) from Playlist p where p.isPublic = true and p.deletedAt is null "
                    + "and lower(p.title) like :pattern escape '!'")
    Page<Playlist> searchPublicByTitle(@Param("pattern") String pattern, Pageable pageable);

    // 랭킹용. 공개·삭제 안 된 것 중 정렬 기준 상위 100개를 쿼리 한 번에 (List 반환이라 COUNT 쿼리 없음)
    @EntityGraph(attributePaths = "owner")
    List<Playlist> findTop100ByIsPublicTrueAndDeletedAtIsNull(Sort sort);

    @EntityGraph(attributePaths = "owner")
    @Query("select p from Playlist p where p.id in :ids and p.deletedAt is null "
            + "and (p.isPublic = true or p.owner.id = :userId or p.id in :collaboratingIds)")
    Page<Playlist> findVisibleByIds(@Param("ids") Collection<Long> ids, @Param("userId") Long userId,
                                    @Param("collaboratingIds") Collection<Long> collaboratingIds, Pageable pageable);

    // 내가 만든 목록. 비공개 포함, 삭제된 것 제외. owner 조인으로 닉네임 N+1 방지
    @EntityGraph(attributePaths = "owner")
    Page<Playlist> findByOwnerIdAndDeletedAtIsNull(Long ownerId, Pageable pageable);

    @Modifying
    @Query("update Playlist p set p.likeCount = p.likeCount + 1, p.updatedAt = p.updatedAt "
            + "where p.id = :id and p.deletedAt is null")
    void increaseLikeCount(@Param("id") Long id);

    @Modifying
    @Query("update Playlist p set p.likeCount = p.likeCount - 1, p.updatedAt = p.updatedAt "
            + "where p.id = :id and p.likeCount > 0")
    void decreaseLikeCount(@Param("id") Long id);

    @Query("select p.likeCount from Playlist p where p.id = :id and p.deletedAt is null")
    Optional<Integer> findLikeCount(@Param("id") Long id);
}