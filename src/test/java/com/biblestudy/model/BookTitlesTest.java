package com.biblestudy.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BookTitlesTest {

    @Test
    void everyBookHasItsOwnLanguageName() {
        assertThat(BookTitles.count()).isEqualTo(66);
        for (Book b : Books.all()) {
            BookTitles.Title t = BookTitles.of(b);
            assertThat(t.text()).isNotBlank();
            assertThat(t.translit()).isNotBlank();
            assertThat(t.hebrew()).isEqualTo(b.isOldTestament());
        }
        assertThat(BookTitles.of(Books.find("Gen").orElseThrow()).text()).isEqualTo("בראשית");
        assertThat(BookTitles.of(Books.find("Jhn").orElseThrow()).text()).isEqualTo("Κατὰ Ἰωάννην");
        assertThat(BookTitles.of(Books.find("Mal").orElseThrow()).translit()).isEqualTo("Malakhi");
        assertThat(BookTitles.of(Books.find("Mat").orElseThrow()).translit()).isEqualTo("Kata Matthaion");
    }
}
