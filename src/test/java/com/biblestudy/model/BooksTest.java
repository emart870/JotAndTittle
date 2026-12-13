package com.biblestudy.model;

import com.biblestudy.repo.BibleRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BooksTest {

    private static Books.Reference parse(String text) {
        return Books.parseReference(text).orElseThrow(() -> new AssertionError("no match: " + text));
    }

    @Test
    void parsesCommonReferences() {
        assertEquals(new Books.Reference(Books.find("Jhn").orElseThrow(), 3, 16), parse("John 3:16"));
        assertEquals(new Books.Reference(Books.find("Gen").orElseThrow(), 1, 1), parse("gen 1 1"));
        assertEquals(new Books.Reference(Books.find("1Co").orElseThrow(), 13, 4), parse("1 Cor 13.4"));
        assertEquals(new Books.Reference(Books.find("1Co").orElseThrow(), 13, null), parse("I Corinthians 13"));
        assertEquals(new Books.Reference(Books.find("Psa").orElseThrow(), 23, null), parse("Psalm 23"));
        assertEquals(new Books.Reference(Books.find("Sng").orElseThrow(), 2, 1), parse("Song of Solomon 2:1"));
        assertEquals(new Books.Reference(Books.find("1Jn").orElseThrow(), null, null), parse("1 John"));
        assertEquals(new Books.Reference(Books.find("Rut").orElseThrow(), null, null), parse("Ruth"));
        assertEquals("Php", parse("phil 4:13").book().code());
        assertEquals("Deu", parse("deut 6:4").book().code());
    }

    @Test
    void rejectsAmbiguousOrUnknown() {
        assertTrue(Books.parseReference("jo 1:1").isEmpty());
        assertTrue(Books.parseReference("hello world").isEmpty());
        assertTrue(Books.parseReference("3").isEmpty());
    }

    private static String loose(String text) {
        return Books.parseLooseReference(text)
                .map(r -> r.book().code() + (r.chapter() == null ? "" : " " + r.chapter())
                        + (r.verse() == null ? "" : ":" + r.verse()))
                .orElse("none");
    }

    @Test
    void forgivesSpellingAndSpacesInReferences() {
        assertEquals("Jhn 3", loose("Jhon3"));
        assertEquals("Jhn 3", loose("jhon 3"));
        assertEquals("Jhn 3:16", loose("Jhon 3:16"));
        assertEquals("Jhn 3", loose("John3"));
        assertEquals("1Jn 4:8", loose("1jhon4:8"));
        assertEquals("1Jn 4", loose("1 Jhon 4"));
        assertEquals("Mat 5", loose("Mathew 5"));
        assertEquals("Rev 21", loose("Revelatoin21"));
        assertEquals("Php 4:13", loose("Phillipians 4:13"));
        assertEquals("Ecc 3", loose("eclesiastes 3"));
        assertEquals("Psa 23", loose("Pslam 23"));
        assertEquals("Gen", loose("Genisis"));
        assertEquals("Jon 1", loose("Jonah1"));
        // Still exact when exact
        assertEquals("Jhn 3:16", loose("John 3:16"));
        // Ordinary words are not books
        assertEquals("none", loose("love"));
        assertEquals("none", loose("grace"));
        assertEquals("none", loose("for god so loved the world"));
    }

    @Test
    void normalizesStrongsNumbers() {
        assertEquals("H0430", BibleRepository.normalizeStrongs("H430").orElseThrow());
        assertEquals("G0026", BibleRepository.normalizeStrongs("g26").orElseThrow());
        assertEquals("H7225", BibleRepository.normalizeStrongs("H7225G").orElseThrow());
        assertEquals("G26", BibleRepository.displayStrongs("G0026"));
        assertTrue(BibleRepository.normalizeStrongs("John").isEmpty());
    }

    private static java.util.List<String> names(String typed) {
        return Books.suggest(typed, 8).stream().map(Book::name).toList();
    }

    @Test
    void suggestsBooksWhileTheirNameIsTyped() {
        assertEquals(java.util.List.of("Psalms"), names("Psa"));
        assertEquals(java.util.List.of("Psalms"), names("psalm "));
        // names first, then abbreviations, then names that have it inside, each in Bible order
        assertEquals(java.util.List.of("John", "1 John", "2 John", "3 John"), names("john"));
        assertEquals(java.util.List.of("1 Corinthians"), names("1 cor"));
        assertEquals(java.util.List.of("Joshua", "Job", "Joel", "Jonah", "John"), names("jo").subList(0, 5));
        assertEquals("John", names("jn").get(0));
        assertEquals("Song of Solomon", names("song of").get(0));
        // once a chapter is typed, or for nothing, there is nothing to suggest
        assertTrue(names("Psa 23").isEmpty());
        assertTrue(names("").isEmpty());
        assertTrue(names("12").isEmpty());
        assertTrue(names("xyz").isEmpty());
    }
}
