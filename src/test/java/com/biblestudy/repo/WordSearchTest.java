package com.biblestudy.repo;

import com.biblestudy.model.PassageFinder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class WordSearchTest {

    @Test
    void eachWordGetsItsOwnColourInTheEnglish() {
        String text = "For God so loved the world";
        String tags = "0,3,G1063;4,7,G2316;8,10,G3779;11,16,G0025;17,20,G3588;21,26,G2889";
        assertThat(EnglishHighlight.htmlTerms(text, tags, List.of("G0025", "G2316"), Map.of()))
                .isEqualTo("For <b class=\"term term-1\">God</b> so <b class=\"term term-0\">loved</b> the world");
        // No tags (the LXX English): matched by the glosses of the words found in the verse
        assertThat(EnglishHighlight.htmlTerms("God loved them", null, List.of("G0025"), Map.of("G0025", "love")))
                .isEqualTo("God <b class=\"term term-0\">loved</b> them");
    }

    @Test
    void labelsARangeOfVerses() {
        assertThat(WordSearchRepository.range(3, "16", 3, "16")).isEqualTo("3:16");
        assertThat(WordSearchRepository.range(3, "14", 3, "16")).isEqualTo("3:14–16");
        assertThat(WordSearchRepository.range(3, "35", 4, "2")).isEqualTo("3:35–4:2");
    }

    static boolean database() {
        return Files.exists(Path.of("data/bible.db"));
    }

    private static WordSearchRepository repo() {
        return new WordSearchRepository(new JdbcTemplate(new DriverManagerDataSource("jdbc:sqlite:data/bible.db")), null);
    }

    @Test
    @EnabledIf("database")
    void hebrewWordsInTheSameVerse() {
        WordSearchRepository repo = repo();
        List<String> terms = List.of("H0430", "H1254"); // God, create
        WordSearchRepository.Found found = repo.find(terms, false, 0);
        assertThat(found.passages()).isNotEmpty();
        List<WordSearchRepository.ResultPassage> shown = repo.show(found.passages(), terms, false);
        assertThat(shown).extracting(WordSearchRepository.ResultPassage::label).contains("Genesis 1:1");
        for (WordSearchRepository.ResultPassage p : shown) {
            assertThat(p.verses()).hasSize(1);
            assertThat(termsIn(p.verses().get(0))).containsExactlyInAnyOrder(0, 1);
        }
    }

    @Test
    @EnabledIf("database")
    void aWiderRangeFindsMoreAndEveryPassageHoldsEveryWord() {
        WordSearchRepository repo = repo();
        List<String> terms = List.of("G0026", "G4102"); // love, faith
        int sameVerse = repo.find(terms, false, 0).passages().size();
        WordSearchRepository.Found near = repo.find(terms, false, 3);
        assertThat(near.passages().size()).isGreaterThan(sameVerse);
        for (PassageFinder.Passage p : near.passages()) {
            assertThat(p.end() - p.start()).isBetween(0, 3);
        }
        for (WordSearchRepository.ResultPassage p : repo.show(near.passages(), terms, false)) {
            Set<Integer> all = new HashSet<>();
            p.verses().forEach(v -> all.addAll(termsIn(v)));
            assertThat(all).as(p.label()).containsExactlyInAnyOrder(0, 1);
            assertThat(p.verses().get(0).hasHits()).as(p.label()).isTrue();
            assertThat(p.verses().get(p.verses().size() - 1).hasHits()).as(p.label()).isTrue();
        }
    }

    @Test
    @EnabledIf("database")
    void greekWordsInTheLxx() {
        WordSearchRepository repo = repo();
        List<String> terms = List.of("G2316", "G2962"); // God, Lord
        WordSearchRepository.Found found = repo.find(terms, true, 0);
        assertThat(found.passages()).isNotEmpty();
        assertThat(found.verseCounts()[0]).isPositive();
        List<WordSearchRepository.ResultPassage> shown = repo.show(found.passages().subList(0, 20), terms, true);
        for (WordSearchRepository.ResultPassage p : shown) {
            assertThat(p.url()).endsWith("?text=lxx");
            assertThat(termsIn(p.verses().get(0))).as(p.label()).containsExactlyInAnyOrder(0, 1);
            assertThat(p.verses().get(0).html()).contains("class=\"term term-");
        }
    }

    @Test
    @EnabledIf("database")
    void matchesPerBook() {
        WordSearchRepository repo = repo();
        List<String> terms = List.of("G0025", "G2889"); // love (verb), world
        List<PassageFinder.Passage> found = repo.find(terms, false, 3).passages();
        List<WordSearchRepository.BookMatches> byBook = repo.byBook(found, false);
        assertThat(byBook.stream().mapToInt(WordSearchRepository.BookMatches::matches).sum()).isEqualTo(found.size());
        assertThat(byBook).extracting(b -> b.book().name()).contains("John").doesNotContain("Genesis");
        assertThat(byBook).isSortedAccordingTo(java.util.Comparator.comparingInt(b -> b.book().id()));
        WordSearchRepository.BookMatches john = byBook.stream().filter(b -> b.book().name().equals("John")).findFirst().orElseThrow();
        assertThat(repo.inBook(found, false, john.book())).hasSize(john.matches());
    }

    private static Set<Integer> termsIn(WordSearchRepository.ResultVerse v) {
        Set<Integer> out = new HashSet<>();
        v.hits().forEach(h -> out.add(h.term()));
        return out;
    }
}
