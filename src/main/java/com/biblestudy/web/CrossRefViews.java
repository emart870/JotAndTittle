package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.CrossRef;
import com.biblestudy.model.VerseWords;
import com.biblestudy.model.WordNotes;
import com.biblestudy.repo.BibleRepository;
import com.biblestudy.repo.CrossRefStore;
import com.biblestudy.repo.NotesStore;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A chapter's verses as the chapter page shows them with your cross-references: each verse cut into its words
 * ({@link VerseWords}), a letter after each word that has cross-references (a, b, c… through the chapter, as in a
 * printed study Bible) and, for each letter, the verses it points to with their text. Every cross-reference also goes
 * the other way (user's request, 2026-12-12): a verse that others point to has one more letter at its end, listing
 * them (worked out from what is kept, {@link CrossRefStore#pointingInto}, so taking one away takes away both). One that
 * points to a single word of the verse is listed at that word instead (the user's request, 2026-12-30), under the one
 * letter the word has for its own cross-references too.
 */
@Component
public class CrossRefViews {

    /**
     * A verse a footnote points to: as kept ("Rom 5:8 @4 love"), as shown ("Romans 5:8"), with the word it points to
     * ("Romans 5:8 “love”"), its page, and its English, cut around that word; with no word (null), all of it is
     * {@code before}.
     */
    public record RefView(String ref, String label, String name, String url, String before, String word, String after) {
    }

    /**
     * A verse pointing here: the verse (as a {@link RefView}) and the word of it the cross-reference was added on, with
     * what takes it away there: the verse's address ("Rom/5/8"), the word's place, and the reference as kept.
     */
    public record BackView(RefView from, String word, String at, int index, String ref) {
    }

    /**
     * One word's footnote: its letter, the word's place and the word, where it points and the verses pointing to it
     * ({@code backs}); or (word -1, no text) the footnote at a verse's end, with those pointing to the whole verse.
     */
    public record Footnote(String letter, int word, String text, List<RefView> refs, List<BackView> backs) {
        public boolean isEnd() {
            return word < 0;
        }
    }

    /**
     * A note on a word (or a few words) from your note on the verse ({@link WordNotes}): its number (1, 2, 3… through
     * the chapter), the words, which of the same words in the verse it is (0 if they are there only once), and its text.
     */
    public record WordNote(int n, int first, int last, String words, int which, int of, String text) {
        /** "2nd" */
        public String ordinal() {
            int t = which % 100;
            return which + (t / 10 == 1 ? "th" : t % 10 == 1 ? "st" : t % 10 == 2 ? "nd" : t % 10 == 3 ? "rd" : "th");
        }
    }

    /**
     * A word of the verse (with the marks around it), its cross-references' footnote if it has one, and the word notes
     * that end on it.
     */
    public record Piece(VerseWords.Token token, int index, Footnote note, List<WordNote> wordNotes) {
        /** Whether a letter or number follows the word (it is then kept on one line with them). */
        public boolean marked() {
            return note != null || !wordNotes.isEmpty();
        }
    }

    /**
     * A verse: its pieces, its footnotes in order (the panels), the one at its end if others point to it, its word
     * notes (their panels), the cross-references on the verse as a whole, and your note on it (without its notes on
     * words, its formatting marks taken off) for the chapter page's side column (the user's pick, 2026-12-12).
     */
    public record Row(int verse, String text, List<Piece> pieces, List<Footnote> notes, Footnote end, List<WordNote> wordNotes,
                      List<RefView> verseRefs, String note) {
    }

    private final BibleRepository repo;
    private final CrossRefStore store;
    private final NotesStore notes;

    public CrossRefViews(BibleRepository repo, CrossRefStore store, NotesStore notes) {
        this.repo = repo;
        this.store = store;
        this.notes = notes;
    }

    /** How many verses before and after a verse its page shows in English. */
    public static final int AROUND = 2;

    /**
     * The verses a verse page shows (the verse and {@link #AROUND} on each side), lettered as on the chapter page:
     * the letters run through the whole chapter, so a word's letter is the same on both pages.
     */
    public List<Row> around(Book book, int chapter, int verse) {
        return rows(book, chapter, repo.chapter(book, chapter)).stream()
                .filter(r -> Math.abs(r.verse() - verse) <= AROUND).toList();
    }

    public List<Row> rows(Book book, int chapter, List<BibleRepository.VerseText> verses) {
        Map<Integer, List<CrossRef>> kept = store.chapter(book, chapter);
        Map<Integer, String> verseNotes = this.notes.chapter(book, chapter);
        int numbered = 0;
        Map<Integer, List<CrossRefStore.Back>> backs = new HashMap<>();
        for (CrossRefStore.Back b : store.pointingInto(book, chapter)) {
            backs.computeIfAbsent(b.target().first(), k -> new ArrayList<>()).add(b);
        }
        List<Row> rows = new ArrayList<>();
        int count = 0;
        for (BibleRepository.VerseText v : verses) {
            List<VerseWords.Token> tokens = VerseWords.split(v.text());
            Footnote[] at = new Footnote[tokens.size()];
            List<Footnote> notes = new ArrayList<>();
            // each kept word at its place (or found again by its spelling), in the verse's order
            List<int[]> placed = new ArrayList<>();
            boolean[] taken = new boolean[tokens.size()];
            List<CrossRef> refs = kept.getOrDefault(v.verse(), List.of());
            for (int k = 0; k < refs.size(); k++) {
                if (refs.get(k).word() < 0) {
                    continue; // on the verse as a whole
                }
                int i = place(tokens, refs.get(k));
                if (i >= 0 && !taken[i]) {
                    placed.add(new int[] {i, k});
                    taken[i] = true;
                }
            }
            Map<Integer, CrossRef> own = new HashMap<>();
            placed.forEach(p -> own.put(p[0], refs.get(p[1])));
            // the verses pointing here, each at the word it points to (or -1: the whole verse, or a word that isn't
            // there any more)
            Map<Integer, List<CrossRefStore.Back>> here = new HashMap<>();
            for (CrossRefStore.Back b : backs.getOrDefault(v.verse(), List.of())) {
                here.computeIfAbsent(b.target().word() == null ? -1
                        : place(tokens, b.target().word(), b.target().text()), k -> new ArrayList<>()).add(b);
            }
            // a letter for each word that points somewhere, is pointed to, or both
            for (int i = 0; i < tokens.size(); i++) {
                List<String> mine = own.containsKey(i) ? own.get(i).refs() : List.of();
                List<RefView> views = mine.stream().map(this::view).flatMap(Optional::stream).toList();
                List<BackView> from = pointing(here.get(i), mine);
                if (views.isEmpty() && from.isEmpty()) {
                    continue;
                }
                at[i] = new Footnote(letter(count++), i, tokens.get(i).word(), views, from);
                notes.add(at[i]);
            }
            List<BackView> from = pointing(here.get(-1), refs.stream().flatMap(r -> r.refs().stream()).toList());
            Footnote end = null;
            if (!from.isEmpty()) {
                end = new Footnote(letter(count++), -1, null, List.of(), from);
                notes.add(end);
            }
            // the notes on words in your note on the verse, numbered in the verse's order
            List<WordNotes.Section> sections = new ArrayList<>(WordNotes.read(verseNotes.get(v.verse()), tokens));
            sections.sort(Comparator.comparingInt(WordNotes.Section::first).thenComparingInt(WordNotes.Section::last));
            List<List<WordNote>> ending = new ArrayList<>();
            for (int i = 0; i < tokens.size(); i++) {
                ending.add(new ArrayList<>());
            }
            List<WordNote> wordNotes = new ArrayList<>();
            for (WordNotes.Section s : sections) {
                List<String> words = new ArrayList<>();
                for (int i = s.first(); i <= s.last(); i++) {
                    words.add(tokens.get(i).word());
                }
                int[] which = which(tokens, s);
                WordNote w = new WordNote(++numbered, s.first(), s.last(), String.join(" ", words), which[0], which[1], s.text());
                ending.get(s.last()).add(w);
                wordNotes.add(w);
            }
            List<Piece> pieces = new ArrayList<>(tokens.size());
            for (int i = 0; i < tokens.size(); i++) {
                pieces.add(new Piece(tokens.get(i), i, at[i], ending.get(i)));
            }
            List<RefView> whole = refs.stream().filter(r -> r.word() < 0).flatMap(r -> r.refs().stream())
                    .map(this::view).flatMap(Optional::stream).toList();
            String note = plain(WordNotes.outside(verseNotes.get(v.verse()), tokens));
            rows.add(new Row(v.verse(), v.text(), pieces, notes, end, wordNotes, whole, note));
        }
        return rows;
    }

    /** The verses pointing to a word or a verse, less those its own references ({@code mine}) already point back to. */
    private List<BackView> pointing(List<CrossRefStore.Back> backs, List<String> mine) {
        if (backs == null) {
            return List.of();
        }
        List<CrossRef.Target> own = mine.stream().map(CrossRef::stored).flatMap(Optional::stream).toList();
        return backs.stream().filter(b -> own.stream().noneMatch(t -> covers(t, b)))
                .map(b -> view(source(b)).map(r -> new BackView(r, b.word(),
                        b.book().code() + "/" + b.chapter() + "/" + b.verse(), b.index(), b.ref())))
                .flatMap(Optional::stream).distinct().toList();
    }

    /** Where a cross-reference was added: its verse, at its word (if it is on one). */
    private static CrossRef.Target source(CrossRefStore.Back b) {
        CrossRef.Target verse = new CrossRef.Target(b.book(), b.chapter(), b.verse(), null);
        return b.index() < 0 ? verse : verse.at(b.index(), b.word());
    }

    /** Which of the same words in the verse a word note is on, and of how many: {2, 3}; {0, 1} if they are there once. */
    static int[] which(List<VerseWords.Token> tokens, WordNotes.Section s) {
        int len = s.last() - s.first() + 1, seen = 0, mine = 0;
        for (int i = 0; i + len <= tokens.size(); i++) {
            boolean same = true;
            for (int k = 0; k < len && same; k++) {
                same = WordNotes.norm(tokens.get(i + k).word()).equals(WordNotes.norm(tokens.get(s.first() + k).word()));
            }
            if (same) {
                seen++;
                if (i == s.first()) {
                    mine = seen;
                }
            }
        }
        return seen > 1 ? new int[] {mine, seen} : new int[] {0, 1};
    }

    /**
     * Whether a reference points to (a range including) the verse a cross-reference was added on; one that points to a
     * word, only if it was added on that word.
     */
    static boolean covers(CrossRef.Target t, CrossRefStore.Back b) {
        return t.book().equals(b.book()) && t.chapter() == b.chapter() && t.first() <= b.verse() && b.verse() <= t.last()
                && (t.word() == null || t.word() == b.index() && t.text().equals(b.word()));
    }

    /** Where a kept word is in the verse: at its place if the word is still there, else the first word spelt the same. */
    static int place(List<VerseWords.Token> tokens, CrossRef ref) {
        return place(tokens, ref.word(), ref.text());
    }

    static int place(List<VerseWords.Token> tokens, int word, String text) {
        if (word >= 0 && word < tokens.size() && tokens.get(word).word().equals(text)) {
            return word;
        }
        for (int i = 0; i < tokens.size(); i++) {
            if (tokens.get(i).hasWord() && tokens.get(i).word().equals(text)) {
                return i;
            }
        }
        return -1;
    }

    /** A kept reference with its label and English; empty if the verse isn't in the Bible. */
    public Optional<RefView> view(String code) {
        return CrossRef.stored(code).flatMap(this::view);
    }

    private Optional<RefView> view(CrossRef.Target t) {
        return text(t).map(text -> {
            List<VerseWords.Token> tokens = t.word() == null ? List.of() : VerseWords.split(text);
            int i = t.word() == null ? -1 : place(tokens, t.word(), t.text());
            if (i < 0) {
                return new RefView(t.code(), t.label(), t.name(), t.url(), text, null, "");
            }
            StringBuilder before = new StringBuilder(), after = new StringBuilder();
            for (int k = 0; k < tokens.size(); k++) {
                VerseWords.Token w = tokens.get(k);
                if (k == i) {
                    before.append(w.pre());
                    after.append(w.post()).append(w.space());
                } else {
                    (k < i ? before : after).append(w.pre()).append(w.word()).append(w.post()).append(w.space());
                }
            }
            return new RefView(t.code(), t.label(), t.name(), t.url(), before.toString(), tokens.get(i).word(), after.toString());
        });
    }

    /**
     * The English a reference is shown with: its first verse only, for a range ("1 John 1:7-9" shows 1:7) and for a
     * whole chapter ("John 1" shows 1:1) too (the user's requests, 2026-12-12). Empty if any of its verses is missing.
     */
    public Optional<String> text(CrossRef.Target t) {
        if (t.whole()) {
            return repo.verseText(t.book(), t.chapter(), 1);
        }
        for (int v = t.last(); v > t.verse(); v--) {
            if (!repo.verseExists(t.book(), t.chapter(), v)) {
                return Optional.empty();
            }
        }
        return repo.verseText(t.book(), t.chapter(), t.verse());
    }

    /** A note as plain text: the marks for bold, italics and quotes taken off (lists keep their dashes). */
    static String plain(String note) {
        return note.replaceAll("\\*\\*(.+?)\\*\\*", "$1").replaceAll("(?<![\\w*])\\*(?!\\s)(.+?)(?<!\\s)\\*(?![\\w*])", "$1")
                .replaceAll("(?m)^>\\s?", "");
    }

    /** a, b, … z, aa, ab, … */
    static String letter(int n) {
        return n < 26 ? String.valueOf((char) ('a' + n)) : letter(n / 26 - 1) + letter(n % 26);
    }
}
