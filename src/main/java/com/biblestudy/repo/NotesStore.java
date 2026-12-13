package com.biblestudy.repo;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The reader's own notes on verses, kept as files so they outlive the browser and the computer: by default in
 * {@code OneDrive\Jot & Tittle\Notes} (OneDrive copies them to the cloud), else in the app's own folder. One file per
 * book, e.g. {@code 43 John.json}, holding {@code {"3:16": "text"}} in verse order. A dated copy of every note goes
 * into {@code Backups} each time the app starts and quits (the newest 30 are kept). {@code bible.notes-dir} sets
 * another folder (the dev preview uses {@code data/dev-notes}).
 */
@Component
public class NotesStore {

    private static final Logger log = LoggerFactory.getLogger(NotesStore.class);
    private static final Pattern BOOK_FILE = Pattern.compile("(\\d{2}) .+\\.json");
    private static final Pattern VERSE = Pattern.compile("(\\d+):(\\d+)");
    private static final Pattern BACKUP = Pattern.compile("notes-\\d{4}-\\d{2}-\\d{2}\\.json");
    private static final TypeReference<Map<String, String>> NOTES = new TypeReference<>() { };
    private static final TypeReference<Map<String, Map<String, String>>> ALL = new TypeReference<>() { };
    static final int BACKUPS_KEPT = 30;

    private final Path dir;
    private final boolean inOneDrive;
    private final JsonMapper json = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

    @Autowired
    public NotesStore(@Value("${bible.notes-dir:}") String configured, @Value("${bible.home:.}") String home) {
        String oneDrive = System.getenv("OneDrive");
        if (!configured.isBlank()) {
            dir = Path.of(configured).toAbsolutePath().normalize();
        } else if (oneDrive != null && Files.isDirectory(Path.of(oneDrive))) {
            dir = Path.of(oneDrive, "Jot & Tittle", "Notes");
        } else {
            dir = Path.of(home, "notes").toAbsolutePath().normalize();
        }
        inOneDrive = oneDrive != null && dir.startsWith(Path.of(oneDrive));
    }

    /** For tests: notes in the given folder. */
    public NotesStore(Path dir) {
        this.dir = dir;
        this.inOneDrive = false;
    }

    public Path folder() {
        return dir;
    }

    /** Where the notes are, in words: "OneDrive › Jot & Tittle › Notes", or the folder's path. */
    public String place() {
        if (inOneDrive) {
            Path oneDrive = Path.of(System.getenv("OneDrive"));
            List<String> parts = new ArrayList<>(List.of("OneDrive"));
            oneDrive.relativize(dir).forEach(p -> parts.add(p.toString()));
            return String.join(" › ", parts);
        }
        return dir.toString();
    }

    // ---------------------------------------------------------------- one verse

    public synchronized String get(Book book, int chapter, int verse) {
        return read(book).getOrDefault(chapter + ":" + verse, "");
    }

    /** A chapter's notes: verse number to its note (verses with none left out). */
    public synchronized Map<Integer, String> chapter(Book book, int chapter) {
        Map<Integer, String> out = new TreeMap<>();
        String prefix = chapter + ":";
        read(book).forEach((key, text) -> {
            if (key.startsWith(prefix)) {
                out.put(Integer.parseInt(key.substring(prefix.length())), text);
            }
        });
        return out;
    }

    /** Saves the note on a verse; an empty note is removed (and a book with no notes left loses its file). */
    public synchronized void put(Book book, int chapter, int verse, String text) throws IOException {
        Map<String, String> notes = read(book);
        String key = chapter + ":" + verse;
        if (text == null || text.isBlank()) {
            if (notes.remove(key) == null) {
                return;
            }
        } else {
            notes.put(key, text);
        }
        write(book, notes);
    }

    // ---------------------------------------------------------------- every verse

    /** Every note: book code to {"3:16": text}, in Bible order. */
    public synchronized Map<String, Map<String, String>> all() {
        Map<String, Map<String, String>> all = new LinkedHashMap<>();
        for (Book b : Books.all()) {
            Map<String, String> notes = read(b);
            if (!notes.isEmpty()) {
                all.put(b.code(), notes);
            }
        }
        return all;
    }

    /** What a merge did: notes added, notes combined with a different note already there, notes already there. */
    public record Merged(int added, int combined, int same, int skipped) {
    }

