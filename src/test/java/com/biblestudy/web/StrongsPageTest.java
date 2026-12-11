package com.biblestudy.web;

import com.biblestudy.repo.BibleRepository;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The Strong's page's small text helpers: glosses, Strong's first line, and the order of the dictionaries. */
class StrongsPageTest {

    @Test
    void glossesLoseTheSentencesPunctuation() {
        assertEquals("love", BibleRepository.cleanGlosses("love,"));
        assertEquals("love", BibleRepository.cleanGlosses("love, | love."));
        assertEquals("of love | in love", BibleRepository.cleanGlosses("of love; | in love"));
        assertEquals("[the] brothers’", BibleRepository.cleanGlosses("[the] brothers’,"));
        assertNull(BibleRepository.cleanGlosses(null));
    }

    @Test
    void strongsFirstLineGivesThePronunciationAndIsTakenOut() {
        String greek = "<div class=\"strong-entry\"><p class=\"def-head\"><span class=\"grk\" lang=\"grc\">ἀγάπη</span> "
                + "<span class=\"translit\">agápē</span> <span class=\"pron\" title=\"Pronunciation\">(ag-ah'-pay)</span></p>"
                + "<p>Meaning</p></div>";
        assertEquals("ag-ah'-pay", StrongsController.phonetic(greek));
        assertEquals("<div class=\"strong-entry\"><p>Meaning</p></div>", StrongsController.withoutHead(greek));

        String hebrew = "<div class=\"strong-entry\"><p class=\"def-head\"><span class=\"heb\" lang=\"he\">אֱלֹהִים</span> "
                + "<span class=\"pron\" title=\"Pronunciation\">(el-o-heem')</span> · <span class=\"pos\">noun, masculine</span></p>"
                + "<p>Meaning</p></div>";
        assertEquals("el-o-heem'", StrongsController.phonetic(hebrew));
        assertEquals("<div class=\"strong-entry\"><p class=\"def-head\"><span class=\"pos\">noun, masculine</span></p><p>Meaning</p></div>",
                StrongsController.withoutHead(hebrew));
        assertNull(StrongsController.phonetic(null));
    }

    @Test
    void chapterColumnsShareTheRow() {
        assertEquals("--cols:21;--fixed:41px", Spectrum.chapterWidths(21));
        assertEquals("--cols:150;--fixed:150px", Spectrum.chapterWidths(150));
    }

    @Test
    void longBooksTakeEvenRows() {
        List<Integer> psalms = java.util.stream.IntStream.rangeClosed(1, 150).boxed().toList();
        assertEquals(List.of(50, 50, 50), Spectrum.rows(psalms, 50).stream().map(List::size).toList());
        assertEquals(List.of(33, 33), Spectrum.rows(psalms.subList(0, 66), 50).stream().map(List::size).toList());
        assertEquals(List.of(21), Spectrum.rows(psalms.subList(0, 21), 50).stream().map(List::size).toList());
    }

    @Test
    void dictionariesInTheUsersOrderWithoutStrongs() {
        List<BibleRepository.MoreLexicon> greek = List.of(
                new BibleRepository.MoreLexicon("strongs", "Strong's Greek Dictionary", "s"),
                new BibleRepository.MoreLexicon("thayer", "Thayer's Greek-English Lexicon", "t"));
        assertEquals(List.of("Abbott-Smith", "Thayer's", "From the Hebrew"),
                StrongsController.dictionaries(true, true, greek).stream().map(StrongsController.Dictionary::name).toList());
        List<BibleRepository.MoreLexicon> hebrew = List.of(
                new BibleRepository.MoreLexicon("bdb", "Brown-Driver-Briggs Hebrew Lexicon", "b"),
                new BibleRepository.MoreLexicon("strongs", "Strong's Hebrew Dictionary", "s"));
        assertEquals(List.of("Brown-Driver-Briggs", "LXX Usage"),
                StrongsController.dictionaries(false, true, hebrew).stream().map(StrongsController.Dictionary::name).toList());
    }
}
