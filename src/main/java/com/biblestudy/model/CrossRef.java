package com.biblestudy.model;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Your own cross-references on one word of a verse: the word's place in the verse ({@link VerseWords}, from 0), the
 * word itself (so it can be found again if the place is ever off), and the verses it points to, each kept as
 * "Rom 5:8" or "1Jn 4:9-10" (the book's code, so a renamed book still reads).
 */
public record CrossRef(int word, String text, List<String> refs) {

    /**
     * A verse, verses of one chapter ("1 John 1:7-9"), or a whole chapter ("John 1": verse 0; the user's request,
     * 2026-12-12) that a cross-reference points to.
     */
    public record Target(Book book, int chapter, int verse, Integer end) {

        /** Whether it is a whole chapter. */
        public boolean whole() {
            return verse == 0;
        }

        /** As it is kept: "Rom 5:8", "1Jn 4:9-10", "Jhn 1". */
        public String code() {
            return book.code() + " " + chapter + (whole() ? "" : ":" + verse + (end != null ? "-" + end : ""));
        }

        /** As it is shown: "Romans 5:8", "1 John 4:9–10", "John 1". */
        public String label() {
            return book.name() + " " + chapter + (whole() ? "" : ":" + verse + (end != null ? "–" + end : ""));
        }

        /** Its page: the verse's, or the chapter's. */
        public String url() {
            return whole() ? "/chapter/" + book.code() + "/" + chapter : "/verse/" + book.code() + "/" + chapter + "/" + verse;
        }

        /** Its first verse (a whole chapter's is 1). */
        public int first() {
            return whole() ? 1 : verse;
        }

        /** Its last verse (a whole chapter's: as far as it goes). */
        public int last() {
            return whole() ? Integer.MAX_VALUE : end != null ? end : verse;
        }
    }

    private static final Pattern STORED = Pattern.compile("^(\\S+) (\\d+)(?::(\\d+)(?:-(\\d+))?)?$");
    /** "1 John 4:9-10", "rom 5.8–10": a verse, then the range's last verse. */
    private static final Pattern RANGE = Pattern.compile("^(.*?\\d+\\s*[:.]\\s*\\d+)\\s*[-–—]\\s*(\\d+)\\s*$");
    /** Reads a kept reference ("Rom 5:8", "1Jn 4:9-10", "Jhn 1"). */
    public static Optional<Target> stored(String code) {
        Matcher m = STORED.matcher(code == null ? "" : code.trim());
        if (!m.matches()) {
            return Optional.empty();
        }
        return Books.find(m.group(1)).map(b -> new Target(b, Integer.parseInt(m.group(2)),
                m.group(3) == null ? 0 : Integer.parseInt(m.group(3)), m.group(4) == null ? null : Integer.parseInt(m.group(4))));
    }

    /**
     * Reads a verse as someone types it, as forgivingly as the search box ("rom 5 8", "Jhon 3:16", "1 John 4:9-10").
     * "John 1" is the whole chapter. Empty when it is none of these. Whether the verses exist is not checked.
     */
    public static Optional<Target> typed(String text) {
        String t = text == null ? "" : text.trim();
        Integer end = null;
        Matcher m = RANGE.matcher(t);
        if (m.matches()) {
            t = m.group(1);
            end = Integer.parseInt(m.group(2));
        }
        Optional<Books.Reference> ref = Books.parseLooseReference(t);
        if (ref.isEmpty() || ref.get().chapter() == null) {
            return Optional.empty();
        }
        Books.Reference r = ref.get();
        if (r.verse() == null) {
            return end == null ? Optional.of(new Target(r.book(), r.chapter(), 0, null)) : Optional.empty();
        }
        if (end != null && end <= r.verse()) {
            end = end == r.verse().intValue() ? null : -1;
        }
        if (end != null && end < 0) {
            return Optional.empty();
        }
        return Optional.of(new Target(r.book(), r.chapter(), r.verse(), end));
    }
}
