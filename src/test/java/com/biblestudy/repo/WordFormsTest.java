package com.biblestudy.repo;

import com.biblestudy.model.GrammarCode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WordFormsTest {

    private static GrammarCode code(String parsing) {
        return new GrammarCode("X", parsing, null, null, null);
    }

    @Test
    void writesAGreekFormAsItStandsOnItsOwn() {
        assertThat(WordForms.spelling("Ἠγάπησεν,", false, false)).isEqualTo("ἠγάπησεν");
        // the accent before another word, and the second one before a small word
        assertThat(WordForms.spelling("θεὸς", false, false)).isEqualTo("θεός");
        assertThat(WordForms.spelling("ἀγάπησόν", false, false)).isEqualTo("ἀγάπησον");
        assertThat(WordForms.spelling("ἀγαπᾷ·", false, false)).isEqualTo("ἀγαπᾷ");
        // a name keeps its capital
        assertThat(WordForms.spelling("Ἰησοῦς.", false, true)).isEqualTo("Ἰησοῦς");
    }

    @Test
    void writesAHebrewFormWithoutTheChantMarks() {
        assertThat(WordForms.spelling("מֶֽלֶךְ־", true, false)).isEqualTo("מֶלֶךְ");
        assertThat(WordForms.spelling("יֹּ֣אמֶר", true, false)).isEqualTo("יֹּאמֶר");
        // nor the marks of a new section after a verse, but a word's own last letter stays
        assertThat(WordForms.spelling("מֶּֽלֶךְ׃ ס", true, false)).isEqualTo("מֶּלֶךְ");
        assertThat(WordForms.spelling("אֶחָֽד׃ פ", true, false)).isEqualTo("אֶחָד");
        assertThat(WordForms.spelling("סֽוּס׃", true, false)).isEqualTo("סוּס");
    }

    @Test
    void saysWhenAVerbUsuallyHappens() {
        assertThat(WordForms.time(code("Function=Verb; Tense=2nd Aorist; Voice=Active; Mood=Indicative; Person=3rd; Number=Singular"))).isEqualTo("past");
        assertThat(WordForms.time(code("Function=Verb; Tense=2nd Pluperfect; Voice=Active; Mood=Indicative; Person=3rd; Number=Singular"))).isEqualTo("past");
        assertThat(WordForms.time(code("Function=Verb; Tense=Perfect; Voice=Active; Mood=Indicative; Person=3rd; Number=Singular"))).isEqualTo("perfect");
        // an aorist is past only as a statement of fact
        assertThat(WordForms.time(code("Function=Verb; Tense=Aorist; Voice=Active; Mood=Subjunctive; Person=1st; Number=Plural"))).isEqualTo("wish");
        assertThat(WordForms.time(code("Function=Verb; Tense=Aorist; Voice=Active; Form=Infinitive"))).isNotEqualTo("past");
        assertThat(WordForms.time(code("Function=Noun; Case=Nominative; Number=Singular; Gender=Feminine"))).isNull();
    }

    @Test
    void groupsVariantsOfOneTenseVoiceAndPerson() {
        assertThat(WordForms.facts(code("Function=Verb; Tense=2nd Aorist; Voice=Middle Deponent; Mood=Indicative; Person=3rd; Number=Singular")))
                .extracting(WordForms.Fact::value).containsExactly("Verb", "Aorist", "Middle", "Indicative", "3rd", "Singular");
    }

    @Test
    void takesTheTranslatorsWordsOutOfTheEnglish() {
        assertThat(WordForms.english("[the] king of")).isEqualTo("king of");
        assertThat(WordForms.english("‘You will love,")).isEqualTo("You will love");
        assertThat(WordForms.english("<the>")).isNull();
        assertThat(WordForms.english(null)).isNull();
    }
}
