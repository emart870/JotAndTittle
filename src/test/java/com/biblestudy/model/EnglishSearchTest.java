package com.biblestudy.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EnglishSearchTest {

    private static final List<String> VERSES = List.of(
            "For God so loved the world that He gave His one and only Son, that everyone who believes in Him shall not perish but have eternal life.",
            "Jesus answered, “If you knew the gift of God and who is asking you for a drink, you would have asked Him, and He would have given you living water.”",
            "Beloved, let us love one another, because love comes from God.",
            "The water was living in the world.",
            "Then Jesus went up to Jerusalem.",
            "We love because He first loved us.",
            "Whoever believes in the Son has eternal life.",
            "The cities of the plain were sinful, and they sinned greatly.");

    private final EnglishSearch search = new EnglishSearch(VERSES);

    private List<Integer> find(String q) {
        return search.search(q, true).verses();
    }

    @Test
    void everyWordMustBeInTheVerse() {
        assertThat(find("eternal life")).containsExactly(0, 6);
        assertThat(find("God world")).containsExactly(0);
        assertThat(find("")).isEmpty();
    }

    @Test
    void aWordFindsItsOtherForms() {
        // "loved" finds love, loves and loving too, but not "beloved"
        assertThat(find("loved")).containsExactly(0, 2, 5);
        assertThat(find("believe")).containsExactly(0, 6);
        assertThat(find("city")).containsExactly(7);
        assertThat(find("sin")).containsExactly(7);
        EnglishSearch.Term t = search.search("believing", true).terms().get(0);
        assertThat(t.kind()).isEqualTo(EnglishSearch.Kind.FORMS);
        assertThat(t.words()).containsExactly("believes");
    }

    @Test
    void misspeltWordsFindTheClosestSpelling() {
        assertThat(find("beleives")).containsExactly(0, 6);      // two letters swapped
        assertThat(find("eternl life")).containsExactly(0, 6);   // a letter left out
        assertThat(find("Jerusalam")).containsExactly(4);        // a letter changed
        EnglishSearch.Term t = search.search("beleives", true).terms().get(0);
        assertThat(t.kind()).isEqualTo(EnglishSearch.Kind.SPELLING);
        assertThat(t.words()).contains("believes");
        // Letters left out: the words that have every letter typed win ("lovd" is loved, not lord or loud)
        assertThat(new EnglishSearch(List.of("The Lord loved them.", "a loud cry", "living water", "the war"))
                .search("lovd watr", true).terms()).satisfies(ts -> {
                    assertThat(ts.get(0).words()).containsExactlyInAnyOrder("loved");
                    assertThat(ts.get(1).words()).containsExactly("water");
                });
        assertThat(EnglishSearch.hasInOrder("water", "watr")).isTrue();
        assertThat(EnglishSearch.hasInOrder("war", "watr")).isFalse();
        // A real word is not read as another one
        assertThat(search.search("love", true).terms().get(0).kind()).isEqualTo(EnglishSearch.Kind.EXACT);
        assertThat(find("xyzzyq")).isEmpty();
    }

    @Test
    void theLastWordMayBeUnfinished() {
        assertThat(find("jerus")).containsExactly(4);
        assertThat(search.search("jerus", true).terms().get(0).kind()).isEqualTo(EnglishSearch.Kind.START);
        // ... but only the last: an earlier unfinished word is read as a spelling
        assertThat(search.search("jerus went", true).terms().get(0).kind()).isNotEqualTo(EnglishSearch.Kind.START);
    }

    @Test
    void smallWordsAreNotNeededButOrderCounts() {
        // "the" is not needed, so verse 5 (no "the") is found too
        assertThat(find("the love")).contains(5);
        // Best first: the words side by side in the order typed come first
        assertThat(search.search("living water", false).verses()).containsExactly(1, 3);
        assertThat(search.search("water was living", false).verses()).containsExactly(3, 1);
        // Only small words: then they are needed
        assertThat(find("because he")).containsExactly(5);
    }

    @Test
    void wordsInQuotesStandTogether() {
        assertThat(find("\"living water\"")).containsExactly(1);
        assertThat(find("\"water was living\"")).containsExactly(3);
        assertThat(find("\"living water")).containsExactly(1);   // still being typed
        assertThat(find("“living water”")).containsExactly(1);   // curly quotes
        assertThat(search.search("\"living water\"", true).loose()).isFalse();
    }

    @Test
    void aQuoteRememberedDifferentlyStillFindsTheVerse() {
        // Not word for word in any verse: the words are looked for as if unquoted, in the order typed first
        EnglishSearch.Result r = search.search("\"God loved the world so\"", false);
        assertThat(r.loose()).isTrue();
        assertThat(r.verses()).first().isEqualTo(0);
    }

    @Test
    void whenNoVerseHasEveryWordShowsThoseWithTheMost() {
        EnglishSearch.Result r = search.search("Jesus water Jerusalem", true);
        assertThat(r.partial()).isTrue();
        assertThat(r.most()).isEqualTo(2);
        assertThat(r.needed()).isEqualTo(3);
        assertThat(r.verses()).containsExactly(1, 4);
    }

    @Test
    void marksTheWordsFound() {
        EnglishSearch.Result r = search.search("the beleived", true);
        List<EnglishSearch.Piece> pieces = search.marked(5, search.search("loved", true));
        assertThat(pieces).extracting(EnglishSearch.Piece::text)
                .containsExactly("We ", "love", " because He first ", "loved", " us.");
        assertThat(pieces).extracting(EnglishSearch.Piece::marked).containsExactly(false, true, false, true, false);
        // Small words that were not needed are not marked
        assertThat(search.marked(6, r)).noneMatch(p -> p.marked() && p.text().equals("the"));
    }

    /** On the whole BSB, when the database is there: a misspelt, half-typed John 3:16 comes first. */
    @Test
    @org.junit.jupiter.api.condition.EnabledIf("database")
    void findsJohn316InTheWholeBible() throws Exception {
        List<String> texts = new java.util.ArrayList<>();
        List<String> refs = new java.util.ArrayList<>();
        try (var db = java.sql.DriverManager.getConnection("jdbc:sqlite:data/bible.db");
             var rs = db.createStatement().executeQuery(
                     "SELECT book_id, chapter, verse, text FROM verses ORDER BY book_id, chapter, verse")) {
            while (rs.next()) {
                refs.add(rs.getInt(1) + " " + rs.getInt(2) + ":" + rs.getInt(3));
                texts.add(rs.getString(4));
            }
        }
        EnglishSearch bible = new EnglishSearch(texts);
        long start = System.nanoTime();
        EnglishSearch.Result r = bible.search("for god so lovd the wor", false);
        assertThat(refs.get(r.verses().get(0))).isEqualTo("43 3:16");
        assertThat(refs.get(bible.search("beleive in the lord jesus", false).verses().get(0))).isEqualTo("44 16:31");
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(2000);
    }

    static boolean database() {
        return java.nio.file.Files.exists(java.nio.file.Path.of("data/bible.db"));
    }

    @Test
    void stemsAndDistances() {
        assertThat(EnglishSearch.stem("loving")).isEqualTo(EnglishSearch.stem("love")).isEqualTo(EnglishSearch.stem("loved"));
        assertThat(EnglishSearch.stem("cities")).isEqualTo("city");
        assertThat(EnglishSearch.stem("sinned")).isEqualTo("sin");
        assertThat(EnglishSearch.stem("falling")).isEqualTo("fall");
        assertThat(EnglishSearch.normalize("God’s")).isEqualTo("gods");
        assertThat(EnglishSearch.distance("beleive", "believe", 2)).isEqualTo(1);
        assertThat(EnglishSearch.distance("kitten", "sitting", 5)).isEqualTo(3);
        assertThat(EnglishSearch.distance("kitten", "sitting", 1)).isEqualTo(2);   // stops past max
    }
}
