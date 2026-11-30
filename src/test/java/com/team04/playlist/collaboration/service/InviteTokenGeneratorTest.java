package com.team04.playlist.collaboration.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InviteTokenGeneratorTest {

    private final InviteTokenGenerator generator = new InviteTokenGenerator();

    @Test
    @DisplayName("토큰: 43자, URL에 쓸 수 있는 문자만, 만들 때마다 다름")
    void generate() {
        String first = generator.generate();
        String second = generator.generate();

        assertThat(first).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(second).isNotEqualTo(first);
    }
}