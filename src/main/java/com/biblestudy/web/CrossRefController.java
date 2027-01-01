package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.model.CrossRef;
import com.biblestudy.model.VerseWords;
import com.biblestudy.repo.BibleRepository;
import com.biblestudy.repo.CrossRefStore;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Adding and taking away your cross-references on the chapter page and on a verse page ({@code crossrefs.js}). Each
 * answers with the verse list drawn again ({@code chapter :: verses}: the whole chapter, or with {@code around} the
 * verses a verse page shows), or with what was wrong ({@code chapter :: xrError}, status 400). Adding is a PUT with JSON and taking away a DELETE, which another website can't send to this app
 * without the browser asking it first (as with the notes).
 */
@Controller
public class CrossRefController {

    /** What the page sends to add one: the word's place in the verse, the verse as typed, where in the word's list
     *  (left out: last), and the place of the word to point to in that verse (left out: the whole verse). */
    public record Add(int word, String ref, Integer at, Integer targetWord) {
    }

    /** What the page sends to point a reference at another word of its verse: the word it is on, the reference as kept,
     *  and the place of the other word (left out: the whole verse). */
    public record Change(int word, String ref, Integer targetWord) {
    }

    /**
     * A verse looked up for the card under the field (the user's pick of five, 2026-12-30): its reference as kept and
     * as shown, whether it is one "verse", a "range" or a "chapter", and its English cut into words. When it isn't one,
     * only {@code error}: what is wrong ("" while it is unfinished).
     */
    public record Found(String error, String ref, String label, String kind, List<VerseWords.Token> words) {
    }

    /** What the page sends to rearrange a word's references: the word's place, and its references in the new order. */
    public record Order(int word, List<String> refs) {
    }

    private final BibleRepository repo;
    private final CrossRefStore store;
    private final CrossRefViews views;

    public CrossRefController(BibleRepository repo, CrossRefStore store, CrossRefViews views) {
        this.repo = repo;
        this.store = store;
        this.views = views;
    }

    /** The books to suggest under the field while a book's name is typed ("Psa": Psalms), at most eight. */
    @GetMapping("/cross-refs/books")
    @ResponseBody
    public List<String> books(@RequestParam(defaultValue = "") String q) {
        return Books.suggest(q, 8).stream().map(Book::name).toList();
    }

    /** Reads a verse as typed so far and gives its words; always answers 200, since it is asked while typing. */
    @GetMapping("/cross-refs/verse")
    @ResponseBody
    public Found verse(@RequestParam(defaultValue = "") String q) {
        Optional<CrossRef.Target> typed = CrossRef.typed(q);
        if (typed.isEmpty()) {
            return new Found("", null, null, null, List.of());
        }
        CrossRef.Target t = typed.get();
        return views.text(t)
                .map(text -> new Found(null, t.code(), t.label(), t.whole() ? "chapter" : t.single() ? "verse" : "range", VerseWords.split(text)))
                .orElseGet(() -> new Found(missing(t), null, null, null, List.of()));
    }

    /** The verse list drawn again (after your note on a verse was saved, so its word notes' numbers are new). */
    @GetMapping("/cross-refs/{book}/{chapter}")
    public ModelAndView list(@PathVariable String book, @PathVariable int chapter,
                             @RequestParam(required = false) Integer around) {
        return verses(book(book), chapter, around);
    }

    @PutMapping(value = "/cross-refs/{book}/{chapter}/{verse}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ModelAndView add(@PathVariable String book, @PathVariable int chapter, @PathVariable int verse,
                            @RequestParam(required = false) Integer around, @RequestParam(required = false) String in,
                            @RequestBody Add add) throws IOException {
        Book b = book(book);
        List<VerseWords.Token> tokens = tokens(b, chapter, verse);
        // word -1: the verse as a whole (the user's request, 2026-12-12)
        boolean whole = add.word() == -1;
        if (!whole && (add.word() < 0 || add.word() >= tokens.size() || !tokens.get(add.word()).hasWord())) {
            return error("That word isn't in the verse.");
        }
        Optional<CrossRef.Target> target = CrossRef.typed(add.ref());
        if (target.isEmpty()) {
            return error("Type a verse, such as Romans 5:8, verses, such as 1 John 1:7-9, or a chapter, such as John 1.");
        }
        CrossRef.Target t = target.get();
        if (views.text(t).isEmpty()) {
            return error(missing(t));
        }
        Optional<CrossRef.Target> pointed = at(t, add.targetWord());
        if (pointed.isEmpty()) {
            return error("That word isn't in " + t.label() + ".");
        }
        t = pointed.get();
        String refused = own(b, chapter, verse, add.word(), t);
        if (refused != null) {
            return error(refused);
        }
        if (!store.add(b, chapter, verse, add.word(), whole ? "" : tokens.get(add.word()).word(), t.code(), add.at() == null ? -1 : add.at())) {
            return error(t.name() + " is already there.");
        }
        return shown(in, b, chapter, around);
    }

