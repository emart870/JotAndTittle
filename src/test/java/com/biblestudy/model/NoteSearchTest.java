package com.biblestudy.model;

import com.biblestudy.model.NoteSearch.Hit;
import com.biblestudy.model.NoteSearch.Piece;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class NoteSearchTest {

    private static final Map<String, Map<String, String>> NOTES = Map.of(
            "Jhn", Map.of("3:16", "God's **love** reaches the whole world.\n\nThe gift is the Son. #love #gift"),
            "Psa", Map.of("119:105", "A lamp shows the next step, not the whole road. #guidance"));

    @Test
    void findsEveryWordAndMarksIt() {
        List<Hit> hits = NoteSearch.search(NOTES, "Whole LOVE");
        assertThat(hits).hasSize(1);
        Hit hit = hits.get(0);
        assertThat(hit.book().code()).isEqualTo("Jhn");
        assertThat(hit.chapter()).isEqualTo(3);
        assertThat(hit.verse()).isEqualTo(16);
        // the line with the words, without the bold marks; "love" is also found in the tag "#love"
        assertThat(hit.lines()).hasSize(2);
        assertThat(hit.lines().get(0)).containsExactly(new Piece("God's ", false), new Piece("love", true),
                new Piece(" reaches the ", false), new Piece("whole", true), new Piece(" world.", false));
    }

    @Test
    void aWordStartingWithHashIsATag() {
        assertThat(NoteSearch.search(NOTES, "#guidance")).extracting(h -> h.book().code()).containsExactly("Psa");
        assertThat(NoteSearch.search(NOTES, "#guid")).isEmpty();
        assertThat(NoteSearch.search(NOTES, "whole")).hasSize(2);
    }

    @Test
    void noWordsListsEveryNoteWithItsFirstLines() {
        List<Hit> all = NoteSearch.search(NOTES, "  ");
        assertThat(all).hasSize(2);
        assertThat(all.stream().filter(h -> h.book().code().equals("Jhn")).findFirst().orElseThrow().lines()).hasSize(2);
    }

    @Test
    void tagCountsMostUsedFirst() {
        Map<String, Map<String, String>> notes = Map.of("Rom", Map.of("5:8", "#love #grace", "8:28", "#love"));
        assertThat(NoteSearch.tagCounts(notes)).containsExactly(Map.entry("love", 2), Map.entry("grace", 1));
    }
}
