package com.biblestudy.data;

import com.biblestudy.data.LxxAlignment.Unit;
import com.biblestudy.data.LxxAlignment.VerseLabel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LxxAlignmentTest {

    @Test
    void hebrewSpellingsMatch() {
        // TAHOT Unicode and CATSS Michigan-Claremont reduce to the same consonants.
        assertEquals("BR)$YT", LxxAlignment.hebrewConsonants("בְּ/רֵאשִׁ֖ית"));
        assertEquals("BR)$YT", LxxAlignment.hebrewFromCatss("B/R)$YT"));
        assertEquals("Y$R)L", LxxAlignment.hebrewConsonants("יִשְׂרָאֵל"));
        assertEquals("Y$R)L", LxxAlignment.hebrewFromCatss("Y&R)L")); // sin and shin are both "$"
        assertEquals("$LWM", LxxAlignment.hebrewConsonants("שָׁלוֹם"));
        assertEquals(LxxAlignment.hebrewConsonants("אֶרֶץ"), LxxAlignment.hebrewFromCatss(")RC"));
    }

    @Test
    void greekSpellingsMatch() {
        assertEquals("ARXH", LxxAlignment.greekLetters("ἀρχῇ"));
        assertEquals("ARXH", LxxAlignment.greekFromBeta("A)RXH=|"));
        assertEquals("QEOS", LxxAlignment.greekLetters("θεὸς"));
        assertEquals("QEOS", LxxAlignment.greekFromBeta("QEO\\J"));
        assertEquals("YALMOS", LxxAlignment.greekLetters("Ψαλμὸς")); // psi is Y in Beta Code
    }

    @Test
    void parsesSimpleLine() {
        Unit u = LxxAlignment.parseLine("B/R)$YT\tE)N A)RXH=|");
        assertEquals(List.of("BR)$YT"), u.hebrew());
        assertEquals(List.of("EN", "ARXH"), u.greek());
        assertEquals(0, u.lxxChapter());
        assertNull(u.lxxVerse());
    }

    @Test
    void readsLxxVerseInBrackets() {
        Unit jer = LxxAlignment.parseLine("HNH\tI)DOU\\ [38.31]");
        assertEquals(38, jer.lxxChapter());
        assertEquals("31", jer.lxxVerse());
        assertEquals(List.of("IDOU"), jer.greek());

        Unit verseOnly = LxxAlignment.parseLine("X\tA [5a]");
        assertEquals(0, verseOnly.lxxChapter());
        assertEquals("5a", verseOnly.lxxVerse());
    }

    @Test
    void skipsRetroversionsKetivAndEmptyHebrew() {
        // Column b (from " =") is the Hebrew the translator seems to have read: not in the Hebrew text.
        assertEquals(List.of("DBR"), LxxAlignment.parseLine("DBR =DBRYM\tLO/GOI").hebrew());
        // "*" marks a Ketiv (written, not read) and "**" the Qere (read): only the Qere is kept.
        assertEquals(List.of("HY)"), LxxAlignment.parseLine("*HW) **HY)\tAU)TH/").hebrew());
        // "--+" means the Greek has a word with no Hebrew behind it.
        assertEquals(List.of(), LxxAlignment.parseLine("--+\tKAI/").hebrew());
        // "---" means the Hebrew has a word with no Greek.
        assertEquals(List.of(), LxxAlignment.parseLine(")T\t---").greek());
        assertNull(LxxAlignment.parseLine("   "));
    }

    @Test
    void parsesVerseLabels() {
        assertEquals(new VerseLabel("1/3Kgs", 2, "46"), VerseLabel.parse("1/3Kgs 2:46"));
        assertEquals(new VerseLabel("Exod", 28, "29a"), VerseLabel.parse("Exod 28:29a"));
        assertEquals(29, VerseLabel.parse("Exod 28:29a").verseNumber());
        assertEquals(new VerseLabel("Obad", 1, "3"), VerseLabel.parse("Obad 3")); // one-chapter book
        assertNull(VerseLabel.parse("Od "));
        assertNull(VerseLabel.parse("B/R)$YT\tE)N"));
    }

    @Test
    void matchesByLongestCommonSubsequence() {
        List<String> catss = List.of("A", "B", "X", "C", "D");
        List<String> tahot = List.of("A", "C", "B", "C", "D", "E");
        // A-A, B-B, C-C(second), D-D; X has no partner.
        assertArrayEquals(new int[]{0, 2, -1, 3, 4}, LxxAlignment.match(catss, tahot));
        assertArrayEquals(new int[]{-1}, LxxAlignment.match(List.of("Q"), List.of()));
    }

    @Test
    void normalizesRahlfsFields() {
        assertEquals("G0746", LxxImporter.strongs("G746"));
        assertEquals("G1722", LxxImporter.strongs(" G1722 "));
        assertNull(LxxImporter.strongs(""));
        assertEquals("origin; beginning", LxxImporter.gloss("origin;<br>beginning"));
        assertNull(LxxImporter.gloss(" "));
    }
}
