package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.model.NoteSearch;
import com.biblestudy.repo.BibleRepository.VerseRef;
import com.biblestudy.repo.NotesStore;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/**
 * "Your notes": every note, searchable by word or tag ({@code /notes?q=love}, {@code /notes?q=%23love}); and the
 * formatted note the verse page shows after the text box is left ({@code notes :: view}).
 */
@Controller
public class NotesPageController {

    private final NotesStore notes;
    private final NoteViews views;

    public NotesPageController(NotesStore notes, NoteViews views) {
        this.notes = notes;
        this.views = views;
    }

    /** A note found by the search, with its verse. */
    public record Found(VerseRef ref, List<List<NoteSearch.Piece>> lines) {
    }

    @GetMapping("/notes")
    public String notes(@RequestParam(name = "q", defaultValue = "") String q, Model model) {
        Map<String, Map<String, String>> all = notes.all();
        int total = all.values().stream().mapToInt(Map::size).sum();
        String query = q.strip();
        List<Found> found = NoteSearch.search(all, query).stream()
                .map(h -> new Found(new VerseRef(h.book(), h.chapter(), h.verse()), h.lines())).toList();
        model.addAttribute("q", query);
        model.addAttribute("total", total);
        model.addAttribute("found", found);
        model.addAttribute("tags", NoteSearch.tagCounts(all).entrySet().stream()
                .map(e -> new TagCount(e.getKey(), NoteViews.tagHref(e.getKey()), e.getValue(),
                        query.equalsIgnoreCase("#" + e.getKey()))).toList());
        model.addAttribute("notesPlace", notes.place());
        model.addAttribute("notesFolder", notes.folder().toString());
        return "notes";
    }

    /** A tag in the margin: how many notes have it, and whether it is the one searched for. */
    public record TagCount(String tag, String href, int count, boolean current) {
    }

    /** The note as the verse page shows it outside the text box, for the text just typed (nothing is saved). */
    @PostMapping(value = "/notes/{book}/{chapter}/{verse}/view", consumes = MediaType.TEXT_PLAIN_VALUE)
    public String view(@PathVariable String book, @PathVariable int chapter, @PathVariable int verse,
                       @RequestBody(required = false) String text, Model model) {
        Book b = Books.find(book).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown book: " + book));
        model.addAttribute("noteView", views.view(b, chapter, verse, text == null ? "" : text));
        return "notes :: view";
    }
}
