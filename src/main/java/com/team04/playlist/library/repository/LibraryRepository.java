package com.team04.playlist.library.repository;

import com.team04.playlist.library.entity.Library;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LibraryRepository extends JpaRepository<Library,Long> {

    //totalElements, hasNext 필요하니 Page로 받는다
    Page<Library> findAllByUserId(Long userId, Pageable pageable);

    //기본 보관함을 이미 가지고 있는지 (중복 생성 방지)
    boolean existsByUserIdAndIsDefaultTrue(Long userId);
}
