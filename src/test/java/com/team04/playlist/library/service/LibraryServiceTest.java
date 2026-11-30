package com.team04.playlist.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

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
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class LibraryServiceTest {

    private static final Long USER_ID = 7L;
    private static final Long OTHER_USER_ID = 8L;
    private static final Long LIBRARY_ID = 1L;
    private static final Long PLAYLIST_ID = 10L;

    @Mock
    private LibraryRepository libraryRepository;

    @Mock
    private LibraryPlaylistRepository libraryPlaylistRepository;

    @Mock
    private PlaylistAccessChecker playlistAccessChecker;

    @Mock
    private PlaylistService playlistService;

    @InjectMocks
    private LibraryService libraryService;

    @Nested
    @DisplayName("기본 보관함 생성")
    class CreateDefault {

        @Test
        @DisplayName("기본 보관함이 없으면 1개 저장한다")
        void create() {
            given(libraryRepository.existsByUserIdAndIsDefaultTrue(USER_ID)).willReturn(false);

            libraryService.createDefaultLibrary(USER_ID);

            ArgumentCaptor<Library> captor = ArgumentCaptor.forClass(Library.class);
            verify(libraryRepository).save(captor.capture());
            assertThat(captor.getValue().getUserId()).isEqualTo(USER_ID);
            assertThat(captor.getValue().isDefault()).isTrue();
        }

        @Test
        @DisplayName("이미 있으면 저장하지 않는다 (중복 생성 방지)")
        void alreadyExists() {
            given(libraryRepository.existsByUserIdAndIsDefaultTrue(USER_ID)).willReturn(true);

            libraryService.createDefaultLibrary(USER_ID);

            verify(libraryRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("내 보관함 목록")
    class GetLibraries {

        @Test
        @DisplayName("내 보관함을 id 오름차순 페이지로 응답한다")
        void getLibraries() {
            Library library = library(LIBRARY_ID, USER_ID);
            given(libraryRepository.findAllByUserId(any(), any()))
                    .willAnswer(inv -> new PageImpl<>(List.of(library), inv.getArgument(1), 1));

            PageResponse<LibraryResponse> response = libraryService.getLibraries(USER_ID, 0, 20);

            assertThat(response.content()).containsExactly(LibraryResponse.from(library));
            assertThat(response.totalElements()).isEqualTo(1);
            assertThat(response.hasNext()).isFalse();
            assertThat(capturePageable().getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "id"));
        }

        @Test
        @DisplayName("page 가 음수면 0, size 는 1~50 으로 보정한다 (명세 3.1)")
        void clampPaging() {
            given(libraryRepository.findAllByUserId(any(), any()))
                    .willAnswer(inv -> new PageImpl<>(List.of(), inv.getArgument(1), 0));

            libraryService.getLibraries(USER_ID, -1, 100);
            Pageable tooBig = capturePageable();
            assertThat(tooBig.getPageNumber()).isZero();
            assertThat(tooBig.getPageSize()).isEqualTo(50);
        }

        @Test
        @DisplayName("size 가 0 이하면 1 로 보정한다")
        void clampMinSize() {
            given(libraryRepository.findAllByUserId(any(), any()))
                    .willAnswer(inv -> new PageImpl<>(List.of(), inv.getArgument(1), 0));

            libraryService.getLibraries(USER_ID, 0, 0);

            assertThat(capturePageable().getPageSize()).isEqualTo(1);
        }

        private Pageable capturePageable() {
            ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
            verify(libraryRepository).findAllByUserId(org.mockito.ArgumentMatchers.eq(USER_ID), captor.capture());
            return captor.getValue();
        }
    }

    @Nested
    @DisplayName("보관함에 담긴 플레이리스트 조회")
    class GetLibraryPlaylists {

        @Test
        @DisplayName("담긴 id 목록을 넘겨 playlist 쪽 결과(볼 수 있는 것만)를 그대로 응답한다")
        void getLibraryPlaylists() {
            List<Long> ids = List.of(10L, 11L);
            PageResponse<PlaylistSummaryResponse> expected = new PageResponse<>(List.of(), 0, 20, 0, false);
            given(libraryRepository.findById(LIBRARY_ID)).willReturn(Optional.of(library(LIBRARY_ID, USER_ID)));
            given(libraryPlaylistRepository.findPlaylistIdsByLibraryId(LIBRARY_ID)).willReturn(ids);
            given(playlistService.getVisiblePlaylistsByIds(USER_ID, ids, 0, 20)).willReturn(expected);

            PageResponse<PlaylistSummaryResponse> response = libraryService.getLibraryPlaylists(USER_ID, LIBRARY_ID, 0, 20);

            assertThat(response).isSameAs(expected);
        }

        @Test
        @DisplayName("보관함이 없으면 404 LIBRARY_NOT_FOUND")
        void notFound() {
            given(libraryRepository.findById(LIBRARY_ID)).willReturn(Optional.empty());

            assertErrorCode(() -> libraryService.getLibraryPlaylists(USER_ID, LIBRARY_ID, 0, 20),
                    ErrorCode.LIBRARY_NOT_FOUND);
            verify(playlistService, never()).getVisiblePlaylistsByIds(anyLong(), anyList(), anyInt(), anyInt());
        }

        @Test
        @DisplayName("남의 보관함이면 403 NOT_LIBRARY_OWNER, 플레이리스트 조회 안 함")
        void notOwner() {
            given(libraryRepository.findById(LIBRARY_ID)).willReturn(Optional.of(library(LIBRARY_ID, OTHER_USER_ID)));

            assertErrorCode(() -> libraryService.getLibraryPlaylists(USER_ID, LIBRARY_ID, 0, 20),
                    ErrorCode.NOT_LIBRARY_OWNER);
            verify(libraryPlaylistRepository, never()).findPlaylistIdsByLibraryId(anyLong());
            verify(playlistService, never()).getVisiblePlaylistsByIds(anyLong(), anyList(), anyInt(), anyInt());
        }
    }

    @Nested
    @DisplayName("보관함에 담기")
    class AddPlaylist {

        @Test
        @DisplayName("처음 담으면 저장하고 보관함·플레이리스트 id 를 응답한다")
        void add() {
            given(libraryRepository.findById(LIBRARY_ID)).willReturn(Optional.of(library(LIBRARY_ID, USER_ID)));
            given(libraryPlaylistRepository.insertIgnore(LIBRARY_ID, PLAYLIST_ID)).willReturn(1);

            LibraryPlaylistAddResponse response = libraryService.addPlaylist(USER_ID, LIBRARY_ID, PLAYLIST_ID);

            assertThat(response).isEqualTo(LibraryPlaylistAddResponse.of(LIBRARY_ID, PLAYLIST_ID));
            verify(playlistAccessChecker).getViewable(PLAYLIST_ID, USER_ID);
        }

        @Test
        @DisplayName("이미 담겨 있어도(0) 예외 없이 같은 응답 (멱등)")
        void alreadyAdded() {
            given(libraryRepository.findById(LIBRARY_ID)).willReturn(Optional.of(library(LIBRARY_ID, USER_ID)));
            given(libraryPlaylistRepository.insertIgnore(LIBRARY_ID, PLAYLIST_ID)).willReturn(0);

            LibraryPlaylistAddResponse response = libraryService.addPlaylist(USER_ID, LIBRARY_ID, PLAYLIST_ID);

            assertThat(response).isEqualTo(LibraryPlaylistAddResponse.of(LIBRARY_ID, PLAYLIST_ID));
        }

        @Test
        @DisplayName("보관함이 없으면 404 LIBRARY_NOT_FOUND, 플레이리스트 검사 안 함")
        void libraryNotFound() {
            given(libraryRepository.findById(LIBRARY_ID)).willReturn(Optional.empty());

            assertErrorCode(() -> libraryService.addPlaylist(USER_ID, LIBRARY_ID, PLAYLIST_ID),
                    ErrorCode.LIBRARY_NOT_FOUND);
            verify(playlistAccessChecker, never()).getViewable(anyLong(), anyLong());
        }

        @Test
        @DisplayName("남의 보관함이면 403 NOT_LIBRARY_OWNER, 플레이리스트 검사·저장 안 함")
        void notOwner() {
            given(libraryRepository.findById(LIBRARY_ID)).willReturn(Optional.of(library(LIBRARY_ID, OTHER_USER_ID)));

            assertErrorCode(() -> libraryService.addPlaylist(USER_ID, LIBRARY_ID, PLAYLIST_ID),
                    ErrorCode.NOT_LIBRARY_OWNER);
            verify(playlistAccessChecker, never()).getViewable(anyLong(), anyLong());
            verify(libraryPlaylistRepository, never()).insertIgnore(anyLong(), anyLong());
        }

        @Test
        @DisplayName("볼 수 없는 플레이리스트면 검사기 예외(403 PRIVATE_PLAYLIST)를 그대로 던지고 저장 안 함")
        void privatePlaylist() {
            given(libraryRepository.findById(LIBRARY_ID)).willReturn(Optional.of(library(LIBRARY_ID, USER_ID)));
            given(playlistAccessChecker.getViewable(PLAYLIST_ID, USER_ID))
                    .willThrow(new BusinessException(ErrorCode.PRIVATE_PLAYLIST));

            assertErrorCode(() -> libraryService.addPlaylist(USER_ID, LIBRARY_ID, PLAYLIST_ID),
                    ErrorCode.PRIVATE_PLAYLIST);
            verify(libraryPlaylistRepository, never()).insertIgnore(anyLong(), anyLong());
        }

        @Test
        @DisplayName("없는 플레이리스트면 404 PLAYLIST_NOT_FOUND, 저장 안 함")
        void playlistNotFound() {
            given(libraryRepository.findById(LIBRARY_ID)).willReturn(Optional.of(library(LIBRARY_ID, USER_ID)));
            given(playlistAccessChecker.getViewable(PLAYLIST_ID, USER_ID))
                    .willThrow(new BusinessException(ErrorCode.PLAYLIST_NOT_FOUND));

            assertErrorCode(() -> libraryService.addPlaylist(USER_ID, LIBRARY_ID, PLAYLIST_ID),
                    ErrorCode.PLAYLIST_NOT_FOUND);
            verify(libraryPlaylistRepository, never()).insertIgnore(anyLong(), anyLong());
        }
    }

    @Nested
    @DisplayName("보관함에서 빼기")
    class RemovePlaylist {

        @Test
        @DisplayName("내 보관함이면 삭제한다 (플레이리스트 공개 여부는 보지 않음)")
        void remove() {
            given(libraryRepository.findById(LIBRARY_ID)).willReturn(Optional.of(library(LIBRARY_ID, USER_ID)));

            libraryService.removePlaylist(USER_ID, LIBRARY_ID, PLAYLIST_ID);

            verify(libraryPlaylistRepository).deleteByLibraryIdAndPlaylistId(LIBRARY_ID, PLAYLIST_ID);
            verify(playlistAccessChecker, never()).getViewable(anyLong(), anyLong());
        }

        @Test
        @DisplayName("담겨 있지 않아도(0) 예외 없이 끝난다 (멱등)")
        void notAdded() {
            given(libraryRepository.findById(LIBRARY_ID)).willReturn(Optional.of(library(LIBRARY_ID, USER_ID)));
            given(libraryPlaylistRepository.deleteByLibraryIdAndPlaylistId(LIBRARY_ID, PLAYLIST_ID)).willReturn(0L);

            libraryService.removePlaylist(USER_ID, LIBRARY_ID, PLAYLIST_ID);
        }

        @Test
        @DisplayName("보관함이 없으면 404 LIBRARY_NOT_FOUND")
        void notFound() {
            given(libraryRepository.findById(LIBRARY_ID)).willReturn(Optional.empty());

            assertErrorCode(() -> libraryService.removePlaylist(USER_ID, LIBRARY_ID, PLAYLIST_ID),
                    ErrorCode.LIBRARY_NOT_FOUND);
            verify(libraryPlaylistRepository, never()).deleteByLibraryIdAndPlaylistId(anyLong(), anyLong());
        }

        @Test
        @DisplayName("남의 보관함이면 403 NOT_LIBRARY_OWNER, 삭제 안 함")
        void notOwner() {
            given(libraryRepository.findById(LIBRARY_ID)).willReturn(Optional.of(library(LIBRARY_ID, OTHER_USER_ID)));

            assertErrorCode(() -> libraryService.removePlaylist(USER_ID, LIBRARY_ID, PLAYLIST_ID),
                    ErrorCode.NOT_LIBRARY_OWNER);
            verify(libraryPlaylistRepository, never()).deleteByLibraryIdAndPlaylistId(anyLong(), anyLong());
        }
    }

    //id 는 DB 가 채우므로 테스트에서는 직접 넣는다
    private static Library library(Long id, Long ownerId) {
        Library library = Library.createDefault(ownerId);
        ReflectionTestUtils.setField(library, "id", id);
        return library;
    }

    private static void assertErrorCode(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(code);
    }
}
