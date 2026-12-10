package com.biblestudy.data;

import com.biblestudy.repo.EnglishHighlight;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BsbTagsTest {

    private static final String GEN_1_4 = "And God saw that the light was good, and He separated the light from the darkness.";

    @Test
    void phrasesAreFoundInOrderInTheVerse() {
        // As in the BSB tables: brackets for added words, ". . ." and "-" for words with no English of their own.
        String tags = BsbTags.tags(GEN_1_4, List.of(
                new BsbTags.Phrase("H7200", "And  saw"),
                new BsbTags.Phrase("H0430", "God"),
                new BsbTags.Phrase("H0853", "-"),
                new BsbTags.Phrase("H0216", "that the light"),
                new BsbTags.Phrase("H2896", "[was] good"),
                new BsbTags.Phrase("H0914", "and [He] separated"),
                new BsbTags.Phrase("H0996", ". . ."),
                new BsbTags.Phrase("H0216", "the light"),
                new BsbTags.Phrase("H2822", "from . . . the darkness")));
        assertThat(EnglishHighlight.html(GEN_1_4, tags, "H0216", null))
                .isEqualTo("And God saw <b>that the light</b> was good, and He separated <b>the light</b> from the darkness.");
        assertThat(EnglishHighlight.html(GEN_1_4, tags, "H0430", null)).startsWith("And <b>God</b> saw");
        assertThat(EnglishHighlight.html(GEN_1_4, tags, "H2896", null)).contains("<b>was good</b>");
    }

    @Test
    void strongsNumbersArePadded() {
        assertThat(BsbTags.strongs("Greek", "26")).isEqualTo("G0026");
        assertThat(BsbTags.strongs("Hebrew", "430")).isEqualTo("H0430");
        assertThat(BsbTags.strongs("Aramaic", "")).isNull();
    }

    @Test
    void withoutTagsTheGlossIsMatched() {
        assertThat(EnglishHighlight.html("He loved her, for love is strong.", null, "G0026", "love"))
                .isEqualTo("He <b>loved</b> her, for <b>love</b> is strong.");
        assertThat(EnglishHighlight.html("In the beginning", null, "G0746", "origin; beginning"))
                .isEqualTo("In the <b>beginning</b>");
        assertThat(EnglishHighlight.html("A & B <c>", null, "G0001", null)).isEqualTo("A &amp; B &lt;c&gt;");
    }
}