    /** Points a reference that is there at another word of its verse, or at the whole verse. */
    @PutMapping(value = "/cross-refs/{book}/{chapter}/{verse}/word", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ModelAndView change(@PathVariable String book, @PathVariable int chapter, @PathVariable int verse,
                               @RequestParam(required = false) Integer around, @RequestBody Change change) throws IOException {
        Book b = book(book);
        tokens(b, chapter, verse);
        Optional<CrossRef.Target> old = CrossRef.stored(change.ref());
        if (old.isEmpty() || !old.get().single()) {
            return error("Only a single verse can be pointed to at a word.");
        }
        CrossRef.Target whole = new CrossRef.Target(old.get().book(), old.get().chapter(), old.get().verse(), null);
        Optional<CrossRef.Target> pointed = at(whole, change.targetWord());
        if (pointed.isEmpty()) {
            return error("That word isn't in " + whole.label() + ".");
        }
        CrossRef.Target t = pointed.get();
        String refused = own(b, chapter, verse, change.word(), t);
        if (refused != null) {
            return error(refused);
        }
        if (!t.code().equals(change.ref()) && !store.replace(b, chapter, verse, change.word(), change.ref(), t.code())) {
            return error(store.verse(b, chapter, verse).stream().anyMatch(r -> r.word() == change.word() && r.refs().contains(t.code()))
                    ? t.name() + " is already there." : "That cross-reference has changed meanwhile: look again.");
        }
        return verses(b, chapter, around);
    }

    /** A verse pointed to at one of its words, or as a whole (null); empty if it has no such word. */
    private Optional<CrossRef.Target> at(CrossRef.Target t, Integer word) {
        if (word == null) {
            return Optional.of(t);
        }
        if (!t.single()) {
            return Optional.empty();
        }
        List<VerseWords.Token> words = views.text(t).map(VerseWords::split).orElse(List.of());
        return word < 0 || word >= words.size() || !words.get(word).hasWord() ? Optional.empty()
                : Optional.of(t.at(word, words.get(word).word()));
    }

    /**
     * Why a word of a verse (or, -1, the whole verse) can't point to a place in that same verse, or null. A word may
     * point to another word of its own verse.
     */
    static String own(Book b, int chapter, int verse, int word, CrossRef.Target t) {
        if (!t.book().equals(b) || t.chapter() != chapter || verse < t.first() || verse > t.last()) {
            return null;
        }
        if (t.whole()) {
            return "That is this verse's own chapter.";
        }
        if (!t.single()) {
            return "Those verses have this one among them.";
        }
        if (word == -1) {
            return "That is this verse.";
        }
        return t.word() == null ? "That is this verse. You can point to another word in it."
                : t.word() == word ? "That is the word itself: pick another." : null;
    }

    private static String missing(CrossRef.Target t) {
        return t.label() + " isn't in the Bible.";
    }

    @PutMapping(value = "/cross-refs/{book}/{chapter}/{verse}/order", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ModelAndView reorder(@PathVariable String book, @PathVariable int chapter, @PathVariable int verse,
                                @RequestParam(required = false) Integer around, @RequestBody Order order) throws IOException {
        Book b = book(book);
        tokens(b, chapter, verse);
        if (order.refs() == null || !store.reorder(b, chapter, verse, order.word(), order.refs())) {
            return error("Those verses have changed meanwhile: look again.");
        }
        return verses(b, chapter, around);
    }

    /**
     * Takes a reference away; {@code in} ("Jhn/3") is the chapter whose list to send back when it was taken away from
     * the verse it points to (the list at a verse's end), not where it was added.
     */
    @DeleteMapping("/cross-refs/{book}/{chapter}/{verse}")
    public ModelAndView remove(@PathVariable String book, @PathVariable int chapter, @PathVariable int verse,
                               @RequestParam int word, @RequestParam String ref,
                               @RequestParam(required = false) Integer around,
                               @RequestParam(required = false) String in) throws IOException {
        Book b = book(book);
        tokens(b, chapter, verse);
        store.remove(b, chapter, verse, word, ref);
        return shown(in, b, chapter, around);
    }

    /** The list sent back: of the chapter {@code in} names ("Jhn/3") when given, else of the verse's own chapter. */
    private ModelAndView shown(String in, Book b, int chapter, Integer around) {
        if (in == null) {
            return verses(b, chapter, around);
        }
        String[] at = in.split("/");
        if (at.length != 2 || !at[1].matches("\\d{1,3}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown chapter: " + in);
        }
        return verses(book(at[0]), Integer.parseInt(at[1]), around);
    }

    private List<VerseWords.Token> tokens(Book b, int chapter, int verse) {
        return VerseWords.split(repo.verseText(b, chapter, verse).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, b.name() + " " + chapter + ":" + verse + " was not found")));
    }

    private ModelAndView verses(Book b, int chapter, Integer around) {
        ModelAndView mv = new ModelAndView("chapter :: verses");
        mv.addObject("book", b);
        mv.addObject("chapter", chapter);
        mv.addObject("around", around);
        mv.addObject("rows", around == null ? views.rows(b, chapter, repo.chapter(b, chapter)) : views.around(b, chapter, around));
        return mv;
    }

    private static ModelAndView error(String message) {
        ModelAndView mv = new ModelAndView("chapter :: xrError");
        mv.addObject("message", message);
        mv.setStatus(HttpStatus.BAD_REQUEST);
        return mv;
    }

    private static Book book(String code) {
        return Books.find(code).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown book: " + code));
    }
}
