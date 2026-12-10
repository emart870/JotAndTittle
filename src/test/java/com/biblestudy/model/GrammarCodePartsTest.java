package com.biblestudy.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GrammarCodePartsTest {

    private static List<String> parts(String code, String parsing, String phrase) {
        return new GrammarCode(code, parsing, phrase, null, null).parts().stream()
                .map(p -> p.title() + ": " + p.words()).toList();
    }

    @Test
    void greekVerbsAndParticiples() {
        assertThat(parts("V-AAI-3S",
                "Function=Verb; Tense=Aorist; Voice=Active; Mood=Indicative; Person=3rd; Number=Singular", ""))
                .containsExactly("Part of Speech: Verb", "Tense: Aorist", "Voice: Active", "Mood: Indicative",
                        "Person: 3rd", "Number: Singular");
        assertThat(parts("V-PAP-NSM",
                "Function=Verb; Tense=Present; Voice=Active; Form=Participle; Case=Nominative; Number=Singular; Gender=Masculine", ""))
                .containsExactly("Part of Speech: Verb", "Tense: Present", "Voice: Active", "Mood: Participle",
                        "Case: Nominative", "Number: Singular", "Gender: Masculine");
    }

    @Test
    void greekExtrasAndOddCodes() {
        assertThat(parts("N-GSF-L", "Function=Noun; Case=Genitive; Number=Singular; Gender=Feminine; Name type=Location", ""))
                .endsWith("Gender: Feminine", "Extra: Location");
        assertThat(parts("S-1SGSN", "Function=Possessive pronoun; Person=1st Person; Case=Genitive; Number=Singular; Gender=Neuter", ""))
                .containsExactly("Part of Speech: Possessive pronoun", "Person: 1st Person", "Case: Genitive",
                        "Number: Singular", "Gender: Neuter");
        assertThat(parts("PRT-N", "Function=Negative Particle; Extra=Negative; Extra=Negative", ""))
                .containsExactly("Part of Speech: Negative Particle", "Extra: Negative");
        assertThat(parts("N-PRI", "Function=Indeclinable Proper Noun; Indeclinable=", ""))
                .containsExactly("Part of Speech: Indeclinable Proper Noun");
        assertThat(parts("CONJ", "Function=Conjunction", "")).containsExactly("Part of Speech: Conjunction");
    }

    @Test
    void hebrewVerb() {
        assertThat(parts("HVqp3ms", "Function=Verb ; Stem=Qal (hence Action=Simple; Voice=Active); "
                + "Form=Perfect (hence Tense=Past/present; Mood=Indicative); Person=Third; Gender=Masculine; Number=Singular", ""))
                .containsExactly("Part of Speech: Verb", "Stem: Qal (Simple, Active)",
                        "Form: Perfect (Past/present, Indicative)", "Person: Third", "Gender: Masculine",
                        "Number: Singular");
    }

    @Test
    void hebrewNounsAndParticles() {
        assertThat(parts("HNcfsa", "Function=Noun ; Form=Common ; Gender=Feminine; Number=Singular; State=Absolute", ""))
                .containsExactly("Part of Speech: Noun", "Type: Common", "Gender: Feminine", "Number: Singular",
                        "State: Absolute");
        assertThat(parts("HTd", "Function=Particle ; Form=Definite article (Hebrew)", ""))
                .containsExactly("Part of Speech: Particle", "Type: Definite article (Hebrew)");
        assertThat(parts("HR", "Function=Preposition", "")).containsExactly("Part of Speech: Preposition");
    }

    @Test
    void noParsingIsOneUntitledLine() {
        assertThat(parts("V.XYZ", null, "Verb (unknown form)")).containsExactly("null: Verb (unknown form)");
    }
}
