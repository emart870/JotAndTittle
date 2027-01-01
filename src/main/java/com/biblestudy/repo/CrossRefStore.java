package com.biblestudy.repo;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.model.CrossRef;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Your own cross-references, kept beside your notes ({@link NotesStore}) in its {@code Cross-references} folder, so
 * OneDrive copies them too: one file per book, e.g. {@code 43 John.json}, holding
 * {@code {"3:16": [{"word": 3, "text": "loved", "refs": ["Rom 5:8", "1Jn 4:9-10"]}]}} in verse order, each verse's
 * words in their order (a reference to one word of a verse is {@code "Rom 5:8 @4 love"}, {@link CrossRef}). A dated copy of them all goes into the notes' {@code Backups} folder each time the app starts
 * and quits ({@code cross-references-YYYY-MM-DD.json}, the newest 30 kept).
 */
@Component
public class CrossRefStore {

    private static final Logger log = LoggerFactory.getLogger(CrossRefStore.class);
    private static final Pattern BACKUP = Pattern.compile("cross-references-\\d{4}-\\d{2}-\\d{2}\\.json");
    private static final TypeReference<Map<String, List<CrossRef>>> BOOK = new TypeReference<>() { };
    static final int BACKUPS_KEPT = 30;

    private final Path dir;
    private final Path backups;
    private final JsonMapper json = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

    @Autowired
    public CrossRefStore(NotesStore notes) {
        this(notes.folder());
    }

    /** For tests: the notes folder whose {@code Cross-references} folder to use. */
    public CrossRefStore(Path notesFolder) {
        this.dir = notesFolder.resolve("Cross-references");
        this.backups = notesFolder.resolve("Backups");
    }

    public Path folder() {
        return dir;
    }

    /** A chapter's cross-references: verse number to its words' cross-references. */
    public synchronized Map<Integer, List<CrossRef>> chapter(Book book, int chapter) {
        Map<Integer, List<CrossRef>> out = new TreeMap<>();
        String prefix = chapter + ":";
        read(book).forEach((key, refs) -> {
            if (key.startsWith(prefix)) {
                out.put(Integer.parseInt(key.substring(prefix.length())), refs);
            }
        });
        return out;
    }

    public synchronized List<CrossRef> verse(Book book, int chapter, int verse) {
        return read(book).getOrDefault(chapter + ":" + verse, List.of());
    }

    /** Adds a reference to a word of a verse, last; false if the word already has it. */
    public synchronized boolean add(Book book, int chapter, int verse, int word, String text, String ref) throws IOException {
        return add(book, chapter, verse, word, text, ref, -1);
    }

    /** Adds a reference to a word of a verse at a place in its list (-1 or past the end: last); false if it is there. */
    public synchronized boolean add(Book book, int chapter, int verse, int word, String text, String ref, int at) throws IOException {
        Map<String, List<CrossRef>> all = read(book);
        String key = chapter + ":" + verse;
        List<CrossRef> list = new ArrayList<>(all.getOrDefault(key, List.of()));
        int i = indexOf(list, word);
        if (i >= 0) {
            CrossRef old = list.get(i);
            if (old.refs().contains(ref)) {
                return false;
            }
            List<String> refs = new ArrayList<>(old.refs());
            refs.add(at < 0 || at > refs.size() ? refs.size() : at, ref);
            list.set(i, new CrossRef(word, text, refs));
        } else {
            list.add(new CrossRef(word, text, List.of(ref)));
            list.sort(Comparator.comparingInt(CrossRef::word));
        }
        all.put(key, list);
        write(book, all);
        return true;
    }

    /** Takes a reference off a word (and the word off the verse when it has none left). */
    public synchronized void remove(Book book, int chapter, int verse, int word, String ref) throws IOException {
        Map<String, List<CrossRef>> all = read(book);
        String key = chapter + ":" + verse;
        List<CrossRef> list = new ArrayList<>(all.getOrDefault(key, List.of()));
        int i = indexOf(list, word);
        if (i < 0 || !list.get(i).refs().contains(ref)) {
            return;
        }
        CrossRef old = list.get(i);
        List<String> refs = new ArrayList<>(old.refs());
        refs.remove(ref);
        if (refs.isEmpty()) {
            list.remove(i);
        } else {
            list.set(i, new CrossRef(word, old.text(), refs));
        }
        if (list.isEmpty()) {
            all.remove(key);
        } else {
            all.put(key, list);
        }
        write(book, all);
    }

    /**
     * Puts a word's references in a new order (user's request, 2026-12-12: rearranged in the fold-out's Edit); false,
     * and nothing changed, unless {@code refs} are the same references.
     */
    public synchronized boolean reorder(Book book, int chapter, int verse, int word, List<String> refs) throws IOException {
        Map<String, List<CrossRef>> all = read(book);
        String key = chapter + ":" + verse;
        List<CrossRef> list = new ArrayList<>(all.getOrDefault(key, List.of()));
        int i = indexOf(list, word);
        if (i < 0) {
            return false;
        }
        CrossRef old = list.get(i);
        if (refs.size() != old.refs().size() || !new java.util.HashSet<>(refs).equals(new java.util.HashSet<>(old.refs()))) {
            return false;
        }
        list.set(i, new CrossRef(word, old.text(), List.copyOf(refs)));
        all.put(key, list);
        write(book, all);
        return true;
    }

