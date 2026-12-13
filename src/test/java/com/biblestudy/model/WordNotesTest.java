package com.biblestudy.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WordNotesTest {

    private static final List<VerseWords.Token> VERSE = VerseWords.split(
            "For God did not send His Son into the world to condemn the world, but to save the world through Him.");

    @Test
    void readsWhatIsInsideTheBracesAndNothingAfter() {
        String note = """
                Why the Son came: to rescue, not to judge.

                “world”{
                The world He came into.
                It had turned away from Him.
                }
                About the whole verse again.

                "World" 3{The world He saves.}
                “condemn the world” {Judging is not why He came.}
                """;
        assertThat(WordNotes.read(note, VERSE)).containsExactly(
                new WordNotes.Section(9, 9, "The world He came into.\nIt had turned away from Him."),
                new WordNotes.Section(18, 18, "The world He saves."),
                new WordNotes.Section(11, 13, "Judging is not why He came."));
    }

    @Test
    void whatIsOutsideTheBracesIsTheNoteOnTheWholeVerse() {
        String note = "Why the Son came.\n\n“world”{\nThe world {all of it}.\n}\n\n\nTo rescue, not to judge.\n“I am” He says.";
        assertThat(WordNotes.outside(note, VERSE)).isEqualTo("Why the Son came.\n\nTo rescue, not to judge.\n“I am” He says.");
        assertThat(WordNotes.outside("“world”{only this}", VERSE)).isEmpty();
        assertThat(WordNotes.outside(null, VERSE)).isEmpty();
    }

    @Test
    void quotesNotInTheVerseAreOrdinaryText() {
        String note = "“wurld”{no}\n“world” 4{no fourth}\n“I am the way,” He says.\n“world” 2{One.}";
        assertThat(WordNotes.read(note, VERSE)).containsExactly(new WordNotes.Section(13, 13, "One."));
    }

    @Test
    void bracesNestAndAnOpenOneRunsToTheEnd() {
        assertThat(WordNotes.read("“Son”{ a {set} apart } after", VERSE))
                .containsExactly(new WordNotes.Section(6, 6, "a {set} apart"));
        assertThat(WordNotes.read("“Son”{\nstill writing", VERSE))
                .containsExactly(new WordNotes.Section(6, 6, "still writing"));
    }

    @Test
    void twoNotesOnTheSameWordMakeOne() {
        assertThat(WordNotes.read("“Son”{A.}\n“son” 1{B.}", VERSE)).containsExactly(new WordNotes.Section(6, 6, "A.\n\nB."));
        assertThat(WordNotes.read("No notes on words here. “world”: is the old way.", VERSE)).isEmpty();
        assertThat(WordNotes.read("", VERSE)).isEmpty();
    }
}
