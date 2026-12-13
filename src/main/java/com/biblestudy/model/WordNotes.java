package com.biblestudy.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Notes on words, kept inside your note on the verse (the user's picks of 2026-12-12: "Inside your verse note", the
 * word named in quotes). A word (or a few words) of the verse in quotes, then braces, {@code “earth”{ … }}, is a note on
 * that word: everything inside the braces, on one line or many, and nothing after them (the user's change of
 * 2026-12-12, from a heading with a colon that took every line after it). {@code “world” 2{ … }} is the second "world"
 * when the verse has it more than once (no number: the first). Braces may nest; braces still open at the end of the
 * note run to the end (while it is being written). Quotes whose words are not in the verse are ordinary text.
 * Capitals, commas, curly or straight quotes and apostrophes don't matter.
 */
public final class WordNotes {

    /** A word's note: its words' places in the verse ({@link VerseWords} tokens, from 0, first to last) and its text. */
    public record Section(int first, int last, String text) {
    }

    /** Quoted words, maybe a number, and the opening brace. */
    private static final Pattern OPEN = Pattern.compile("[“\"]([^”\"\\n]+)[”\"][ \\t]*(\\d+)?[ \\t]*\\{");

    private WordNotes() {
    }

    /** The word notes in a verse note, in the order they are written; two on the same words make one. */
    public static List<Section> read(String note, List<VerseWords.Token> tokens) {
        List<Section> out = new ArrayList<>();
        if (note == null || note.isBlank()) {
            return out;
        }
        List<String> words = tokens.stream().map(t -> norm(t.word())).toList();
        Matcher m = OPEN.matcher(note);
        int from = 0;
        while (from < note.length() && m.find(from)) {
            int[] at = place(m.group(1), m.group(2), words);
            if (at == null) {
                from = m.start() + 1;   // ordinary text: look on from just after its opening quote
                continue;
            }
            int close = closing(note, m.end());
            add(out, at[0], at[1], note.substring(m.end(), close));
            from = Math.min(note.length(), close + 1);
        }
        return out;
    }

    /** The verse note without its notes on words (what is about the whole verse), trimmed. */
    public static String outside(String note, List<VerseWords.Token> tokens) {
        if (note == null || note.isBlank()) {
            return "";
        }
        List<String> words = tokens.stream().map(t -> norm(t.word())).toList();
        StringBuilder out = new StringBuilder();
        Matcher m = OPEN.matcher(note);
        int from = 0, kept = 0;
        while (from < note.length() && m.find(from)) {
            if (place(m.group(1), m.group(2), words) == null) {
                from = m.start() + 1;
                continue;
            }
            out.append(note, kept, m.start());
            int close = closing(note, m.end());
            kept = from = Math.min(note.length(), close + 1);
        }
        out.append(note, Math.min(kept, note.length()), note.length());
        return out.toString().replaceAll("\n{3,}", "\n\n").strip();
    }

    /** Where the brace opened just before {@code start} closes (the end of the note if it never does). */
    public static int closing(String note, int start) {
        int depth = 1;
        for (int i = start; i < note.length(); i++) {
            char c = note.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}' && --depth == 0) {
                return i;
            }
        }
        return note.length();
    }

    /** The places of the quoted words in the verse (the n-th time they are there); null if they aren't. */
    static int[] place(String quoted, String number, List<String> words) {
        List<String> want = new ArrayList<>();
        for (String w : quoted.trim().split("\\s+")) {
            String n = norm(w);
            if (!n.isEmpty()) {
                want.add(n);
            }
        }
        if (want.isEmpty()) {
            return null;
        }
        int n = number == null ? 1 : Integer.parseInt(number);
        int seen = 0;
        for (int i = 0; i + want.size() <= words.size(); i++) {
            if (words.subList(i, i + want.size()).equals(want) && ++seen == n) {
                return new int[] {i, i + want.size() - 1};
            }
        }
        return null;
    }

    private static void add(List<Section> out, int first, int last, String text) {
        String t = text.strip();
        for (int i = 0; i < out.size(); i++) {
            Section s = out.get(i);
            if (s.first() == first && s.last() == last) {
                out.set(i, new Section(first, last, (s.text() + "\n\n" + t).strip()));
                return;
            }
        }
        out.add(new Section(first, last, t));
    }

    /** A word as notes compare it: lower case, curly apostrophes straight, no marks. */
    public static String norm(String word) {
        return word == null ? "" : word.toLowerCase(Locale.ROOT).replace('’', '\'').replace('‘', '\'')
                .replaceAll("[^\\p{L}\\p{N}']", "");
    }
}
