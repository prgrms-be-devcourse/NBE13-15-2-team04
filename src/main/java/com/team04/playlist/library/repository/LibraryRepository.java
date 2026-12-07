package com.team04.playlist.library.repository;

import com.team04.playlist.library.entity.Library;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LibraryRepository extends JpaRepository<Library,Long> {

    //totalElements, hasNext 필요하니 Page로 받는다
    Page<Library> findAllByUserId(Long userId, Pageable pageable);

    //기본 보관함을 이미 가지고 있는지 (중복 생성 방지)
    boolean existsByUserIdAndIsDefaultTrue(Long userId);

    //기본 보관함 생성(멱등). 유니크(user_id, name) 중복이면 예외 없이 무시 → 동시에 여러 번 요청해도 1개만 생기고 모두 성공
    //확인(exists) → 저장(save) 사이 틈에 다른 요청이 끼어드는 경쟁 조건을 DB 명령 한 번으로 없앤다
    @Modifying
    @Query(value = "INSERT IGNORE INTO library (user_id, name, is_default) VALUES (:userId, :name, TRUE)",
            nativeQuery = true)
    int insertDefaultIgnore(@Param("userId") Long userId, @Param("name") String name);
}
