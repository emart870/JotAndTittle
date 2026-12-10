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

    @Test
    void normalizesStrongsNumbers() {
        assertEquals("H0430", BibleRepository.normalizeStrongs("H430").orElseThrow());
        assertEquals("G0026", BibleRepository.normalizeStrongs("g26").orElseThrow());
        assertEquals("H7225", BibleRepository.normalizeStrongs("H7225G").orElseThrow());
        assertEquals("G26", BibleRepository.displayStrongs("G0026"));
        assertTrue(BibleRepository.normalizeStrongs("John").isEmpty());
    }
}
