package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.repo.NotesStore;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Your notes on verses (kept by {@link NotesStore}), for the verse page's notes box (grammar.js): save one verse,
 * move the notes the browser used to keep into the files, and export or import every note. Writes take JSON or a
 * PUT, which another website can't send to this app without the browser asking it first (and it doesn't allow
 * that), so only the app's own pages can change notes.
 */
@RestController
public class NotesController {

    private static final Pattern BROWSER_KEY = Pattern.compile("bibleStudy\\.notes\\.([1-3]?[A-Za-z]+)\\.(\\d+)\\.(\\d+)");

    private final NotesStore notes;

    public NotesController(NotesStore notes) {
        this.notes = notes;
    }

    @GetMapping(value = "/notes/{book}/{chapter}/{verse}", produces = "text/plain;charset=UTF-8")
    public String get(@PathVariable String book, @PathVariable int chapter, @PathVariable int verse) {
        return notes.get(book(book), chapter, verse);
    }

    @PutMapping(value = "/notes/{book}/{chapter}/{verse}", consumes = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<Void> put(@PathVariable String book, @PathVariable int chapter, @PathVariable int verse,
                                    @RequestBody(required = false) String text) throws IOException {
        notes.put(book(book), chapter, verse, text);
        return ResponseEntity.noContent().build();
    }

    /** The notes the browser kept (localStorage keys bibleStudy.notes.Jhn.3.16 to their text), added to the files. */
    @PostMapping(value = "/notes/from-browser", consumes = MediaType.APPLICATION_JSON_VALUE)
    public NotesStore.Merged fromBrowser(@RequestBody Map<String, String> stored) throws IOException {
        Map<String, Map<String, String>> byBook = new LinkedHashMap<>();
        int skipped = 0;
        for (Map.Entry<String, String> e : stored.entrySet()) {
            Matcher m = BROWSER_KEY.matcher(e.getKey());
            if (!m.matches()) {
                skipped++;
                continue;
            }
            byBook.computeIfAbsent(m.group(1), k -> new LinkedHashMap<>()).put(m.group(2) + ":" + m.group(3), e.getValue());
        }
        NotesStore.Merged merged = notes.merge(byBook);
        return new NotesStore.Merged(merged.added(), merged.combined(), merged.same(), merged.skipped() + skipped);
    }

    /** Every note, as a file to download. */
    @GetMapping("/notes/export")
    public ResponseEntity<byte[]> export() {
        String name = "Jot & Tittle notes " + LocalDate.now() + ".json";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(name, StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(notes.export().getBytes(StandardCharsets.UTF_8));
    }

    /** An exported file (or a backup), added to the notes without losing any. */
    @PostMapping(value = "/notes/import", consumes = MediaType.APPLICATION_JSON_VALUE)
    public NotesStore.Merged importNotes(@RequestBody String file) throws IOException {
        Map<String, Map<String, String>> incoming;
        try {
            incoming = notes.parse(file);
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That file isn't a notes file from this app.");
        }
        return notes.merge(incoming);
    }

    private static Book book(String code) {
        return Books.find(code).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown book: " + code));
    }
}