    /**
     * Adds notes (from an import, or from the browser where they used to be kept) without losing any: a verse with
     * no note gets it, the same note is left alone, and a different note is added below the one already there.
     * Unknown books and verse labels are skipped.
     */
    public synchronized Merged merge(Map<String, Map<String, String>> incoming) throws IOException {
        int added = 0, combined = 0, same = 0, skipped = 0;
        for (Map.Entry<String, Map<String, String>> byBook : incoming.entrySet()) {
            Optional<Book> book = Books.find(byBook.getKey());
            if (book.isEmpty() || byBook.getValue() == null) {
                skipped += byBook.getValue() == null ? 1 : byBook.getValue().size();
                continue;
            }
            Map<String, String> notes = read(book.get());
            boolean changed = false;
            for (Map.Entry<String, String> note : byBook.getValue().entrySet()) {
                String text = note.getValue();
                if (!VERSE.matcher(note.getKey()).matches() || text == null) {
                    skipped++;
                    continue;
                }
                if (text.isBlank()) {
                    continue;
                }
                String old = notes.get(note.getKey());
                if (old == null || old.isBlank()) {
                    notes.put(note.getKey(), text);
                    added++;
                    changed = true;
                } else if (old.strip().contains(text.strip())) {
                    same++;
                } else {
                    notes.put(note.getKey(), old.stripTrailing() + "\n\n" + text);
                    combined++;
                    changed = true;
                }
            }
            if (changed) {
                write(book.get(), notes);
            }
        }
        return new Merged(added, combined, same, skipped);
    }

    /** Every note as one JSON document (the export, and the format of the backups). */
    public String export() {
        return json.writeValueAsString(all());
    }

    /** Reads an export or a backup. */
    public Map<String, Map<String, String>> parse(String text) {
        return json.readValue(text, ALL);
    }

    // ---------------------------------------------------------------- backups

    /**
     * Writes today's copy of every note to {@code Backups/notes-YYYY-MM-DD.json} (replacing an earlier copy from
     * today) and keeps the newest 30. Nothing is written when there are no notes.
     */
    public synchronized Optional<Path> backup(LocalDate day) throws IOException {
        Map<String, Map<String, String>> all = all();
        if (all.isEmpty()) {
            return Optional.empty();
        }
        Path backups = dir.resolve("Backups");
        Files.createDirectories(backups);
        Path file = backups.resolve("notes-" + day + ".json");
        writeAtomically(file, json.writeValueAsString(all));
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
            backup(LocalDate.now()).ifPresent(p -> log.info("Notes backed up to {}", p));
        } catch (IOException | RuntimeException e) {
            log.warn("Could not back up the notes in {}", dir, e);
        }
    }

    // ---------------------------------------------------------------- files

    private Path file(Book book) {
        return dir.resolve(String.format("%02d %s.json", book.id(), book.name()));
    }

    private Map<String, String> read(Book book) {
        Path file = file(book);
        if (!Files.exists(file)) {
            // The file may carry an older name for the book: find it by its number.
            file = findById(book.id()).orElse(file);
        }
        if (!Files.exists(file)) {
            return new TreeMap<>(BY_VERSE);
        }
        try {
            Map<String, String> notes = new TreeMap<>(BY_VERSE);
            notes.putAll(json.readValue(Files.readString(file, StandardCharsets.UTF_8), NOTES));
            return notes;
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Could not read the notes in " + file + ": " + e.getMessage(), e);
        }
    }

    private Optional<Path> findById(int id) {
        if (!Files.isDirectory(dir)) {
            return Optional.empty();
        }
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(p -> {
                Matcher m = BOOK_FILE.matcher(p.getFileName().toString());
                return m.matches() && Integer.parseInt(m.group(1)) == id;
            }).findFirst();
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    private void write(Book book, Map<String, String> notes) throws IOException {
        createFolder();
        Path file = file(book);
        if (notes.isEmpty()) {
            Files.deleteIfExists(file);
            return;
        }
        writeAtomically(file, json.writeValueAsString(notes));
    }

    /** Writes a whole new file and then swaps it in, so a half-written file is never seen (or synced). */
    static void writeAtomically(Path file, String text) throws IOException {
        Path temp = file.resolveSibling(file.getFileName() + ".saving");
        Files.writeString(temp, text, StandardCharsets.UTF_8);
        try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * Makes the notes folder the first time. In OneDrive, its "Jot & Tittle" folder is set to "Always keep on this
     * device", so the notes are never only in the cloud.
     */
    private void createFolder() throws IOException {
        if (Files.isDirectory(dir)) {
            return;
        }
        Files.createDirectories(dir);
        if (inOneDrive) {
            Path pin = dir.getParent();
            try {
                new ProcessBuilder("attrib", "+P", "-U", pin.toString()).inheritIO().start().waitFor();
            } catch (IOException e) {
                log.warn("Could not set {} to stay on this device", pin, e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** "3:9" before "3:16" before "10:1". */
    static final Comparator<String> BY_VERSE = (a, b) -> {
        Matcher x = VERSE.matcher(a), y = VERSE.matcher(b);
        if (x.matches() && y.matches()) {
            int c = Integer.compare(Integer.parseInt(x.group(1)), Integer.parseInt(y.group(1)));
            return c != 0 ? c : Integer.compare(Integer.parseInt(x.group(2)), Integer.parseInt(y.group(2)));
        }
        return a.compareTo(b);
    };
}
