package com.biblestudy.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PassageFinderTest {

    /** Twenty verses, all in one book. */
    private static final int[] ONE_BOOK = new int[20];
    /** Verses 0-4 in one book, 5-9 in the next. */
    private static final int[] TWO_BOOKS = {0, 0, 0, 0, 0, 1, 1, 1, 1, 1};

    private static PassageFinder.Passage p(int start, int end) {
        return new PassageFinder.Passage(start, end);
    }

    @Test
    void rangeZeroFindsTheVersesWithEveryWord() {
        assertThat(PassageFinder.find(List.of(new int[]{1, 5, 9}, new int[]{5, 9, 12}), ONE_BOOK, 0))
                .containsExactly(p(5, 5), p(9, 9));
    }

    @Test
    void aRangeFindsWordsInNearbyVerses() {
        List<int[]> terms = List.of(new int[]{1}, new int[]{3});
        assertThat(PassageFinder.find(terms, ONE_BOOK, 2)).containsExactly(p(1, 3));
        assertThat(PassageFinder.find(terms, ONE_BOOK, 1)).isEmpty();
        assertThat(PassageFinder.find(terms, ONE_BOOK, 0)).isEmpty();
    }

    @Test
    void aPassageStaysInOneBook() {
        assertThat(PassageFinder.find(List.of(new int[]{4}, new int[]{5}), TWO_BOOKS, 3)).isEmpty();
        assertThat(PassageFinder.find(List.of(new int[]{5}, new int[]{7}), TWO_BOOKS, 3)).containsExactly(p(5, 7));
    }

    @Test
    void passagesThatShareVersesAreJoinedWhileTheyFit() {
        // 1-2 and 2-4 both have both words; joined, 1-4 is still within 5 verses.
        assertThat(PassageFinder.find(List.of(new int[]{1, 4}, new int[]{2}), ONE_BOOK, 5)).containsExactly(p(1, 4));
        // 0-2, 2-4, 4-6, 6-8: joining all would span 8 verses, more than 4, so they make two passages.
        assertThat(PassageFinder.find(List.of(new int[]{0, 4, 8}, new int[]{2, 6}), ONE_BOOK, 4))
                .containsExactly(p(0, 4), p(4, 8));
    }

    @Test
    void passagesAreAsShortAsTheyCanBe() {
        // Word A at 1 and 3, B at 4: the passage is 3-4, not 1-4.
        assertThat(PassageFinder.find(List.of(new int[]{1, 3}, new int[]{4}), ONE_BOOK, 5)).containsExactly(p(3, 4));
    }

    @Test
    void threeWords() {
        List<int[]> terms = List.of(new int[]{2, 10}, new int[]{4, 11}, new int[]{3, 15});
        assertThat(PassageFinder.find(terms, ONE_BOOK, 2)).containsExactly(p(2, 4));
        assertThat(PassageFinder.find(terms, ONE_BOOK, 0)).isEmpty();
    }

    @Test
    void oneWordOrAWordThatIsNowhere() {
        assertThat(PassageFinder.find(List.of(new int[]{7, 2, 2}), ONE_BOOK, 0)).containsExactly(p(2, 2), p(7, 7));
        assertThat(PassageFinder.find(List.of(new int[]{1, 2}, new int[0]), ONE_BOOK, 5)).isEmpty();
        assertThat(PassageFinder.find(List.of(), ONE_BOOK, 5)).isEmpty();
    }
}
