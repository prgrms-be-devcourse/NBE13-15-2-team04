package com.team04.playlist.library.service;

import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.global.response.PageResponse;
import com.team04.playlist.library.dto.LibraryPlaylistAddResponse;
import com.team04.playlist.library.dto.LibraryResponse;
import com.team04.playlist.library.entity.Library;
import com.team04.playlist.library.repository.LibraryPlaylistRepository;
import com.team04.playlist.library.repository.LibraryRepository;
import com.team04.playlist.playlist.dto.PlaylistSummaryResponse;
import com.team04.playlist.playlist.service.PlaylistAccessChecker;
import com.team04.playlist.playlist.service.PlaylistService;
import java.util.List;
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
    private final LibraryPlaylistRepository libraryPlaylistRepository;
    private final PlaylistAccessChecker playlistAccessChecker;
    //담긴 플레이리스트 정보·거르기·페이징 (PlaylistService 는 보관함을 참조하지 않아 순환참조 없음)
    private final PlaylistService playlistService;

    //최초 로그인 시 기본 보관함 1개 생성. 이미 있으면 아무 일도 하지 않는다(멱등, 동시 요청에도 안전)
    //주의: users 에 저장된 userId 로만 호출할 것.
    //INSERT IGNORE 는 MySQL 에서 FK 위반도 무시해 잘못된 id 를 넘겨도 예외 없이 0행으로 끝난다(H2 테스트로는 안 잡힘).
    @Transactional
    public void createDefaultLibrary(Long userId) {
        libraryRepository.insertDefaultIgnore(userId, Library.DEFAULT_NAME);
    }

    //내 보관함 목록. 만든 순서(id 오름차순)로 정렬
    public PageResponse<LibraryResponse> getLibraries(Long userId, int page, int size) {
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.ASC, "id"));
        return PageResponse.from(libraryRepository.findAllByUserId(userId, pageRequest)
                .map(LibraryResponse::from));
    }

    //보관함에 담긴 플레이리스트 조회: 보관함 존재(404) → 보관함 주인(403) → 조회
    //내가 볼 수 있는 것(공개, 또는 비공개여도 내가 주인·편집자)만, 삭제된 것은 제외 → 담기 기준(getViewable)과 같다
    public PageResponse<PlaylistSummaryResponse> getLibraryPlaylists(Long userId, Long libraryId, int page, int size) {
        getOwnedLibrary(libraryId, userId);
        List<Long> playlistIds = libraryPlaylistRepository.findPlaylistIdsByLibraryId(libraryId);
        //주인 검사를 통과했으므로 userId = 보관함 주인
        return playlistService.getVisiblePlaylistsByIds(userId, playlistIds, page, size);
    }

    //내 보관함에 담기(멱등): 보관함 존재(404) → 보관함 주인(403) → 플레이리스트 조회 가능(404/403) → 담기
    @Transactional
    public LibraryPlaylistAddResponse addPlaylist(Long userId, Long libraryId, Long playlistId) {
        getOwnedLibrary(libraryId, userId);
        playlistAccessChecker.getViewable(playlistId, userId);

        //이미 담겨 있으면 0 이 돌아오지만 결과는 같으므로 그대로 200
        libraryPlaylistRepository.insertIgnore(libraryId, playlistId);
        return LibraryPlaylistAddResponse.of(libraryId, playlistId);
    }

    //내 보관함에서 빼기(멱등): 보관함 존재(404) → 보관함 주인(403) → 빼기
    @Transactional
    public void removePlaylist(Long userId, Long libraryId, Long playlistId) {
        getOwnedLibrary(libraryId, userId);
        libraryPlaylistRepository.deleteByLibraryIdAndPlaylistId(libraryId, playlistId);
    }

    //보관함이 없으면 404, 내 보관함이 아니면 403 (주인 판단 규칙은 엔티티에)
    private Library getOwnedLibrary(Long libraryId, Long userId) {
        Library library = libraryRepository.findById(libraryId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LIBRARY_NOT_FOUND));
        library.validateOwner(userId);
        return library;
    }
}
