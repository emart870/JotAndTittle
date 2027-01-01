package com.biblestudy.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CrossRefTest {

    @Test
    void cutsAVerseIntoWordsWithTheirMarks() {
        List<VerseWords.Token> t = VerseWords.split("“Lord, my God,” — he said. Isn't it?");
        assertThat(t).extracting(VerseWords.Token::word).containsExactly("Lord", "my", "God", "", "he", "said", "Isn't", "it");
        assertThat(t.get(0).pre()).isEqualTo("“");
        assertThat(t.get(0).post()).isEqualTo(",");
        assertThat(t.get(2).post()).isEqualTo(",”");
        assertThat(t.get(3).pre()).isEqualTo("—");
        assertThat(t.get(3).hasWord()).isFalse();
        // put back together, it is the verse again
        StringBuilder again = new StringBuilder();
        t.forEach(k -> again.append(k.pre()).append(k.word()).append(k.post()).append(k.space()));
        assertThat(again.toString()).isEqualTo("“Lord, my God,” — he said. Isn't it?");
    }

    @Test
    void readsAVerseAsTyped() {
        assertThat(CrossRef.typed("rom 5 8").orElseThrow().code()).isEqualTo("Rom 5:8");
        assertThat(CrossRef.typed("Romans 5:8").orElseThrow().label()).isEqualTo("Romans 5:8");
        CrossRef.Target range = CrossRef.typed("1 John 4:9-10").orElseThrow();
        assertThat(range.code()).isEqualTo("1Jn 4:9-10");
        assertThat(range.label()).isEqualTo("1 John 4:9–10");
        assertThat(range.url()).isEqualTo("/verse/1Jn/4/9");
        assertThat(CrossRef.typed("1 John 4:9-9").orElseThrow().code()).isEqualTo("1Jn 4:9");
        // a whole chapter (user's request, 2026-12-12): its page is the chapter's, its preview its first verse
        CrossRef.Target chapter = CrossRef.typed("John 1").orElseThrow();
        assertThat(chapter.code()).isEqualTo("Jhn 1");
        assertThat(chapter.label()).isEqualTo("John 1");
        assertThat(chapter.url()).isEqualTo("/chapter/Jhn/1");
        assertThat(chapter.first()).isEqualTo(1);
        // not a verse or chapter: a book, a backwards range, a word
        assertThat(CrossRef.typed("Romans")).isEmpty();
        assertThat(CrossRef.typed("Romans 5:8-3")).isEmpty();
        // a long range is fine (its preview shows its first verse); whether its verses exist is checked when adding
        assertThat(CrossRef.typed("Psalm 119:1-40").orElseThrow().code()).isEqualTo("Psa 119:1-40");
        assertThat(CrossRef.typed("love")).isEmpty();
    }

    @Test
    void readsAKeptReferenceBack() {
        assertThat(CrossRef.stored("1Jn 4:9-10").orElseThrow().label()).isEqualTo("1 John 4:9–10");
        assertThat(CrossRef.stored("Num 21:9").orElseThrow().code()).isEqualTo("Num 21:9");
        assertThat(CrossRef.stored("Jhn 1").orElseThrow().label()).isEqualTo("John 1");
        assertThat(CrossRef.stored("Jhn 1").orElseThrow().whole()).isTrue();
        assertThat(CrossRef.stored("nonsense")).isEmpty();
    }

    @Test
    void pointsToOneWordOfAVerse() {
        CrossRef.Target love = CrossRef.stored("Rom 5:8 @4 love").orElseThrow();
        assertThat(love.word()).isEqualTo(4);
        assertThat(love.text()).isEqualTo("love");
        assertThat(love.code()).isEqualTo("Rom 5:8 @4 love");
        assertThat(love.label()).isEqualTo("Romans 5:8");
        assertThat(love.name()).isEqualTo("Romans 5:8 “love”");
        assertThat(love.url()).isEqualTo("/verse/Rom/5/8");
        // one kept before words could be pointed to is the whole verse
        assertThat(CrossRef.stored("Rom 5:8").orElseThrow().word()).isNull();
        assertThat(CrossRef.stored("Rom 5:8").orElseThrow().name()).isEqualTo("Romans 5:8");
        // a range or a chapter has no one word
        assertThat(CrossRef.stored("1Jn 4:9-10 @2 love").orElseThrow().code()).isEqualTo("1Jn 4:9-10");
        assertThat(CrossRef.stored("Jhn 1 @2 love").orElseThrow().code()).isEqualTo("Jhn 1");
    }

    /** The page sends a verse back as the card named it ("1 John 4:9"), or as it is kept ("1Jn 4:9"). */
    @Test
    void readsItsOwnNamesForEveryBook() {
        for (Book b : Books.all()) {
            CrossRef.Target t = new CrossRef.Target(b, 1, 2, null);
            assertThat(CrossRef.typed(t.label())).as(t.label()).contains(t);
            assertThat(CrossRef.typed(t.code())).as(t.code()).contains(t);
        }
    }
}
