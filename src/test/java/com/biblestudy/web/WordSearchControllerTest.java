package com.biblestudy.web;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WordSearchControllerTest {

    @Test
    void readsSeveralStrongsNumbers() {
        assertThat(WordSearchController.parse("G100 G200").strongs()).containsExactly("G0100", "G0200");
        assertThat(WordSearchController.parse(" g100, G200 and h430; G100 ").strongs())
                .containsExactly("G0100", "G0200", "H0430");
        assertThat(WordSearchController.parse("G26+G4102").strongs()).containsExactly("G0026", "G4102");
    }

    @Test
    void listsWhatIsNotAStrongsNumber() {
        WordSearchController.Query q = WordSearchController.parse("G26 love H99999");
        assertThat(q.strongs()).containsExactly("G0026");
        assertThat(q.invalid()).containsExactly("love", "H99999");
    }

    @Test
    void chartLinksListOneBook() {
        com.biblestudy.model.Book john = com.biblestudy.model.Books.find("John").orElseThrow();
        assertThat(WordSearchController.url("G25 G2889", 3, "nt", john))
                .isEqualTo("/word-search?q=G25+G2889&range=3&text=nt&book=" + john.code() + "#concordance");
        assertThat(WordSearchController.url("H430 H1254", 0, null, null))
                .isEqualTo("/word-search?q=H430+H1254&range=0#concordance");

        var bars = ChartBar.matches(java.util.List.of(
                        new com.biblestudy.repo.WordSearchRepository.BookMatches(john, 4)),
                null, b -> b == null ? "all" : b.code());
        assertThat(bars).singleElement().satisfies(b -> {
            assertThat(b.count()).isEqualTo(4);
            assertThat(b.countWidth()).isEqualTo(100.0);
            assertThat(b.url()).isEqualTo(john.code());
            assertThat(b.tip()).isEqualTo("John: 4 matches · click to list only its matches").doesNotContain("%");
        });
    }

    @Test
    void rangeIsKeptInBounds() {
        assertThat(WordSearchController.parseRange(" 5 ")).isEqualTo(5);
        assertThat(WordSearchController.parseRange("")).isZero();
        assertThat(WordSearchController.parseRange("-3")).isZero();
        assertThat(WordSearchController.parseRange("many")).isZero();
        assertThat(WordSearchController.parseRange("99")).isEqualTo(WordSearchController.MAX_RANGE);
    }
}
