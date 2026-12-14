package com.cineai.common.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SlugUtilsTest {

    @ParameterizedTest
    @CsvSource({
            "Đất Rừng Phương Nam, dat-rung-phuong-nam",
            "Hành động, hanh-dong",
            "  Avengers: Endgame!  , avengers-endgame",
            "Mai (2024), mai-2024"
    })
    void toSlug_removesVietnameseAccentsAndSpecialCharacters(String input, String expected) {
        assertThat(SlugUtils.toSlug(input)).isEqualTo(expected);
    }
}
