package com.biblestudy.model;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class ChapterSummaryTest {

    @Test
    void opensWithTheFirstTenWords() {
        assertThat(ChapterSummary.of(1, 31, "In the beginning God created the heavens and the earth.").opening())
                .isEqualTo("In the beginning God created the heavens and the earth.");
        assertThat(ChapterSummary.of(2, 25, "Thus the heavens and the earth were completed in all their vast array.")
                .opening()).isEqualTo("Thus the heavens and the earth were completed in all…");
    }

    @Test
    void groupsInTens() {
        List<ChapterSummary> chapters = IntStream.rangeClosed(1, 21).mapToObj(n -> new ChapterSummary(n, 5, "")).toList();
        List<ChapterSummary.Group> groups = ChapterSummary.inTens(chapters);
        assertThat(groups).extracting(ChapterSummary.Group::label).containsExactly("1–10", "11–20", "21");
        assertThat(ChapterSummary.inTens(chapters.subList(0, 4))).extracting(ChapterSummary.Group::label)
                .containsExactly("1–4");
    }
}
