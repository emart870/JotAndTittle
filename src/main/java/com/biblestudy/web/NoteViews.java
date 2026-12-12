package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.model.NoteText;
import com.biblestudy.model.NoteText.Line;
import com.biblestudy.model.NoteText.Span;
import com.biblestudy.repo.BibleRepository;
import com.biblestudy.repo.BibleRepository.VerseRef;
import com.biblestudy.repo.NotesStore;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * A note on a verse as the verse page shows it (outside the text box): formatted, with its tags, verse references
 * and Strong's numbers as links, and under it the other notes that mention this verse or share a tag.
 */
@Component
public class NoteViews {

    /** How many verses are listed under a tag before "and N more" (which opens the search). */
    static final int TAGGED_SHOWN = 8;

    private final BibleRepository repo;
    private final NotesStore notes;

    public NoteViews(BibleRepository repo, NotesStore notes) {
        this.repo = repo;
        this.notes = notes;
    }

    /** A Strong's word, for the box shown when pointing at its number. */
    public record Word(String lemma, String translit, String gloss, boolean hebrew) {
    }

    /**
     * A piece of a shown line: {@code kind} is text, tag, verse or strongs; {@code cls} its formatting ("b", "i",
     * "b i" or null); {@code href} where a link goes; {@code word} the Strong's word.
     */
    public record Piece(String kind, String text, String cls, String href, String title, Word word) {
    }

    /** A shown line: {@code kind} text, list or quote; {@code end} is where it ends in the note's text. */
    public record Shown(String kind, int level, int end, List<Piece> pieces) {
    }

    /** The other verses given a tag of this note; {@code more} counts those not listed. */
    public record Tagged(String tag, String href, List<VerseRef> verses, int more) {
    }

    public record View(List<Shown> lines, boolean empty, List<VerseRef> mentionedIn, List<Tagged> tagged) {
        public boolean related() {
            return !mentionedIn.isEmpty() || !tagged.isEmpty();
        }
    }

    public View view(Book book, int chapter, int verse, String text) {
        List<Shown> lines = new ArrayList<>();
        Map<String, Optional<Word>> words = new HashMap<>();
        for (Line line : NoteText.parse(text)) {
            List<Piece> pieces = new ArrayList<>();
            for (Span s : line.spans()) {
                pieces.add(piece(s, words));
            }
            lines.add(new Shown(line.kind().name().toLowerCase(), line.level(), line.end(), pieces));
        }
        // drop blank lines at the end
        while (!lines.isEmpty() && lines.get(lines.size() - 1).pieces().stream().allMatch(p -> p.text().isBlank())) {
            lines.remove(lines.size() - 1);
        }
        return new View(lines, lines.isEmpty(), mentionedIn(book, chapter, verse), tagged(book, chapter, verse, text));
    }

    /** The search page's link for a tag. */
    public static String tagHref(String tag) {
        return "/notes?q=" + URLEncoder.encode("#" + tag, StandardCharsets.UTF_8);
    }

    private Piece piece(Span s, Map<String, Optional<Word>> words) {
        String cls = s.bold() && s.italic() ? "b i" : s.bold() ? "b" : s.italic() ? "i" : null;
        switch (s.kind()) {
            case TAG:
                return new Piece("tag", s.text(), cls, tagHref(s.tag()), "Your notes tagged " + s.text(), null);
            case VERSE: {
                NoteText.VerseLink v = s.verse();
                if (repo.verseExists(v.book(), v.chapter(), v.verse())) {
                    VerseRef ref = new VerseRef(v.book(), v.chapter(), v.verse());
                    return new Piece("verse", s.text(), cls, ref.url(), ref.label(), null);
                }
                break;
            }
            case STRONGS: {
                Optional<Word> word = words.computeIfAbsent(s.strongs(), this::word);
                if (word.isPresent()) {
                    return new Piece("strongs", s.text(), cls, "/strongs/" + BibleRepository.displayStrongs(s.strongs()),
                            null, word.get());
                }
                break;
            }
            default:
                break;
        }
        return new Piece("text", s.text(), cls, null, null, null);
    }

    private Optional<Word> word(String strongs) {
        return repo.lexicon(strongs).stream().findFirst()
                .map(e -> new Word(e.lemma(), e.translit(), BibleRepository.cleanGlosses(e.gloss()), strongs.startsWith("H")));
    }

    /** The other notes that refer to this verse ("John 3:16", or a range holding it). */
    private List<VerseRef> mentionedIn(Book book, int chapter, int verse) {
        List<VerseRef> refs = new ArrayList<>();
        forEachOtherNote(book, chapter, verse, (ref, text) -> {
            if (NoteText.verses(text).stream().anyMatch(v -> v.covers(book, chapter, verse))) {
                refs.add(ref);
            }
        });
        return refs;
    }

    /** For each tag of this note, the other verses whose notes have it. */
    private List<Tagged> tagged(Book book, int chapter, int verse, String text) {
        Set<String> tags = NoteText.tags(text);
        if (tags.isEmpty()) {
            return List.of();
        }
        Map<String, List<VerseRef>> byTag = new LinkedHashMap<>();
        tags.forEach(t -> byTag.put(t, new ArrayList<>()));
        forEachOtherNote(book, chapter, verse, (ref, other) -> NoteText.tags(other).stream()
                .filter(byTag::containsKey).forEach(t -> byTag.get(t).add(ref)));
        List<Tagged> tagged = new ArrayList<>();
        byTag.forEach((tag, refs) -> {
            if (!refs.isEmpty()) {
                tagged.add(new Tagged(tag, tagHref(tag), refs.subList(0, Math.min(TAGGED_SHOWN, refs.size())),
                        Math.max(0, refs.size() - TAGGED_SHOWN)));
            }
        });
        return tagged;
    }

    private void forEachOtherNote(Book book, int chapter, int verse, java.util.function.BiConsumer<VerseRef, String> action) {
        String self = chapter + ":" + verse;
        notes.all().forEach((code, byVerse) -> {
            Optional<Book> b = Books.find(code);
            if (b.isEmpty()) {
                return;
            }
            byVerse.forEach((key, text) -> {
                String[] cv = key.split(":");
                if (cv.length != 2 || (b.get().equals(book) && key.equals(self)) || text == null || text.isBlank()) {
                    return;
                }
                action.accept(new VerseRef(b.get(), Integer.parseInt(cv[0]), Integer.parseInt(cv[1])), text);
            });
        });
    }
}
