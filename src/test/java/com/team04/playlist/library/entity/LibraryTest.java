package com.team04.playlist.library.entity;

import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LibraryTest {

    @Test
    @DisplayName("기본 보관함 생성 시 userId, name이 설정되고 isDefault는 true다")
    void createDefault_setsFieldsAndIsDefaultTrue() {
        Library library = Library.createDefault(1L);
        assertThat(library.getUserId()).isEqualTo(1L);
        assertThat(library.getName()).isEqualTo("기본 보관함");
        assertThat(library.isDefault()).isTrue();
        assertThat(library.getId()).isNull();
        assertThat(library.getCreatedAt()).isNull();
    }

    @Test
    @DisplayName("주인 확인: 같은 id 면 통과한다 (Long 캐시 범위 -128~127 밖의 큰 id 도 값으로 비교)")
    void validateOwner_sameUser_bigId() {
        Library library = Library.createDefault(Long.valueOf(100_000L));

        //Long.valueOf 로 새로 만든 다른 객체라 == 로 비교했다면 실패했을 값
        assertThatCode(() -> library.validateOwner(Long.valueOf(100_000L))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("주인 확인: 다른 사용자면 403 NOT_LIBRARY_OWNER")
    void validateOwner_otherUser() {
        Library library = Library.createDefault(1L);

        assertThatThrownBy(() -> library.validateOwner(2L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.NOT_LIBRARY_OWNER);
    }

    @Test
    @DisplayName("주인 확인: userId 가 null(비로그인)이어도 NPE 없이 403 NOT_LIBRARY_OWNER")
    void validateOwner_nullUser() {
        Library library = Library.createDefault(1L);

        assertThatThrownBy(() -> library.validateOwner(null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.NOT_LIBRARY_OWNER);
    }
}
