package com.biblestudy.data;

import com.biblestudy.model.GrammarCode;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GrammarCodeParserTest {

    /** Same layout as the real TEGMC / TEHMC files, including header text and a stray line between entries. */
    private static final String SAMPLE = String.join("\n",
            "TEGMC - header text",
            "\t* Include any part of this data in software",
            "BRIEF LEXICAL MORPHOLOGY CODES:",
            "G:N-F\tFunction=Noun; Gender=Feminine",
            "",
            "\"1 CODE\"\tGroup#1\tspecific Function",
            "V-AAI-3S\tFunction=Verb; Tense=Aorist; Voice=Active; Mood=Indicative; Person=3rd; Number=Singular",
            "\tVerb Aorist Active Indicative 3rd Singular ",
            "\tan ACTION that happened - by a person or thing being discussed ",
            "\t\"_he/she/it taught _\"",
            "",
            "\tExample: a stray line that belongs to nothing",
            "",
            "HC\tFunction=Conjunction ",
            "\tConjunction",
            "\ta conjunction",
            "\t\"giving to rich _and_ poor\": \"and\"",
            "",
            "HNcfsa\tFunction=Noun ; Form=Common ; Gender=Feminine; Number=Singular; State=Absolute",
            "\t\"Noun (Singular Feminine, Absolute)\"",
            "\t\"a reference to a female PERSON OR THING\" ",
            "\tExample: a (female) person (or thing)",
            "",
            "HVqp3ms\tFunction=Verb ; Stem=Qal (hence Action=Simple; Voice=Active); Form=Perfect; Person=Third",
            "");

    private static Map<String, GrammarCode> parse() throws IOException {
        return GrammarCodeParser.parse(new BufferedReader(new StringReader(SAMPLE)));
    }

    @Test
    void readsGreekEntry() throws IOException {
        GrammarCode g = parse().get("V-AAI-3S");
        assertEquals("Verb Aorist Active Indicative 3rd Singular", g.phrase());
        assertEquals("an <strong>action</strong> that happened - by a person or thing being discussed", g.meaning());
        assertEquals("<strong>he/she/it taught</strong>", g.example());
    }

    @Test
    void readsHebrewEntries() throws IOException {
        Map<String, GrammarCode> codes = parse();
        GrammarCode noun = codes.get("HNcfsa");
        assertEquals("Noun (Singular Feminine, Absolute)", noun.phrase());
        assertEquals("a reference to a female <strong>person or thing</strong>", noun.meaning());
        assertEquals("a (female) person (or thing)", noun.example());

        GrammarCode and = codes.get("HC");
        assertEquals("Conjunction", and.phrase());
        assertTrue(and.example().contains("<strong>and</strong>"));
    }

    @Test
    void buildsPhraseWhenFileHasNone() throws IOException {
        GrammarCode verb = parse().get("HVqp3ms");
        assertEquals("Verb Qal Perfect Third", verb.phrase());
        assertNull(verb.meaning());
    }

    @Test
    void skipsBriefLexiconCodesAndHeaders() throws IOException {
        Map<String, GrammarCode> codes = parse();
        assertFalse(codes.containsKey("G:N-F"));
        assertEquals(4, codes.size());
    }
}
