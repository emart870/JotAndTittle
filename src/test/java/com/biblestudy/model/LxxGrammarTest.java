package com.biblestudy.model;

import com.biblestudy.model.LxxGrammar.Part;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LxxGrammarTest {

    private static Part one(String code) {
        return one(code, null);
    }

    private static Part one(String code, String lemma) {
        List<Part> parts = LxxGrammar.parse(code, lemma);
        assertEquals(1, parts.size());
        return parts.get(0);
    }

    @Test
    void verbs() {
        Part p = one("V.AAI3S");
        assertEquals("Verb Aorist Active Indicative 3rd Singular", p.phrase());
        assertEquals("V-AAI-3S", p.robinson());

        assertEquals("V-AAN", one("V.AAN").robinson());
        assertEquals("V-AAP-NSM", one("V.AAPNSM").robinson());
        assertEquals("Verb Aorist Active Participle Nominative Singular Masculine", one("V.AAPNSM").phrase());
        assertEquals("V-RPI-1S", one("V.XPI1S").robinson()); // perfect is R in New Testament codes
        assertEquals("V-LAI-3S", one("V.YAI3S").robinson()); // pluperfect is L
        assertEquals("V-AAM-2S", one("V.AAD2S").robinson()); // imperative is M
    }

    @Test
    void nounsArticlesAndAdjectives() {
        assertEquals("N-DSF", one("N.DSF").robinson());
        assertEquals("Noun Dative Singular Feminine", one("N.DSF").phrase());
        assertEquals("T-NSM", one("RA.NSM").robinson());
        assertEquals("A-ASM-C", one("A.ASMC").robinson());
        assertEquals("Adjective Accusative Singular Masculine Comparative", one("A.ASMC").phrase());
        assertEquals("N-PRI", one("N").robinson()); // indeclinable, mostly names
        assertEquals("Noun Singular Feminine", one("N.SF").phrase()); // no case given
    }

    @Test
    void wordsWithoutInflection() {
        assertEquals("CONJ", one("C").robinson());
        assertEquals("PREP", one("P").robinson());
        assertEquals("ADV", one("D").robinson());
        assertEquals("PRT", one("X").robinson());
        assertEquals("INJ", one("I").robinson());
    }

    @Test
    void personalPronounsUseTheLemmaForPerson() {
        assertEquals("P-1GS", one("RP.GS", "ἐγώ").robinson());
        assertEquals("P-2DP", one("RP.DP", "σύ").robinson());
        assertEquals("P-ASM", one("RP.ASM", "αὐτός").robinson());
    }

    @Test
    void crasisIsTwoParts() {
        List<Part> parts = LxxGrammar.parse("C+RP.NS", "ἐγώ");
        assertEquals(2, parts.size());
        assertEquals("Conjunction", parts.get(0).phrase());
        assertEquals("P-1NS", parts.get(1).robinson());
    }

    @Test
    void oddCodesStillGiveAPhrase() {
        assertTrue(LxxGrammar.parse("", null).isEmpty());
        assertNull(one("A.B").robinson());
        assertEquals("Adjective", one("A.B").phrase());
        assertEquals("Numeral Nominative Dual Masculine", one("M.NDM").phrase());
    }
}
