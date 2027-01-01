package com.biblestudy.model;

import com.biblestudy.model.WordCounts.Use;
import com.biblestudy.model.WordCounts.WordCount;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WordCountsTest {

    @Test
    void countsEveryFormOfAWordTogetherMostUsedFirst() {
        List<WordCount> top = WordCounts.top(List.of(
                new Use("G2316", "N-NSM-T", "θεός", "God", 2, 10),
                new Use("G3056", "N-NSM", "λόγος", "word", 3, 5),
                new Use("G3056", "N-ASM", "λόγος", "word", 1, 40)), 5);
        assertThat(top).containsExactly(new WordCount("λόγος", false, "word", 4), new WordCount("θεός", false, "God", 2));
    }

    @Test
    void leavesOutSmallWords() {
        assertThat(WordCounts.top(List.of(
                new Use("G2532", "CONJ", "καί", "and", 90, 1),
                new Use("G3588", "T-NSM", "ὁ", "the/this/who", 80, 2),
                new Use("G0846", "P-GSM", "αὐτός", "he/she/it/self", 70, 3),
                new Use("G3779", "ADV", "οὕτως", "thus(-ly)", 60, 4),
                new Use("G1510", "V-IAI-3S", "εἰμί", "to be", 50, 5),
                new Use("G3956", "A-NSN", "πᾶς", "all", 40, 6),
                new Use("G2112", "ADV", "εὐθέως", "immediately", 3, 7)), 10))
                .containsExactly(new WordCount("εὐθέως", false, "immediately", 3));
        assertThat(WordCounts.top(List.of(
                new Use("H0853", "HC/To", "אֵת", "[Obj.]", 90, 1),
                new Use("H4480", "HR/Sp3ms", "מִן־", "from", 80, 2),
                new Use("H0559", "HC/Vqw3ms", "אָמַר", "to say", 70, 3),
                new Use("H7225", "HR/Ncfsa", "רֵאשִׁית", "first: beginning", 1, 4)), 10))
                .containsExactly(new WordCount("רֵאשִׁית", true, "first", 1));
    }

    @Test
    void knowsAHebrewWordByItsMainPart() {
        assertThat(WordCounts.hasMeaning("H7225", "HR/Ncfsa")).isTrue();
        assertThat(WordCounts.hasMeaning("H4430", "ANcbsd/Ta")).isTrue();
        assertThat(WordCounts.hasMeaning("H4481", "AR/Sp1bs")).isFalse();   // the A is for Aramaic, not adjective
        assertThat(WordCounts.hasMeaning("H1931", null)).isFalse();
    }

    @Test
    void takesTheEnglishAndFormUsedMostInTheBook() {
        assertThat(WordCounts.top(List.of(
                new Use("H2416", "HAamsa", "חַי", "alive", 1, 1),
                new Use("H2416", "HNcmpa", "חַיִּים", "life", 33, 2),
                new Use("H0802", "HNcfsa", "אִשָּׁה", "woman", 15, 3),
                new Use("H0802", "HNcfsc", "אִשָּׁה", "woman: wife", 10, 4)), 10))
                .containsExactly(new WordCount("חַיִּים", true, "life", 34), new WordCount("אִשָּׁה", true, "woman", 25));
    }

    @Test
    void countsTheSameWordUnderTwoNumbersOnce() {
        assertThat(WordCounts.top(List.of(
                new Use("H4428", "HNcmsa", "מֶ֫לֶךְ", "king", 52, 1),
                new Use("H4430", "ANcbsd/Ta", "מֶ֫לֶךְ", "king", 135, 90),
                new Use("H4427", "HVqp3ms", "מָלַךְ", "to reign", 5, 2)), 10))
                .containsExactly(new WordCount("מֶ֫לֶךְ", true, "king", 187), new WordCount("מָלַךְ", true, "to reign", 5));
    }

    @Test
    void writesPlainEnglish() {
        assertThat(WordCounts.english("H0935", "to come (in): come")).isEqualTo("to come");
        assertThat(WordCounts.english("G2064", "to come/go")).isEqualTo("to come");
        assertThat(WordCounts.english("H6215", "(Mount) Esau")).isEqualTo("Esau");
        assertThat(WordCounts.english("G2992", "a people")).isEqualTo("people");
        assertThat(WordCounts.english("H0954", "be ashamed")).isEqualTo("to be ashamed");
        assertThat(WordCounts.english("H6310", "lip")).isEqualTo("mouth");
        assertThat(WordCounts.english("H9999", null)).isEmpty();
    }

    @Test
    void keepsToTheLimitAndTheBooksOrderInATie() {
        List<Use> uses = List.of(new Use("G5479", "N-NSF", "χαρά", "joy", 1, 9),
                new Use("G0026", "N-NSF", "ἀγάπη", "love", 1, 3), new Use("G1515", "N-NSF", "εἰρήνη", "peace", 1, 6));
        assertThat(WordCounts.top(uses, 2)).extracting(WordCount::word).containsExactly("ἀγάπη", "εἰρήνη");
        assertThat(WordCounts.top(List.of(), 5)).isEmpty();
    }
}
