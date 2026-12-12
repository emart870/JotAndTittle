package com.biblestudy.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BookGroupsTest {

    private static List<String> codes(List<BookGroups.Division> divisions) {
        return divisions.stream().flatMap(d -> d.groups().stream()).flatMap(g -> g.entries().stream())
                .flatMap(e -> e.books().stream()).map(Book::code).toList();
    }

    @Test
    void everyBookAppearsOnce() {
        assertThat(codes(BookGroups.oldTestament()))
                .containsExactlyInAnyOrderElementsOf(Books.oldTestament().stream().map(Book::code).toList());
        assertThat(codes(BookGroups.newTestament()))
                .containsExactlyInAnyOrderElementsOf(Books.newTestament().stream().map(Book::code).toList());
    }

    @Test
    void chartsSortBooksInTheHomePagesOrder() {
        List<Book> english = List.of(Books.find("Rev").orElseThrow(), Books.find("Rut").orElseThrow(),
                Books.find("2Ch").orElseThrow(), Books.find("Psa").orElseThrow(), Books.find("Isa").orElseThrow(),
                Books.find("Gen").orElseThrow());
        assertThat(BookGroups.inHomeOrder(english, b -> b).stream().map(Book::code).toList())
                .containsExactly("Gen", "Isa", "Psa", "Rut", "2Ch", "Rev");
    }

    @Test
    void neighbouringBooksFollowTheHomePagesOrder() {
        Book kings2 = Books.find("2Ki").orElseThrow();
        assertThat(BookGroups.bookAfter(kings2)).map(Book::code).contains("Isa");
        assertThat(BookGroups.bookBefore(Books.find("1Ch").orElseThrow())).map(Book::code).contains("Neh");
        assertThat(BookGroups.bookAfter(Books.find("2Ch").orElseThrow())).map(Book::code).contains("Mat");
        assertThat(BookGroups.bookBefore(Books.find("Mat").orElseThrow())).map(Book::code).contains("2Ch");
        assertThat(BookGroups.bookBefore(Books.find("Gen").orElseThrow())).isEmpty();
        assertThat(BookGroups.bookAfter(Books.find("Rev").orElseThrow())).isEmpty();
    }

    @Test
    void hebrewOrder() {
        assertThat(codes(BookGroups.oldTestament())).startsWith("Gen", "Exo", "Lev", "Num", "Deu", "Jos", "Jdg", "1Sa")
                .endsWith("Dan", "Ezr", "Neh", "1Ch", "2Ch");
        assertThat(BookGroups.oldTestament().get(2).groups().get(1).entries()).extracting(e -> e.books().get(0).code())
                .containsExactly("Sng", "Rut", "Lam", "Ecc", "Est");
        assertThat(BookGroups.oldTestament()).extracting(BookGroups.Division::title)
                .containsExactly("The Law", "The Prophets", "The Writings");
    }

    @Test
    void lettersToFellowWorkersAreApart() {
        BookGroups.Division paul = BookGroups.newTestament().get(2);
        assertThat(paul.groups()).extracting(BookGroups.Group::title).containsExactly("Epistles To The Saints", "Epistles To Fellow Workers");
        assertThat(paul.groups().get(1).entries()).extracting(BookGroups.Entry::layout)
                .containsExactly(BookGroups.Layout.LINE, BookGroups.Layout.BOOK, BookGroups.Layout.BOOK);
        assertThat(paul.groups().get(1).entries().get(0).books()).extracting(Book::code).containsExactly("1Ti", "2Ti");
    }

    @Test
    void subsectionsAndTheTwelve() {
        assertThat(BookGroups.newTestament().get(3).groups()).extracting(BookGroups.Group::title)
                .containsExactly("Epistle Of The Exhorter", "Epistles Of The Pillars", "Epistle Of The Brother");
        List<BookGroups.Entry> latter = BookGroups.oldTestament().get(1).groups().get(1).entries();
        assertThat(latter).extracting(BookGroups.Entry::label).containsExactly("The Three", "The Twelve");
        assertThat(latter.get(0).books()).extracting(Book::code).containsExactly("Isa", "Jer", "Ezk");
        BookGroups.Entry twelve = latter.get(1);
        assertThat(twelve.label()).isEqualTo("The Twelve");
        assertThat(twelve.grid()).isTrue();
        assertThat(twelve.books()).hasSize(12);
        assertThat(BookGroups.oldTestament().get(1).groups().get(0).entries()).extracting(BookGroups.Entry::layout)
                .containsExactly(BookGroups.Layout.BOOK, BookGroups.Layout.BOOK, BookGroups.Layout.LINE, BookGroups.Layout.LINE);
    }
}
