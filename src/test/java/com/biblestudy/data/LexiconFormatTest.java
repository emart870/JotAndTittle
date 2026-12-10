package com.biblestudy.data;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class LexiconFormatTest {

    @Test
    void greekEntryIsLaidOutBySense() {
        String raw = "<b>ἀγάπη</b>, -ης, ἡ <BR /> [in LXX for אַהֲבָה ;] <BR /> <b>love, goodwill</b>. In NT, <BR />"
                + "__1. <b>Of men's love</b>: <BR />__(a) to one another, <a href=\"/verse/Jhn/13/35\">Jhn.13:35;</a>"
                + " <BR /> __(b) to God. <BR /> __2. <b>Of divine love</b>; <BR />"
                + "<re><i>SYN.</i>: φιλία. ἀ. is love which chooses.</re> (AS)";
        String html = GreekDefinition.format(raw);
        assertThat(html).contains("<p class=\"def-head\"><b>ἀγάπη</b>, -ης, ἡ</p>")
                .contains("<p class=\"def-lxx\"><span class=\"def-label\">In the LXX</span> for אַהֲבָה</p>")
                .contains("<p class=\"def-intro\"><b>love, goodwill</b>. In NT,</p>")
                .contains("<div class=\"def-sense level-0\"><span class=\"sense-n\">1.</span>")
                .contains("<div class=\"def-sense level-1\"><span class=\"sense-n\">(a)</span>")
                .contains("<span class=\"def-label\">Synonyms</span> φιλία.")
                .contains("Abbott-Smith")
                .doesNotContain("__").doesNotContain("(AS)").doesNotContain("<re>").doesNotContain("BR");
    }

    @Test
    void romanNumeralsAreTheOuterLevel() {
        String html = GreekDefinition.format("<b>λόγος</b> <BR /> __I. Of speech. <BR />__1. <b>a word</b> <BR /> "
                + "__II. Of thought. <BR />__1. <b>reason</b>, <BR />__(a) <b>the mind</b> (AS)");
        assertThat(html).contains("level-0\"><span class=\"sense-n\">I.</span>")
                .contains("level-1\"><span class=\"sense-n\">1.</span>")
                .contains("level-2\"><span class=\"sense-n\">(a)</span>");
    }

    @Test
    void middleLiddellEntriesWithoutMarkers() {
        String html = GreekDefinition.format("1. <b>slices cut from the thighs </b>, (Homer) <br>2. = μηροί, "
                + "<b>the thighs </b>, (Bion) (ML)");
        assertThat(html).contains("<span class=\"sense-n\">1.</span>").contains("<span class=\"sense-n\">2.</span>")
                .contains("Liddell");
        assertThat(GreekDefinition.format("to work silver")).contains("to work silver");
    }

    @Test
    void bdbEntryHasSensesStemsAndCount() throws Exception {
        Element entry = xml("<entry id=\"a.bh.aa\" type=\"root\"><w>אָהֵב</w> 216 <pos>vb</pos>. <def>love</def>"
                + "<sense><stem>Qal</stem><sense n=\"1\">human love</sense></sense>"
                + "<sense><stem>Niph</stem>. <asp>Pt</asp>. <def>lovely</def></sense>"
                + "<status p=\"12\">base</status></entry>");
        String html = new HebrewLexiconImporter(null, java.nio.file.Path.of(".")).bdbEntry(entry);
        assertThat(html).contains("<span class=\"heb\" lang=\"he\">אָהֵב</span> <span class=\"bdb-count\"")
                .contains(">216×</span>")
                .contains("<span class=\"pos\" title=\"vb\">verb</span>")
                .contains("<span class=\"stem\">Qal</span> <span class=\"stem-note\">(simple action)</span>")
                .contains("<span class=\"stem\">Niphal</span>")
                .contains("<span class=\"sense-n\">1.</span>")
                .doesNotContain("base");
    }

    @Test
    void strongsEntryHasOriginMeaningAndKjv() throws Exception {
        Element entry = xml("<entry id=\"H430\"><w pos=\"n-m\" pron=\"el-o-heem'\" xlit=\"ʼĕlôhîym\">אֱלֹהִים</w>"
                + "<source>plural of <w src=\"H433\">433</w>;</source>"
                + "<meaning><def>gods</def> in the ordinary sense</meaning>"
                + "<usage>angels, × exceeding, God.</usage></entry>");
        String html = HebrewLexiconImporter.strongEntry(entry);
        assertThat(html).contains("noun, masculine")
                .contains("<span class=\"def-label\">Origin</span> plural of <a href=\"/strongs/H433\">H433</a>;")
                .contains("<span class=\"def-label\">Meaning</span> <b>gods</b> in the ordinary sense")
                .contains("<span class=\"def-label\">In the KJV</span> angels")
                .contains("× marks");
    }

    @Test
    void partOfSpeechInPlainEnglish() {
        assertThat(BdbAbbreviations.partOfSpeech("n.pr.m")).isEqualTo("proper name, masculine");
        assertThat(BdbAbbreviations.partOfSpeech("n.[m.]pl")).isEqualTo("noun, masculine, plural");
        assertThat(BdbAbbreviations.partOfSpeech("vb. denom")).isEqualTo("verb, formed from a noun");
    }

    private static Element xml(String text) throws Exception {
        Document d = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
        return d.getDocumentElement();
    }
}
