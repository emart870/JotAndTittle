package com.biblestudy.web;

import com.biblestudy.model.Books;
import com.biblestudy.repo.BibleRepository;
import com.biblestudy.repo.WordForms;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** A word's forms on its Strong's page: what the address picks, the list at the side, and the lines of a verse. */
class FormsViewTest {

    private static WordForms.Form form(int id, String spelling, String code, String time, int count, String... facts) {
        List<WordForms.Fact> list = new java.util.ArrayList<>();
        for (int i = 0; i < facts.length; i += 2) {
            list.add(new WordForms.Fact(facts[i], facts[i + 1], facts[i + 1], null));
        }
        return new WordForms.Form(id, spelling, "x", code, code, list, "", time, null, List.of(), count);
    }

    /** ἀγαπάω: loved (John 3:16, 13:1, Romans 9:13), and ἀγαπᾶτε as a command (John 13:34) and as a fact (Luke 11:43). */
    private static final WordForms.Word WORD = new WordForms.Word("G0025", "G25", "ἀγαπάω", "agapaō", "to love", "grc", "nt", Map.of("nt", 5), 5,
            List.of(form(0, "ἠγάπησεν", "V-AAI-3S", "past", 2, "Tense", "Aorist", "Voice", "Active", "Person", "3rd", "Number", "Singular"),
                    form(1, "ἠγάπησα", "V-AAI-1S", "past", 1, "Tense", "Aorist", "Voice", "Active", "Person", "1st", "Number", "Singular"),
                    form(2, "ἀγαπᾶτε", "V-PAM-2P", "command", 1, "Tense", "Present", "Voice", "Active", "Person", "2nd", "Number", "Plural"),
                    form(3, "ἀγαπᾶτε", "V-PAI-2P", "present", 1, "Tense", "Present", "Voice", "Active", "Person", "2nd", "Number", "Plural")),
            List.of(new WordForms.BookRef("Luk", "Luke"), new WordForms.BookRef("Jhn", "John"), new WordForms.BookRef("Rom", "Romans")),
            List.of(new int[] {3, 0, 11, 43, 0}, new int[] {0, 1, 3, 16, 0}, new int[] {0, 1, 13, 1, 0}, new int[] {2, 1, 13, 34, 0}, new int[] {1, 2, 9, 13, 0}),
            List.of("x"));

    private static FormsView view(String form, String grammar, String kind) {
        return new FormsView(WORD, new StrongsLink("G25", false, form, grammar, kind));
    }

    @Test
    void picksASpellingOneOfItsGrammarsOrAKind() {
        assertThat(view(null, null, null).places(null, null)).hasSize(5);
        assertThat(view("ἠγάπησεν", null, null).places(null, null)).containsExactly(1, 2);
        assertThat(view("ἀγαπᾶτε", null, null).places(null, null)).containsExactly(0, 3);
        assertThat(view("ἀγαπᾶτε", "V-PAM-2P", null).places(null, null)).containsExactly(3);
        assertThat(view(null, null, "time:past").places(null, null)).containsExactly(1, 2, 4);
        assertThat(view(null, null, "time:past").places(Books.find("Jhn").orElseThrow(), 13)).containsExactly(2);
        assertThat(view(null, null, "time:past").byBook()).extracting(BibleRepository.BookCount::count).containsExactly(2, 1);
    }

    @Test
    void whatTheWordDoesNotHaveIsEveryForm() {
        for (FormsView v : List.of(view("λόγος", null, null), view(null, null, "time:never"), view(null, null, "past"))) {
            assertThat(v.isEveryForm()).isTrue();
            assertThat(v.places(null, null)).hasSize(5);
            assertThat(v.link().url()).isEqualTo("/strongs/G25");
        }
        // a grammar the spelling doesn't have: the spelling
        assertThat(view("ἀγαπᾶτε", "V-AAI-3S", null).places(null, null)).hasSize(2);
    }

    @Test
    void onlyATimeIsUsually() {
        assertThat(view(null, null, "time:past").getKind()).isEqualTo("Past (usually)");
        assertThat(view(null, null, "time:past").getKindNote()).isEqualTo("Written in 2 ways.");
        assertThat(view(null, null, "time:command").getKind()).isEqualTo("Command");
    }

    @Test
    void listsTheKindsAndTheSpellingsWithTheirCounts() {
        List<FormsView.Group> groups = view("ἀγαπᾶτε", null, null).getGroups();
        assertThat(groups).extracting(FormsView.Group::title).containsExactly(null, "By when it happens", "The 3 ways it is written");
        assertThat(groups.get(1).rows()).extracting(FormsView.Row::name).containsExactly("Past", "Present", "Command");
        assertThat(groups.get(2).rows()).extracting(FormsView.Row::name).containsExactly("ἠγάπησεν", "ἀγαπᾶτε", "ἠγάπησα");
        assertThat(groups.get(2).rows()).extracting(FormsView.Row::count).containsExactly("2", "2", "1");
        assertThat(groups.get(2).rows()).extracting(FormsView.Row::on).containsExactly(false, true, false);
        assertThat(groups.get(2).rows().get(1).note()).endsWith("2 grammars");
        assertThat(view("ἀγαπᾶτε", null, null).getWays()).hasSize(2);
    }

    @Test
    void saysAFormInPlainWords() {
        assertThat(FormsView.plain(WORD.forms().get(0))).isEqualTo("Past · he, she or it");
        assertThat(FormsView.plain(WORD.forms().get(2))).isEqualTo("Command · you (more than one)");
        assertThat(FormsView.plain(form(0, "ἀγάπην", "N-ASF", null, 1, "Case", "Accusative", "Number", "Singular"))).isEqualTo("The object · one");
        assertThat(FormsView.plain(form(0, "x", "HVNp3fs", "past", 1, "Stem", "Niphal", "Person", "3rd", "Gender", "Feminine", "Number", "Singular")))
                .isEqualTo("Past · Niphal stem · she or it");
    }

    @Test
    void aLineShowsTheWordsAroundTheWord() {
        List<WordForms.VerseWord> words = List.of(new WordForms.VerseWord("אֶת־", null, "<obj.>", false),
                new WordForms.VerseWord("מֶלֶךְ", null, "king", true), new WordForms.VerseWord("בָּבֶל", null, "of Babylon", false));
        assertThat(FormsView.line(words, 0, 1, 3, WordForms.VerseWord::original)).isEqualTo(new FormsView.Line("אֶת־", "מֶלֶךְ", " בָּבֶל"));
        FormsView v = view(null, null, null);
        assertThat(FormsView.line(words, 0, 1, 3, w -> v.gloss(w.gloss(), w.hit()))).isEqualTo(new FormsView.Line("", "king", " of Babylon"));
        assertThat(FormsView.line(words, 1, 1, 2, WordForms.VerseWord::original)).isEqualTo(new FormsView.Line("…\u00a0", "מֶלֶךְ", " \u00a0…"));
        // the word itself keeps its English, also where the translation has none
        assertThat(v.gloss("<the>", true)).isEqualTo("the");
    }

    @Test
    void theAddressKeepsTheForms() {
        StrongsLink link = StrongsLink.all("G25", true).withKind("Case:Dative");
        assertThat(link.url(Books.find("Gen").orElseThrow(), 3)).isEqualTo("/strongs/G25?kind=Case%3ADative&book=Gen&chapter=3&text=lxx");
        assertThat(StrongsLink.all("H430", false).withForm("אֵל", null).url()).startsWith("/strongs/H430?form=%D7%90");
        assertThat(link.everyForm().url()).isEqualTo("/strongs/G25?text=lxx");
    }
}
