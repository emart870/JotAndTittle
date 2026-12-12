package com.biblestudy.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Searching the reader's notes (the "Your notes" page). Every word typed must be in a note; a word starting with #
 * must be one of its tags. A found note shows the lines holding the words, with the words marked.
 */
public final class NoteSearch {

    /** A piece of a shown line; {@code marked} pieces are a word searched for. */
    public record Piece(String text, boolean marked) {
    }

    /** A note found: its verse and up to three of its lines. */
    public record Hit(Book book, int chapter, int verse, List<List<Piece>> lines) {
    }

    static final int LINES_SHOWN = 3;

    private NoteSearch() {
    }

    /**
     * The notes holding every word of {@code query} (all notes when it is empty), in Bible order.
     *
     * @param notes book code to {"3:16": text}, as {@code NotesStore.all()} gives them
     */
    public static List<Hit> search(Map<String, Map<String, String>> notes, String query) {
        List<String> words = words(query);
        List<String> plainWords = words.stream().filter(w -> !w.startsWith("#")).toList();
        List<String> tags = words.stream().filter(w -> w.startsWith("#") && w.length() > 1)
                .map(w -> w.substring(1)).toList();
        List<Hit> hits = new ArrayList<>();
        for (Map.Entry<String, Map<String, String>> byBook : notes.entrySet()) {
            Optional<Book> book = Books.find(byBook.getKey());
            if (book.isEmpty()) {
                continue;
            }
            for (Map.Entry<String, String> note : byBook.getValue().entrySet()) {
                String[] cv = note.getKey().split(":");
                if (cv.length != 2 || note.getValue() == null || note.getValue().isBlank()) {
                    continue;
                }
                List<NoteText.Line> lines = NoteText.parse(note.getValue());
                String all = String.join("\n", lines.stream().map(NoteText.Line::plain).toList()).toLowerCase(Locale.ROOT);
                Set<String> noteTags = NoteText.tags(note.getValue());
                if (!plainWords.stream().allMatch(all::contains) || !noteTags.containsAll(tags)) {
                    continue;
                }
                List<String> marks = new ArrayList<>(plainWords);
                tags.forEach(t -> marks.add("#" + t));
                hits.add(new Hit(book.get(), Integer.parseInt(cv[0]), Integer.parseInt(cv[1]), shown(lines, marks)));
            }
        }
        return hits;
    }

    /** Every tag used, with the number of notes using it: the most used first. */
    public static Map<String, Integer> tagCounts(Map<String, Map<String, String>> notes) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        notes.values().forEach(byVerse -> byVerse.values()
                .forEach(text -> NoteText.tags(text).forEach(t -> counts.merge(t, 1, Integer::sum))));
        Map<String, Integer> sorted = new LinkedHashMap<>();
        counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()).thenComparing(Map.Entry.comparingByKey()))
                .forEach(e -> sorted.put(e.getKey(), e.getValue()));
        return sorted;
    }

    static List<String> words(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        return Arrays.stream(query.strip().toLowerCase(Locale.ROOT).split("\\s+")).distinct().toList();
    }

    /** The lines holding a searched word (or the first lines, with none), each cut into marked and plain pieces. */
    private static List<List<Piece>> shown(List<NoteText.Line> lines, List<String> marks) {
        List<String> texts = lines.stream().filter(l -> !l.blank()).map(NoteText.Line::plain).toList();
        List<String> chosen = marks.isEmpty() ? List.of()
                : texts.stream().filter(t -> marks.stream().anyMatch(m -> t.toLowerCase(Locale.ROOT).contains(m))).toList();
        if (chosen.isEmpty()) {
            chosen = texts;
        }
        return chosen.stream().limit(LINES_SHOWN).map(t -> pieces(t, marks)).toList();
    }

    static List<Piece> pieces(String text, List<String> marks) {
        String lower = text.toLowerCase(Locale.ROOT);
        boolean[] marked = new boolean[text.length()];
        for (String m : marks) {
            for (int i = lower.indexOf(m); i >= 0 && !m.isEmpty(); i = lower.indexOf(m, i + m.length())) {
                Arrays.fill(marked, i, Math.min(text.length(), i + m.length()), true);
            }
        }
        List<Piece> pieces = new ArrayList<>();
        int start = 0;
        for (int i = 1; i <= text.length(); i++) {
            if (i == text.length() || marked[i] != marked[start]) {
                pieces.add(new Piece(text.substring(start, i), text.isEmpty() ? false : marked[start]));
                start = i;
            }
        }
        return pieces;
    }
}
