package com.biblestudy.data;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import static org.assertj.core.api.Assertions.assertThat;

class GreekLexiconImporterTest {

    /** The real file's shape: a DOCTYPE with an internal subset, then entries. */
    private static final String XML = """
            <?xml version='1.0' encoding='utf-8' standalone='yes'?>
            <!DOCTYPE strongsdictionary [
               <!ELEMENT strongsdictionary (prologue, entries) >
               <!ATTLIST entry strongs CDATA #REQUIRED >
             ]>
            <strongsdictionary><prologue>Public Domain</prologue><entries><entry strongs="00002">
             <strongs>2</strongs>   <greek BETA="*)AARW/N" unicode="Ἀαρών" translit="Aarṓn"/>   <pronunciation strongs="ah-ar-ohn'"/>
             <strongs_derivation>of Hebrew origin (<strongsref language="HEBREW" strongs="0175"/>);</strongs_derivation><strongs_def> Aaron, the brother of Moses</strongs_def><kjv_def>:--Aaron.</kjv_def>
            <see language="HEBREW" strongs="0175"/>
            </entry><entry strongs="03551">
             <strongs>3551</strongs>   <greek BETA="NO/MOS" unicode="νόμος" translit="nómos"/>   <pronunciation strongs="nom'-os"/>
             <strongs_derivation>from a primary <greek BETA="NE/MW" unicode="νέμω" translit="némō"/> (to parcel out);</strongs_derivation><strongs_def> law</strongs_def><kjv_def>:--law, X truly.</kjv_def>
            </entry></entries></strongsdictionary>
            """;

    @Test
    void genitiveCaseThatMeantGenerallyIsPutBack() {
        assertThat(GreekLexiconImporter.generally("law (prescriptive usage), genitive case (regulation)"))
                .isEqualTo("law (prescriptive usage), generally (regulation)");
        assertThat(GreekLexiconImporter.generally("a judge (genitive case or specially)")).isEqualTo("a judge (generally or specially)");
        assertThat(GreekLexiconImporter.generally("to ask (in genitive case)")).isEqualTo("to ask (in general)");
        assertThat(GreekLexiconImporter.generally("an altar (special or genitive case, literal)"))
                .isEqualTo("an altar (special or general, literal)");
        assertThat(GreekLexiconImporter.generally("i.e. (with the genitive case) of place")).isEqualTo("i.e. (with the genitive case) of place");
        assertThat(GreekLexiconImporter.generally("near; i.e. (with genitive case) from beside"))
                .isEqualTo("near; i.e. (with genitive case) from beside");
    }

    @Test
    void readsEntriesDespiteTheDoctype() throws Exception {
        Document doc = GreekLexiconImporter.parse(XML);
        assertThat(doc.getElementsByTagName("entry").getLength()).isEqualTo(2);
    }

    @Test
    void entryHasOriginMeaningKjvAndLinks() throws Exception {
        Element aaron = (Element) GreekLexiconImporter.parse(XML).getElementsByTagName("entry").item(0);
        String html = GreekLexiconImporter.entry(aaron);
        assertThat(html)
                .contains("<span class=\"grk\" lang=\"grc\">Ἀαρών</span> <span class=\"translit\">Aarṓn</span>")
                .contains("(ah-ar-ohn')")
                .contains("<span class=\"def-label\">Origin</span> of Hebrew origin (<a href=\"/strongs/H175\">H175</a>);")
                .contains("<span class=\"def-label\">Meaning</span> Aaron, the brother of Moses")
                .contains("<span class=\"def-label\">In the KJV</span> Aaron.</p>")
                .contains("<span class=\"def-label\">See also</span> <a href=\"/strongs/H175\">H175</a>")
                .doesNotContain(":--")
                .doesNotContain("def-note");

        Element law = (Element) GreekLexiconImporter.parse(XML).getElementsByTagName("entry").item(1);
        assertThat(GreekLexiconImporter.entry(law))
                .contains("from a primary <span class=\"grk\" lang=\"grc\">νέμω</span> <span class=\"translit\">némō</span>")
                .contains("X marks a rendering");
    }
}
