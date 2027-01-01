package com.biblestudy.repo;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.model.CrossRef;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CrossRefStoreTest {

    @TempDir
    Path dir;

    private final Book john = Books.find("Jhn").orElseThrow();

    @Test
    void findsTheCrossReferencesPointingIntoAChapter() throws Exception {
        CrossRefStore store = new CrossRefStore(dir);
        Book psalms = Books.find("Psa").orElseThrow();
        store.add(psalms, 1, 2, 2, "delight", "Pro 8:30-31");
        store.add(john, 3, 16, 3, "loved", "Pro 8:17");
        store.add(john, 3, 16, 3, "loved", "Rom 5:8");
        Book proverbs = Books.find("Pro").orElseThrow();
        // in Bible order of where they were added; a range counts in the chapter of its first verse
        assertThat(store.pointingInto(proverbs, 8)).extracting(b -> b.book().code() + " " + b.chapter() + ":" + b.verse()
                + " " + b.word() + " -> " + b.target().code())
                .containsExactly("Psa 1:2 delight -> Pro 8:30-31", "Jhn 3:16 loved -> Pro 8:17");
        assertThat(store.pointingInto(proverbs, 9)).isEmpty();
        store.remove(psalms, 1, 2, 2, "Pro 8:30-31");
        assertThat(store.pointingInto(proverbs, 8)).hasSize(1);
    }

    @Test
    void rearrangesAWordsReferencesAndPutsOneBackWhereItWas() throws Exception {
        CrossRefStore store = new CrossRefStore(dir);
        store.add(john, 3, 16, 3, "loved", "Rom 5:8");
        store.add(john, 3, 16, 3, "loved", "1Jn 4:9-10");
        store.add(john, 3, 16, 3, "loved", "Eph 2:4");
        assertThat(store.reorder(john, 3, 16, 3, List.of("Eph 2:4", "Rom 5:8", "1Jn 4:9-10"))).isTrue();
        assertThat(store.verse(john, 3, 16).get(0).refs()).containsExactly("Eph 2:4", "Rom 5:8", "1Jn 4:9-10");
        // not the same references: nothing changes
        assertThat(store.reorder(john, 3, 16, 3, List.of("Eph 2:4", "Rom 5:8"))).isFalse();
        assertThat(store.reorder(john, 3, 16, 3, List.of("Eph 2:4", "Rom 5:8", "Jhn 1:1"))).isFalse();
        assertThat(store.reorder(john, 3, 16, 9, List.of())).isFalse();
        // Undo: back in its place
        store.remove(john, 3, 16, 3, "Rom 5:8");
        assertThat(store.add(john, 3, 16, 3, "loved", "Rom 5:8", 1)).isTrue();
        assertThat(store.verse(john, 3, 16).get(0).refs()).containsExactly("Eph 2:4", "Rom 5:8", "1Jn 4:9-10");
        assertThat(store.add(john, 3, 16, 3, "loved", "Jhn 1:29", 99)).isTrue();
        assertThat(store.verse(john, 3, 16).get(0).refs()).last().isEqualTo("Jhn 1:29");
    }

    @Test
    void pointsAReferenceAtAnotherWordWhereItStood() throws Exception {
        CrossRefStore store = new CrossRefStore(dir);
        store.add(john, 3, 16, 3, "loved", "Rom 5:8");
        store.add(john, 3, 16, 3, "loved", "Eph 2:4");
        assertThat(store.replace(john, 3, 16, 3, "Rom 5:8", "Rom 5:8 @4 love")).isTrue();
        assertThat(store.verse(john, 3, 16).get(0).refs()).containsExactly("Rom 5:8 @4 love", "Eph 2:4");
        assertThat(store.pointingInto(Books.find("Rom").orElseThrow(), 5)).singleElement()
                .satisfies(b -> assertThat(b.target().text()).isEqualTo("love"));
        // the new one is there already, the old one isn't, or the word has none: nothing changes
        assertThat(store.replace(john, 3, 16, 3, "Eph 2:4", "Rom 5:8 @4 love")).isFalse();
        assertThat(store.replace(john, 3, 16, 3, "Rom 5:8", "Rom 5:8 @1 God")).isFalse();
        assertThat(store.replace(john, 3, 16, 9, "Eph 2:4", "Eph 2:5")).isFalse();
        assertThat(store.verse(john, 3, 16).get(0).refs()).containsExactly("Rom 5:8 @4 love", "Eph 2:4");
    }

    @Test
    void addsReadsAndTakesAwayCrossReferences() throws Exception {
        CrossRefStore store = new CrossRefStore(dir);
        assertThat(store.add(john, 3, 16, 6, "world", "Jhn 1:29")).isTrue();
        assertThat(store.add(john, 3, 16, 3, "loved", "Rom 5:8")).isTrue();
        assertThat(store.add(john, 3, 16, 3, "loved", "1Jn 4:9-10")).isTrue();
        assertThat(store.add(john, 3, 16, 3, "loved", "Rom 5:8")).isFalse();
        assertThat(store.add(john, 3, 14, 7, "snake", "Num 21:9")).isTrue();

        Path file = dir.resolve("Cross-references").resolve("43 John.json");
        assertThat(file).exists();
        // a fresh store reads the same file: verses in order, each verse's words in their order
        CrossRefStore again = new CrossRefStore(dir);
        assertThat(again.chapter(john, 3).keySet()).containsExactly(14, 16);
        assertThat(again.verse(john, 3, 16)).containsExactly(
                new CrossRef(3, "loved", List.of("Rom 5:8", "1Jn 4:9-10")),
                new CrossRef(6, "world", List.of("Jhn 1:29")));
        assertThat(again.chapter(john, 4)).isEmpty();

        store.remove(john, 3, 16, 3, "Rom 5:8");
        assertThat(store.verse(john, 3, 16).get(0).refs()).containsExactly("1Jn 4:9-10");
        store.remove(john, 3, 16, 3, "1Jn 4:9-10");
        store.remove(john, 3, 16, 6, "Jhn 1:29");
        assertThat(store.verse(john, 3, 16)).isEmpty();
        store.remove(john, 3, 14, 7, "Num 21:9");
        assertThat(file).doesNotExist();
    }

    @Test
    void backsUpBesideTheNotes() throws Exception {
        CrossRefStore store = new CrossRefStore(dir);
        assertThat(store.backup(LocalDate.of(2026, 12, 12))).isEmpty();
        store.add(john, 3, 16, 3, "loved", "Rom 5:8");
        Path backup = store.backup(LocalDate.of(2026, 12, 12)).orElseThrow();
        assertThat(backup).isEqualTo(dir.resolve("Backups").resolve("cross-references-2026-12-12.json"));
        assertThat(Files.readString(backup)).contains("\"Jhn\"").contains("Rom 5:8");
    }
}