    /**
     * Puts one of a word's references in place of another, where that one stood (the user's request, 2026-12-30: the
     * word it points to is changed); false, and nothing changed, if the old one is gone or the new one is there.
     */
    public synchronized boolean replace(Book book, int chapter, int verse, int word, String ref, String by) throws IOException {
        Map<String, List<CrossRef>> all = read(book);
        String key = chapter + ":" + verse;
        List<CrossRef> list = new ArrayList<>(all.getOrDefault(key, List.of()));
        int i = indexOf(list, word);
        if (i < 0) {
            return false;
        }
        CrossRef old = list.get(i);
        List<String> refs = new ArrayList<>(old.refs());
        int at = refs.indexOf(ref);
        if (at < 0 || refs.contains(by)) {
            return false;
        }
        refs.set(at, by);
        list.set(i, new CrossRef(word, old.text(), refs));
        all.put(key, list);
        write(book, all);
        return true;
    }

    /** A cross-reference seen from where it points: the verse and word it was added on, and what it points to. */
    public record Back(Book book, int chapter, int verse, int index, String word, String ref, CrossRef.Target target) {
    }

    /**
     * Every cross-reference that points into a chapter (its first verse in it), from anywhere, in Bible order of
     * where it was added: what makes each cross-reference go both ways (user's request, 2026-12-12).
     */
    public synchronized List<Back> pointingInto(Book book, int chapter) {
        List<Back> out = new ArrayList<>();
        for (Book from : Books.all()) {
            read(from).forEach((key, refs) -> {
                int colon = key.indexOf(':');
                int c = Integer.parseInt(key.substring(0, colon));
                int v = Integer.parseInt(key.substring(colon + 1));
                for (CrossRef r : refs) {
                    for (String code : r.refs()) {
                        CrossRef.stored(code).filter(t -> t.book().equals(book) && t.chapter() == chapter)
                                .ifPresent(t -> out.add(new Back(from, c, v, r.word(), r.text(), code, t)));
                    }
                }
            });
        }
        return out;
    }

    private static int indexOf(List<CrossRef> list, int word) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).word() == word) {
                return i;
            }
        }
        return -1;
    }

    // ---------------------------------------------------------------- backups

    /** Every cross-reference: book code to its verses, in Bible order. */
    public synchronized Map<String, Map<String, List<CrossRef>>> all() {
        Map<String, Map<String, List<CrossRef>>> all = new LinkedHashMap<>();
        for (Book b : Books.all()) {
            Map<String, List<CrossRef>> refs = read(b);
            if (!refs.isEmpty()) {
                all.put(b.code(), refs);
            }
        }
        return all;
    }

    /** Writes today's copy of every cross-reference into the backups and keeps the newest 30; nothing if there are none. */
    public synchronized Optional<Path> backup(LocalDate day) throws IOException {
        Map<String, Map<String, List<CrossRef>>> all = all();
        if (all.isEmpty()) {
            return Optional.empty();
        }
        Files.createDirectories(backups);
        Path file = backups.resolve("cross-references-" + day + ".json");
        NotesStore.writeAtomically(file, json.writeValueAsString(all));
        List<Path> old;
        try (Stream<Path> files = Files.list(backups)) {
            old = files.filter(p -> BACKUP.matcher(p.getFileName().toString()).matches())
                    .sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed())
                    .skip(BACKUPS_KEPT).toList();
        }
        for (Path p : old) {
            Files.deleteIfExists(p);
        }
        return Optional.of(file);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void backupOnStart() {
        backupQuietly();
    }

    @PreDestroy
    public void backupOnQuit() {
        backupQuietly();
    }

    private void backupQuietly() {
        try {
            backup(LocalDate.now()).ifPresent(p -> log.info("Cross-references backed up to {}", p));
        } catch (IOException | RuntimeException e) {
            log.warn("Could not back up the cross-references in {}", dir, e);
        }
    }

    // ---------------------------------------------------------------- files

    private Path file(Book book) {
        return dir.resolve(String.format("%02d %s.json", book.id(), book.name()));
    }

    private Map<String, List<CrossRef>> read(Book book) {
        Path file = file(book);
        Map<String, List<CrossRef>> refs = new TreeMap<>(NotesStore.BY_VERSE);
        if (!Files.exists(file)) {
            return refs;
        }
        try {
            refs.putAll(json.readValue(Files.readString(file, StandardCharsets.UTF_8), BOOK));
            return refs;
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Could not read the cross-references in " + file + ": " + e.getMessage(), e);
        }
    }

    private void write(Book book, Map<String, List<CrossRef>> refs) throws IOException {
        Files.createDirectories(dir);
        Path file = file(book);
        if (refs.isEmpty()) {
            Files.deleteIfExists(file);
            return;
        }
        NotesStore.writeAtomically(file, json.writeValueAsString(refs));
    }
}
