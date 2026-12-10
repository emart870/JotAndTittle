package com.biblestudy.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class GrammarMeaningTest {

    /** The meaning with each coloured piece in brackets: "[pos:an action] [tense:that happened ...]". */
    private static String marked(String code, String parsing) {
        return new GrammarCode(code, parsing, "", null, null).explained().stream()
                .map(s -> s.slot() == null ? s.text() : "[" + s.slot() + ":" + s.text() + "]")
                .collect(Collectors.joining());
    }

    @Test
    void greekVerb() {
        assertThat(marked("V-AAI-3S", "Function=Verb; Tense=Aorist; Voice=Active; Mood=Indicative; Person=3rd; Number=Singular"))
                .isEqualTo("[pos:an action] [tense:that happened, as a simple event ('did')], [mood:stated as a fact], "
                        + "[voice:done by] [number:one person or thing] [person:being talked about (he, she or it)]");
        assertThat(marked("V-PAP-NSM", "Function=Verb; Tense=Present; Voice=Active; Form=Participle; Case=Nominative; Number=Singular; Gender=Masculine"))
                .isEqualTo("[pos:an action] [mood:as an '-ing' word (describing someone or something)], "
                        + "[tense:as something ongoing ('keep doing')], [voice:done by] [number:one] [gender:male person or thing] "
                        + "[case:that is the subject (who or what the sentence is about)]");
        assertThat(marked("V-PNI-3S", "Function=Verb; Tense=Present; Voice=Middle or Passive Deponent; Mood=Indicative; Person=3rd; Number=Singular"))
                .endsWith(", [voice:with a middle or passive form but an active meaning]");
    }

    @Test
    void greekNounsAndPronouns() {
        assertThat(marked("N-NSF", "Function=Noun; Case=Nominative; Number=Singular; Gender=Feminine"))
                .isEqualTo("a word for [number:one] [gender:female] [pos:person or thing] [case:that is the subject (who or what the sentence is about)]");
        assertThat(marked("P-1GS", "Function=Personal pronoun; Person=1st Person; Case=Genitive; Number=Singular"))
                .isEqualTo("[pos:a word standing in for] [number:one person] [person:speaking or writing (I, me)] "
                        + "[case:that something belongs to or comes from ('of')]");
        assertThat(marked("S-1SNSM", "Function=Possessive pronoun; Person=1st Person; Case=Nominative; Number=Singular; Gender=Masculine"))
                .isEqualTo("[pos:a word showing whose something is], [person:belonging to the person or people speaking (my, our)], "
                        + "describing [number:one] [gender:male person or thing] [case:that is the subject (who or what the sentence is about)]");
        assertThat(marked("N-NSM-P", "Function=Noun; Case=Nominative; Number=Singular; Gender=Masculine; Name type=Individual"))
                .endsWith(", [extra:the name of a person]");
        assertThat(marked("CONJ", "Function=Conjunction")).isEqualTo("[pos:a joining word ('and', 'but', 'or')]");
    }

    @Test
    void hebrew() {
        assertThat(marked("HVqp3ms", "Function=Verb ; Stem=Qal (hence Action=Simple; Voice=Active); "
                + "Form=Perfect (hence Tense=Past/present; Mood=Indicative); Person=Third; Gender=Masculine; Number=Singular"))
                .isEqualTo("[pos:an action] [voice:with its plain, everyday meaning (nothing added)], "
                        + "[tense:as a finished action (usually past: 'did')], [voice:done by] "
                        + "[number:one] [gender:male person or thing] [person:being talked about (he)]");
        assertThat(marked("HNcfsa", "Function=Noun ; Form=Common ; Gender=Feminine; Number=Singular; State=Absolute"))
                .isEqualTo("a word for [number:one] [gender:female] [pos:person or thing] "
                        + "[type:(an ordinary noun, not a name)], [case:complete on its own (just 'king', not 'king of …')]");
        assertThat(marked("HTd", "Function=Particle ; Form=Definite article (Hebrew)"))
                .isEqualTo("[pos:a small word] [type:meaning 'the' (pointing to a specific person or thing)]");
        assertThat(marked("HSp3ms", "Function=Suffix ; Form=Personal ; Person=Third; Gender=Masculine; Number=Singular"))
                .isEqualTo("[pos:an ending joined to the word], [type:standing in for] [number:one] [gender:male person or thing] "
                        + "[person:being talked about (him, his)]");
    }

    @Test
    void placeNamesAndMiddleVoice() {
        assertThat(marked("HNpl", "Function=Noun ; Form=Proper ; Gender=Location"))
                .isEqualTo("[pos:a word for] [gender:a place] [type:(a name)]");
        assertThat(marked("V-AMI-3S", "Function=Verb; Tense=Aorist; Voice=Middle; Mood=Indicative; Person=3rd; Number=Singular"))
                .endsWith("[voice:done by] [number:one person or thing] [person:being talked about (he, she or it)], "
                        + "[voice:for or to themselves]");
    }

    @Test
    void lxxCodeWithoutANewTestamentCode() {
        LxxGrammar.Part p = LxxGrammar.parse("A.NSMC", null).get(0);
        assertThat(marked(p.code(), p.parsing()))
                .isEqualTo("[pos:describing] [number:one] [gender:male person or thing] "
                        + "[case:that is the subject (who or what the sentence is about)], [extra:comparing ('more …')]");
    }

    @Test
    void noParsingNoSentence() {
        assertThat(new GrammarCode("X", null, "x", "<b>meaning</b>", null).explained()).isEmpty();
    }

    // ---------------------------------------------------------------- every code in the database

    static boolean database() {
        return Files.exists(Path.of("data/bible.db"));
    }

    /** Every piece of every grammar code (Hebrew, Greek, and the LXX's own codes) has words in its meaning. */
    @Test
    @EnabledIf("database")
    void everyPieceOfEveryCodeIsExplained() throws IOException {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:sqlite:data/bible.db"));
        List<GrammarCode> codes = new ArrayList<>(jdbc.query("SELECT code, parsing, phrase FROM grammar",
                (rs, i) -> new GrammarCode(rs.getString(1), rs.getString(2), rs.getString(3), null, null)));
        Map<String, GrammarCode> lxx = new TreeMap<>();
        jdbc.query("SELECT DISTINCT grammar, lemma FROM lxx_words", rs -> {
            for (LxxGrammar.Part p : LxxGrammar.parse(rs.getString(1), rs.getString(2))) {
                lxx.putIfAbsent(p.code(), new GrammarCode(p.code(), p.parsing(), p.phrase(), null, null));
            }
        });
        codes.addAll(lxx.values());

        List<String> missing = new ArrayList<>();
        StringBuilder report = new StringBuilder();
        for (GrammarCode g : codes) {
            GrammarMeaning.unexplained(g).forEach(f -> missing.add(g.code() + " " + f.label()));
            report.append(g.code()).append(" | ").append(marked(g.code(), g.parsing())).append('\n');
        }
        Files.createDirectories(Path.of("target"));
        Files.writeString(Path.of("target/grammar-meanings.txt"), report, StandardCharsets.UTF_8);
        assertThat(missing).isEmpty();
    }
}
