package com.biblestudy.model;

import com.biblestudy.model.WordCounts.WordCount;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WordCountsTest {

    @Test
    void countsTheWordsThatMatterMostUsedFirst() {
        List<WordCount> top = WordCounts.top(List.of(
                "And God said, “Let there be light,” and there was light.",
                "And God saw that the light was good, and He separated the light from the darkness.",
                "God called the light “day,” and the darkness He called “night.”"), 3);
        assertThat(top).containsExactly(new WordCount("light", 5), new WordCount("God", 3),
                new WordCount("called", 2));
    }

    @Test
    void leavesOutSmallWordsAndKeepsLordApartFromLord() {
        List<WordCount> top = WordCounts.top(List.of(
                "The LORD said to my Lord, “Sit at My right hand.”", "The LORD’s word and the LORD’s house."), 10);
        assertThat(top).extracting(WordCount::word).doesNotContain("the", "and", "to", "my", "said", "at");
        assertThat(top).contains(new WordCount("LORD", 3), new WordCount("Lord", 1));
        assertThat(WordCounts.top(List.of("No one has seen God; everyone who believes, the one who replied"), 10))
                .extracting(WordCount::word).containsExactlyInAnyOrder("seen", "God", "believes");
        assertThat(WordCounts.top(List.of("Naomi said to her daughter-in-law"), 10)).extracting(WordCount::word)
                .containsExactlyInAnyOrder("Naomi", "daughter-in-law");
    }

    @Test
    void keepsToTheLimit() {
        assertThat(WordCounts.top(List.of("one two three four five"), 2)).hasSize(2);
        assertThat(WordCounts.top(List.of(), 5)).isEmpty();
        assertThat(WordCounts.totalWords(List.of("And God saw the light.", "His mother-in-law’s house"))).isEqualTo(8);
    }
}
