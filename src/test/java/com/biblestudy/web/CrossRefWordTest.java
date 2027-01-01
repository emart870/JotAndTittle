package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.repo.BibleRepository;
import com.biblestudy.repo.CrossRefStore;
import com.biblestudy.repo.NotesStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.servlet.ModelAndView;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Cross-references that point to one word of a verse (the user's request, 2026-12-30), from adding to both ends. */
class CrossRefWordTest {

    private static final String JOHN = "For God so loved the world";
    private static final String ROMANS = "But God proves His love for us: love indeed";

    @TempDir
    Path dir;

    private final Book john = Books.find("Jhn").orElseThrow();
    private final Book romans = Books.find("Rom").orElseThrow();
    private CrossRefStore store;
    private CrossRefViews views;
    private CrossRefController controller;

    @BeforeEach
    void setUp() {
        BibleRepository repo = mock(BibleRepository.class);
        when(repo.verseText(any(), anyInt(), anyInt())).thenReturn(Optional.empty());
        when(repo.verseText(eq(john), eq(3), eq(16))).thenReturn(Optional.of(JOHN));
        when(repo.verseText(eq(romans), eq(5), eq(8))).thenReturn(Optional.of(ROMANS));
        when(repo.verseText(eq(romans), eq(5), eq(9))).thenReturn(Optional.of("Therefore"));
        when(repo.verseExists(eq(romans), eq(5), eq(9))).thenReturn(true);
        when(repo.chapter(john, 3)).thenReturn(List.of(new BibleRepository.VerseText(16, JOHN)));
        when(repo.chapter(romans, 5)).thenReturn(List.of(new BibleRepository.VerseText(8, ROMANS)));
        store = new CrossRefStore(dir);
        views = new CrossRefViews(repo, store, new NotesStore(dir));
        controller = new CrossRefController(repo, store, views);
    }

    /** Adds a cross-reference from a word of John 3:16; what was wrong, or null. */
    private String add(int word, String ref, Integer target) throws Exception {
        return problem(controller.add("Jhn", 3, 16, null, null, new CrossRefController.Add(word, ref, null, target)));
    }

    private static String problem(ModelAndView mv) {
        return (String) mv.getModel().get("message");
    }

    private CrossRefViews.Row row(Book book, int chapter) {
        return views.rows(book, chapter, List.of(new BibleRepository.VerseText(book.equals(john) ? 16 : 8, book.equals(john) ? JOHN : ROMANS))).get(0);
    }

    @Test
    void theOtherEndIsAtTheWord() throws Exception {
        assertThat(add(3, "rom 5 8", 4)).isNull();
        assertThat(store.verse(john, 3, 16).get(0).refs()).containsExactly("Rom 5:8 @4 love");

        CrossRefViews.Footnote loved = row(john, 3).pieces().get(3).note();
        assertThat(loved.refs()).singleElement().satisfies(r -> {
            assertThat(r.name()).isEqualTo("Romans 5:8 “love”");
            assertThat(r.before()).isEqualTo("But God proves His ");
            assertThat(r.word()).isEqualTo("love");
            assertThat(r.after()).isEqualTo(" for us: love indeed");
        });
        CrossRefViews.Row eight = row(romans, 5);
        assertThat(eight.end()).isNull();
        assertThat(eight.pieces().get(4).note()).satisfies(f -> {
            assertThat(f.letter()).isEqualTo("a");
            assertThat(f.refs()).isEmpty();
            assertThat(f.backs()).singleElement().satisfies(b -> {
                assertThat(b.at()).isEqualTo("Jhn/3/16");
                assertThat(b.ref()).isEqualTo("Rom 5:8 @4 love");
                assertThat(b.from().word()).isEqualTo("loved");
            });
        });
        // taken away at the one end, it is gone at the other
        controller.remove("Jhn", 3, 16, 3, "Rom 5:8 @4 love", null, "Rom/5");
        assertThat(row(romans, 5).notes()).isEmpty();
    }

    @Test
    void aWordKeepsOneLetterForBothAndAWholeVerseStaysAtItsEnd() throws Exception {
        add(3, "Romans 5:8", 4);
        add(5, "Romans 5:8", null);
        store.add(romans, 5, 8, 4, "love", "Jhn 3:16 @1 God");
        CrossRefViews.Row eight = row(romans, 5);
        assertThat(eight.notes()).hasSize(2);
        assertThat(eight.pieces().get(4).note().refs()).extracting(CrossRefViews.RefView::name).containsExactly("John 3:16 “God”");
        assertThat(eight.pieces().get(4).note().backs()).extracting(CrossRefViews.BackView::word).containsExactly("loved");
        assertThat(eight.end().letter()).isEqualTo("b");
        assertThat(eight.end().backs()).extracting(CrossRefViews.BackView::word).containsExactly("world");
        // pointing back at the very word it came from adds nothing to read twice
        store.add(romans, 5, 8, 4, "love", "Jhn 3:16 @3 loved");
        assertThat(row(romans, 5).pieces().get(4).note().backs()).isEmpty();
    }

    @Test
    void aWordThatIsGoneIsFoundBySpellingOrListedAtTheVersesEnd() throws Exception {
        store.add(john, 3, 16, 3, "loved", "Rom 5:8 @1 love");
        assertThat(row(romans, 5).pieces().get(4).note()).isNotNull();
        store.add(john, 3, 16, 5, "world", "Rom 5:8 @1 mercy");
        assertThat(row(romans, 5).end().backs()).extracting(CrossRefViews.BackView::word).containsExactly("world");
        assertThat(row(john, 3).pieces().get(5).note().refs().get(0)).satisfies(r -> {
            assertThat(r.word()).isNull();
            assertThat(r.before()).isEqualTo(ROMANS);
        });
    }

    @Test
    void refusesWhatCantBePointedTo() throws Exception {
        add(3, "Romans 5:8", 4);
        assertThat(add(3, "Romans 5:8", 4)).isEqualTo("Romans 5:8 “love” is already there.");
        assertThat(add(3, "Romans 5:8", 99)).isEqualTo("That word isn't in Romans 5:8.");
        assertThat(add(3, "Romans 5:8-9", 1)).isEqualTo("That word isn't in Romans 5:8–9.");
        assertThat(add(3, "John 3:16", null)).startsWith("That is this verse.");
        assertThat(add(3, "John 3:16", 3)).startsWith("That is the word itself");
        assertThat(add(-1, "John 3:16", 3)).isEqualTo("That is this verse.");
        // the same verse at another of its words, the whole verse, and another word of its own verse are fine
        assertThat(add(3, "Romans 5:8", 7)).isNull();
        assertThat(add(3, "Romans 5:8", null)).isNull();
        assertThat(add(3, "John 3:16", 5)).isNull();
        assertThat(row(john, 3).pieces().get(5).note().backs()).extracting(CrossRefViews.BackView::word).containsExactly("loved");
    }

    @Test
    void changesTheWord() throws Exception {
        add(3, "Romans 5:8", null);
        assertThat(problem(controller.change("Jhn", 3, 16, null, new CrossRefController.Change(3, "Rom 5:8", 4)))).isNull();
        assertThat(store.verse(john, 3, 16).get(0).refs()).containsExactly("Rom 5:8 @4 love");
        // the word it has already: nothing to do
        assertThat(problem(controller.change("Jhn", 3, 16, null, new CrossRefController.Change(3, "Rom 5:8 @4 love", 4)))).isNull();
        add(3, "Romans 5:8", 1);
        assertThat(problem(controller.change("Jhn", 3, 16, null, new CrossRefController.Change(3, "Rom 5:8 @4 love", 1))))
                .isEqualTo("Romans 5:8 “God” is already there.");
        assertThat(problem(controller.change("Jhn", 3, 16, null, new CrossRefController.Change(3, "Rom 5:8 @4 love", null)))).isNull();
        assertThat(store.verse(john, 3, 16).get(0).refs()).containsExactly("Rom 5:8", "Rom 5:8 @1 God");
        assertThat(problem(controller.change("Jhn", 3, 16, null, new CrossRefController.Change(3, "Rom 5:8 @4 love", 7)))).contains("look again");
    }

    @Test
    void looksAVerseUpWhileItIsTyped() {
        assertThat(controller.verse("rom 5 8")).satisfies(f -> {
            assertThat(f.ref()).isEqualTo("Rom 5:8");
            assertThat(f.kind()).isEqualTo("verse");
            assertThat(f.words().get(4).word()).isEqualTo("love");
        });
        assertThat(controller.verse("rom 5:8-9").kind()).isEqualTo("range");
        assertThat(controller.verse("rom").error()).isEmpty();
        assertThat(controller.verse("rom 5 99").error()).isEqualTo("Romans 5:99 isn't in the Bible.");
    }
}
