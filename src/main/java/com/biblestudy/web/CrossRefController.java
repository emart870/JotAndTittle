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

    /** What the page sends to add one: the word's place in the verse, the verse as typed, and where in the word's list
     *  (left out: last; Undo puts one back where it was). */
    public record Add(int word, String ref, Integer at) {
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
            return error(t.label() + " isn't in the Bible.");
        }
        if (t.book().equals(b) && t.chapter() == chapter && t.first() <= verse && verse <= t.last()) {
            return error(t.whole() ? "That is this verse's own chapter." : "That is this verse.");
        }
        if (!store.add(b, chapter, verse, add.word(), whole ? "" : tokens.get(add.word()).word(), t.code(), add.at() == null ? -1 : add.at())) {
            return error(t.label() + " is already there.");
        }
        return shown(in, b, chapter, around);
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
