package com.biblestudy.web;

import com.biblestudy.model.CrossRef;
import com.biblestudy.model.VerseWords;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CrossRefViewsTest {

    @Test
    void lettersRunThroughTheAlphabetThenDouble() {
        assertThat(CrossRefViews.letter(0)).isEqualTo("a");
        assertThat(CrossRefViews.letter(25)).isEqualTo("z");
        assertThat(CrossRefViews.letter(26)).isEqualTo("aa");
        assertThat(CrossRefViews.letter(27)).isEqualTo("ab");
    }

    @Test
    void aNoteLosesItsBoldAndItalicMarks() {
        assertThat(CrossRefViews.plain("**God's** love, *for all*\n> a quote\n- 2 * 3 stays")).isEqualTo("God's love, for all\na quote\n- 2 * 3 stays");
    }

    @Test
    void findsAKeptWordAgainIfItsPlaceMoved() {
        List<VerseWords.Token> verse = VerseWords.split("For God so loved the world");
        assertThat(CrossRefViews.place(verse, new CrossRef(3, "loved", List.of()))).isEqualTo(3);
        assertThat(CrossRefViews.place(verse, new CrossRef(1, "world", List.of()))).isEqualTo(5);
        assertThat(CrossRefViews.place(verse, new CrossRef(3, "hated", List.of()))).isEqualTo(-1);
    }
}
