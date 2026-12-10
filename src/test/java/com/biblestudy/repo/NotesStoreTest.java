package com.biblestudy.repo;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class NotesStoreTest {

    @TempDir
    Path dir;

    private final Book john = Books.find("Jhn").orElseThrow();

    @Test
    void savesReadsAndRemovesANote() throws Exception {
        NotesStore store = new NotesStore(dir);
        store.put(john, 3, 16, "\tLove\n\t\tagapē");
        store.put(john, 3, 9, "How?");
        assertThat(store.get(john, 3, 16)).isEqualTo("\tLove\n\t\tagapē");
        assertThat(Files.readString(dir.resolve("43 John.json"))).contains("\"3:9\"").contains("\"3:16\"");
        // In verse order, whatever order they were written in
        assertThat(store.all().get("Jhn").keySet()).containsExactly("3:9", "3:16");
        // A fresh store reads the same files
        assertThat(new NotesStore(dir).get(john, 3, 16)).isEqualTo("\tLove\n\t\tagapē");

        store.put(john, 3, 16, "  ");
        store.put(john, 3, 9, "");
        assertThat(store.get(john, 3, 16)).isEmpty();
        assertThat(dir.resolve("43 John.json")).doesNotExist();
    }

    @Test
    void mergingNeverLosesANote() throws Exception {
        NotesStore store = new NotesStore(dir);
        store.put(john, 3, 16, "Mine");
        NotesStore.Merged m = store.merge(Map.of(
                "Jhn", Map.of("3:16", "Imported", "3:17", "New", "1:1", "Mine?"),
                "Gen", Map.of("1:1", "In the beginning"),
                "Nope", Map.of("1:1", "x")));
        assertThat(m.added()).isEqualTo(3);
        assertThat(m.combined()).isEqualTo(1);
        assertThat(m.skipped()).isEqualTo(1);
        assertThat(store.get(john, 3, 16)).isEqualTo("Mine\n\nImported");

        // The same file again changes nothing
        NotesStore.Merged again = store.merge(store.parse(store.export()));
        assertThat(again.added() + again.combined()).isZero();
        assertThat(store.get(john, 3, 16)).isEqualTo("Mine\n\nImported");
    }

    @Test
    void keepsTheNewestThirtyBackups() throws Exception {
        NotesStore store = new NotesStore(dir);
        assertThat(store.backup(LocalDate.of(2026, 1, 1))).isEmpty();   // no notes, no backup
        store.put(john, 3, 16, "Love");
        LocalDate day = LocalDate.of(2026, 1, 1);
        for (int i = 0; i < 35; i++) {
            store.backup(day.plusDays(i));
        }
        store.backup(day.plusDays(34));   // twice in a day: one file
        List<String> names;
        try (Stream<Path> files = Files.list(dir.resolve("Backups"))) {
            names = files.map(p -> p.getFileName().toString()).sorted().toList();
        }
        assertThat(names).hasSize(NotesStore.BACKUPS_KEPT);
        assertThat(names.get(0)).isEqualTo("notes-2026-01-06.json");
        assertThat(store.parse(Files.readString(dir.resolve("Backups/notes-2026-02-04.json"))).get("Jhn"))
                .containsEntry("3:16", "Love");
    }
}
