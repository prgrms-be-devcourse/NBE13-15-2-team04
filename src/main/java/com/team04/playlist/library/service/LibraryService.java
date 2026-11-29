package com.team04.playlist.library.service;

import com.team04.playlist.global.response.PageResponse;
import com.team04.playlist.library.dto.LibraryResponse;
import com.team04.playlist.library.entity.Library;
import com.team04.playlist.library.repository.LibraryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LibraryService {

    //명세 3.1: size 기본 20, 최대 50
    private static final int MAX_PAGE_SIZE = 50;

    private final LibraryRepository libraryRepository;

    //최초 로그인 시 기본 보관함 1개 생성
    @Transactional
    public void createDefaultLibrary(Long userId) {
        if (libraryRepository.existsByUserIdAndIsDefaultTrue(userId)) {
            return;
        }
        libraryRepository.save(Library.createDefault(userId));
    }

    //내 보관함 목록. 만든 순서(id 오름차순)로 정렬
    public PageResponse<LibraryResponse> getLibraries(Long userId, int page, int size) {
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.ASC, "id"));
        return PageResponse.from(libraryRepository.findAllByUserId(userId, pageRequest)
                .map(LibraryResponse::from));
    }
}
