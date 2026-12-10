package com.biblestudy.data;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Marks which English words of each BSB verse translate which Hebrew or Greek word, from the Berean Standard
 * Bible's translation tables (public domain). Each table row is one Hebrew/Greek word with its Strong's number and
 * the BSB English for it, in English order. Those English phrases are found, in order, in the verse text, and
 * stored as character ranges in {@code verses.tags}: {@code "0,16,H7225;17,20,H0430;..."}. The Strong's page uses
 * them to bold the English for the word being looked up.
 */
final class BsbTags {

    private static final Logger log = LoggerFactory.getLogger(BsbTags.class);

    private static final Pattern VERSE_ID = Pattern.compile("^(.+?) (\\d+):(\\d+)$");
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+(?:['’][\\p{L}]+)*");
    /** How far ahead (in words) a phrase may be found after the previous one. */
    private static final int LOOKAHEAD = 12;

    // Columns of bsb_tables.tsv
    private static final int LANGUAGE = 4;
    private static final int STR_HEB = 10;
    private static final int STR_GRK = 11;
    private static final int VERSE = 12;
    private static final int ENGLISH = 18;

    private BsbTags() {
    }

    /** A phrase of English and the Strong's number it translates. */
    record Phrase(String strongs, String english) {
    }

    record Token(String word, int start, int end) {
    }

    static void run(Connection db, Path file) throws IOException, SQLException {
        if (!Files.exists(file)) {
            log.warn("{} is missing; English words won't be matched to Strong's numbers", file);
            return;
        }
        Map<String, Book> byName = new HashMap<>();
        for (Book b : Books.all()) {
            byName.put(b.bsbName(), b);
        }
        Map<String, List<Phrase>> verses = new HashMap<>();
        try (BufferedReader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            in.readLine(); // header
            String current = null;
            String line;
            while ((line = in.readLine()) != null) {
                String[] c = line.split("\t", -1);
                if (c.length <= ENGLISH) {
                    continue;
                }
                if (!c[VERSE].isBlank()) {
                    current = c[VERSE].trim();
                }
                String number = c[LANGUAGE].trim().equals("Greek") ? c[STR_GRK] : c[STR_HEB];
                String strongs = strongs(c[LANGUAGE].trim(), number);
                String english = c[ENGLISH].trim();
                if (current != null && strongs != null && !english.isEmpty()) {
                    verses.computeIfAbsent(current, k -> new ArrayList<>()).add(new Phrase(strongs, english));
                }
            }
        }

        Map<String, String> text = new HashMap<>();
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("SELECT book_id, chapter, verse, text FROM verses")) {
            while (rs.next()) {
                text.put(rs.getInt(1) + ":" + rs.getInt(2) + ":" + rs.getInt(3), rs.getString(4));
            }
        }
        int tagged = 0;
        try (PreparedStatement ps = db.prepareStatement(
                "UPDATE verses SET tags = ? WHERE book_id = ? AND chapter = ? AND verse = ?")) {
            for (Map.Entry<String, List<Phrase>> e : verses.entrySet()) {
                Matcher m = VERSE_ID.matcher(e.getKey());
                Book book = m.matches() ? byName.get(m.group(1)) : null;
                if (book == null) {
                    continue;
                }
                int chapter = Integer.parseInt(m.group(2));
                int verse = Integer.parseInt(m.group(3));
                String verseText = text.get(book.id() + ":" + chapter + ":" + verse);
                if (verseText == null) {
                    continue;
                }
                String tags = tags(verseText, e.getValue());
                if (!tags.isEmpty()) {
                    ps.setString(1, tags);
                    ps.setInt(2, book.id());
                    ps.setInt(3, chapter);
                    ps.setInt(4, verse);
                    ps.addBatch();
                    tagged++;
                }
            }
            ps.executeBatch();
        }
        log.info("Matched English words to Strong's numbers in {} verses", tagged);
    }

    /** "Greek", "1722" to "G1722"; null if there is no number. */
    static String strongs(String language, String number) {
        String digits = number == null ? "" : number.replaceAll("\\D", "");
        if (digits.isEmpty() || digits.length() > 4) {
            return null;
        }
        return (language.equals("Greek") ? "G" : "H") + "0".repeat(4 - digits.length()) + digits;
    }

    /** Finds each phrase, in order, in the verse text: "start,end,strongs;..." (end exclusive). */
    static String tags(String verseText, List<Phrase> phrases) {
        List<Token> tokens = tokens(verseText);
        StringBuilder out = new StringBuilder();
        int cursor = 0;
        for (Phrase p : phrases) {
            List<String> words = tokens(clean(p.english())).stream().map(Token::word).toList();
            if (words.isEmpty()) {
                continue;
            }
            int last = Math.min(tokens.size() - words.size(), cursor + LOOKAHEAD);
            for (int i = cursor; i <= last; i++) {
                if (matches(tokens, i, words)) {
                    Token first = tokens.get(i);
                    Token end = tokens.get(i + words.size() - 1);
                    if (!out.isEmpty()) {
                        out.append(';');
                    }
                    out.append(first.start()).append(',').append(end.end()).append(',').append(p.strongs());
                    cursor = i + words.size();
                    break;
                }
            }
        }
        return out.toString();
    }

    /** Leaves out the table's markers: "[was]" is "was"; "-", "vvv" and ". . ." have no English. */
    private static String clean(String english) {
        String s = english.replace("[", "").replace("]", "").replace(". . .", " ");
        return s.equals("-") || s.equals("vvv") ? "" : s;
    }

    private static boolean matches(List<Token> tokens, int at, List<String> words) {
        for (int k = 0; k < words.size(); k++) {
            if (!tokens.get(at + k).word().equals(words.get(k))) {
                return false;
            }
        }
        return true;
    }

    static List<Token> tokens(String text) {
        List<Token> out = new ArrayList<>();
        Matcher m = WORD.matcher(text);
        while (m.find()) {
            out.add(new Token(m.group().toLowerCase(Locale.ROOT).replace('’', '\''), m.start(), m.end()));
        }
        return out;
    }
}
