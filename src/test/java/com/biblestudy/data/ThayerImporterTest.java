package com.biblestudy.data;

import com.biblestudy.model.Books;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ThayerImporterTest {

    /** The shapes of the real files: a title, then entries between --- lines. */
    private static final String FILE = """
            # Thayer's Lexicon — G1 to G224

            [← back to contents](README.md) · [project readme](../README.md)

            ---

            ### Ἀαρών — Aarṓn
            `Strong's G2`

            Ἀαρών, indeclinable proper name, אַהֲרֹן, Aaron, the brother of Moses: Luk 1:5; Act 7:40; Heb 5:4.

            ---

            ### ἀγαθουργέω — agathourgéō
            `Strong's G14`

            STRONgS NT 14: ἀγαθουργέωἀγαθουργέω, (ῶ; Act 14:17 L T Tr WH for R ἀγαθοποιῶ.

            ---

            ### ἀγάπη — agápē
            `Strong's G26`

            ἀγάπη, ης, ἡ, a purely Biblical word.

            1. affection, good-will, love: Joh 15:13; 1Co 13:1-4.

            a. of the love of men to men: Mat 24:12.

            2. plural, love-feasts: Jud 1:12; compare Sir 2:3.

            ---

            ### ἀπέχω — apéchō
            `Strong's G568`

            - Original: ἀπέχω

            - Transliteration: Apecho

            - Definition:

            1. have

            a. to hold back, keep off

            2. to be away, absent, distant

            - Origin: from G575 and G2192

            - TDNT entry: 15:48,3

            ---

            [← back to contents](README.md)
            """;

    @Test
    void readsEveryEntryWithItsNumber() {
        List<ThayerImporter.Entry> entries = ThayerImporter.entries(FILE);
        assertThat(entries).extracting(ThayerImporter.Entry::strongs).containsExactly("G0002", "G0014", "G0026", "G0568");
    }

    @Test
    void linksVersesAndMarksTheLanguages() {
        String html = ThayerImporter.entries(FILE).get(0).html();
        assertThat(html).contains("<a href=\"/verse/Luk/1/5\">Luk 1:5</a>")
                .contains("<span class=\"grk\" lang=\"grc\">Ἀαρών</span>")
                .contains("<span class=\"heb\" lang=\"he\" dir=\"rtl\">אַהֲרֹן</span>")
                .doesNotContain("def-note");
    }

    @Test
    void dropsTheStrongsPrefixAndTheDoubledHeadword() {
        String html = ThayerImporter.entries(FILE).get(1).html();
        assertThat(html).doesNotContain("STRONG").startsWith("<div class=\"thayer-entry\"><p><span class=\"grk\" lang=\"grc\">ἀγαθουργέω</span>,")
                .contains("Received Text"); // the edition letters are explained
    }

    @Test
    void sensesAreNestedByTheirMarkers() {
        String html = ThayerImporter.entries(FILE).get(2).html();
        assertThat(html).contains("<div class=\"def-sense level-0\"><span class=\"sense-n\">1.</span>")
                .contains("<div class=\"def-sense level-1\"><span class=\"sense-n\">a.</span>")
                .contains("<a href=\"/verse/Jhn/15/13\">Joh 15:13</a>")
                .contains("<a href=\"/verse/1Co/13/1\">1Co 13:1-4</a>")
                .contains("<a href=\"/verse/Jud/1/12\">Jud 1:12</a>")
                .contains("Sir 2:3").doesNotContain("/verse/Sir"); // the Apocrypha is not in the app
    }

    @Test
    void shortEntriesKeepOnlyTheDefinitionAndOrigin() {
        String html = ThayerImporter.entries(FILE).get(3).html();
        assertThat(html).contains("to hold back, keep off")
                .contains("<span class=\"def-label\">Origin</span> from <a href=\"/strongs/G575\">G575</a>")
                .doesNotContain("Apecho").doesNotContain("TDNT");
    }

    @Test
    void latinRunTogetherWithItsWordIsSplit() {
        assertThat(ThayerImporter.inline("cf. Latinstella; a Latinism")).isEqualTo("cf. Latin stella; a Latinism");
    }

    @Test
    void everyBookAbbreviationIsAnAppBook() {
        ThayerImporter.BOOKS.values().forEach(code -> assertThat(Books.find(code)).as(code).isPresent()
                .get().extracting(b -> b.code()).isEqualTo(code));
    }
}
