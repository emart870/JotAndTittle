package com.biblestudy.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The 66 books, plus parsing of references people type, like "John 3:16" or "1 cor 13". */
public final class Books {

    private static final List<Book> ALL = new ArrayList<>();
    private static final Map<String, Book> BY_KEY = new HashMap<>();

    static {
        String[][] data = {
            // code, display name, BSB name, extra abbreviations
            {"Gen", "Genesis", "Genesis", "gn"},
            {"Exo", "Exodus", "Exodus", "ex,exod"},
            {"Lev", "Leviticus", "Leviticus", "lv"},
            {"Num", "Numbers", "Numbers", "nm,nb"},
            {"Deu", "Deuteronomy", "Deuteronomy", "dt"},
            {"Jos", "Joshua", "Joshua", "josh,jsh"},
            {"Jdg", "Judges", "Judges", "judg,jg"},
            {"Rut", "Ruth", "Ruth", "rth,ru"},
            {"1Sa", "1 Samuel", "1 Samuel", "1sam,1sm"},
            {"2Sa", "2 Samuel", "2 Samuel", "2sam,2sm"},
            {"1Ki", "1 Kings", "1 Kings", "1kgs,1kg"},
            {"2Ki", "2 Kings", "2 Kings", "2kgs,2kg"},
            {"1Ch", "1 Chronicles", "1 Chronicles", "1chr,1chron"},
            {"2Ch", "2 Chronicles", "2 Chronicles", "2chr,2chron"},
            {"Ezr", "Ezra", "Ezra", ""},
            {"Neh", "Nehemiah", "Nehemiah", ""},
            {"Est", "Esther", "Esther", "esth"},
            {"Job", "Job", "Job", "jb"},
            {"Psa", "Psalms", "Psalm", "ps,psalm,pss,psm"},
            {"Pro", "Proverbs", "Proverbs", "prov,prv"},
            {"Ecc", "Ecclesiastes", "Ecclesiastes", "eccl,qoh"},
            {"Sng", "Song of Solomon", "Song of Solomon", "song,songofsongs,sos,canticles"},
            {"Isa", "Isaiah", "Isaiah", "is"},
            {"Jer", "Jeremiah", "Jeremiah", "jr"},
            {"Lam", "Lamentations", "Lamentations", ""},
            {"Ezk", "Ezekiel", "Ezekiel", "ezek,eze"},
            {"Dan", "Daniel", "Daniel", "dn"},
            {"Hos", "Hosea", "Hosea", ""},
            {"Jol", "Joel", "Joel", "jl"},
            {"Amo", "Amos", "Amos", ""},
            {"Oba", "Obadiah", "Obadiah", "obad"},
            {"Jon", "Jonah", "Jonah", "jnh"},
            {"Mic", "Micah", "Micah", ""},
            {"Nam", "Nahum", "Nahum", "nah"},
            {"Hab", "Habakkuk", "Habakkuk", ""},
            {"Zep", "Zephaniah", "Zephaniah", "zeph"},
            {"Hag", "Haggai", "Haggai", ""},
            {"Zec", "Zechariah", "Zechariah", "zech"},
            {"Mal", "Malachi", "Malachi", ""},
            {"Mat", "Matthew", "Matthew", "mt,matt"},
            {"Mrk", "Mark", "Mark", "mk,mr,mar"},
            {"Luk", "Luke", "Luke", "lk"},
            {"Jhn", "John", "John", "jn,jhn"},
            {"Act", "Acts", "Acts", ""},
            {"Rom", "Romans", "Romans", "rm"},
            {"1Co", "1 Corinthians", "1 Corinthians", "1cor"},
            {"2Co", "2 Corinthians", "2 Corinthians", "2cor"},
            {"Gal", "Galatians", "Galatians", ""},
            {"Eph", "Ephesians", "Ephesians", ""},
            {"Php", "Philippians", "Philippians", "phil,php,pp"},
            {"Col", "Colossians", "Colossians", ""},
            {"1Th", "1 Thessalonians", "1 Thessalonians", "1thess,1thes"},
            {"2Th", "2 Thessalonians", "2 Thessalonians", "2thess,2thes"},
            {"1Ti", "1 Timothy", "1 Timothy", "1tim"},
            {"2Ti", "2 Timothy", "2 Timothy", "2tim"},
            {"Tit", "Titus", "Titus", ""},
            {"Phm", "Philemon", "Philemon", "philem,phm"},
            {"Heb", "Hebrews", "Hebrews", ""},
            {"Jas", "James", "James", "jm"},
            {"1Pe", "1 Peter", "1 Peter", "1pet,1pt"},
            {"2Pe", "2 Peter", "2 Peter", "2pet,2pt"},
            {"1Jn", "1 John", "1 John", "1jhn,1jo"},
            {"2Jn", "2 John", "2 John", "2jhn,2jo"},
            {"3Jn", "3 John", "3 John", "3jhn,3jo"},
            {"Jud", "Jude", "Jude", "jud,jde"},
            {"Rev", "Revelation", "Revelation", "rv,revelations,apocalypse"},
        };
        for (int i = 0; i < data.length; i++) {
            String[] row = data[i];
            Book book = new Book(i + 1, row[0], row[1], row[2]);
            ALL.add(book);
            BY_KEY.put(normalize(row[0]), book);
            BY_KEY.put(normalize(row[1]), book);
            BY_KEY.put(normalize(row[2]), book);
            for (String alias : row[3].split(",")) {
                if (!alias.isBlank()) {
                    BY_KEY.put(normalize(alias), book);
                }
            }
        }
    }

    private Books() {
    }

    public static List<Book> all() {
        return Collections.unmodifiableList(ALL);
    }

    public static List<Book> oldTestament() {
        return ALL.subList(0, 39);
    }

    public static List<Book> newTestament() {
        return ALL.subList(39, 66);
    }

    public static Book byId(int id) {
        return ALL.get(id - 1);
    }

    /** Finds a book by its code, name or a common abbreviation, e.g. "Jhn", "john", "1 cor". */
    public static Optional<Book> find(String text) {
        String key = normalize(text);
        if (key.isEmpty()) {
            return Optional.empty();
        }
        Book exact = BY_KEY.get(key);
        if (exact != null) {
            return Optional.of(exact);
        }
        // Otherwise accept an unambiguous start of a book name, e.g. "deut" or "rev".
        Book match = null;
        for (Book book : ALL) {
            if (normalize(book.name()).startsWith(key)) {
                if (match != null) {
                    return Optional.empty(); // ambiguous, e.g. "jo"
                }
                match = book;
            }
        }
        return Optional.ofNullable(match);
    }

    /** A parsed reference. chapter and verse may be null when the user typed only a book or a chapter. */
    public record Reference(Book book, Integer chapter, Integer verse) {
    }

    private static final Pattern REFERENCE = Pattern.compile(
            "^\\s*(.*?)\\s*(\\d+)?(?:\\s*[:.\\s]\\s*(\\d+))?\\s*$");

    /** Parses text like "John 3:16", "gen 1", "1 Cor 13.4", "Psalm 23" or "Ruth". */
    public static Optional<Reference> parseReference(String input) {
        if (input == null) {
            return Optional.empty();
        }
        String text = input.trim().toLowerCase(Locale.ROOT)
                .replaceFirst("^(iii|third)\\s+", "3 ")
                .replaceFirst("^(ii|second)\\s+", "2 ")
                .replaceFirst("^(i|first)\\s+", "1 ");
        Matcher m = REFERENCE.matcher(text);
        if (!m.matches()) {
            return Optional.empty();
        }
        String bookPart = m.group(1);
        String chapter = m.group(2);
        String verse = m.group(3);
        // "1 John" alone: the regex can take the "1" as the book part; handle a bare leading digit.
        if (bookPart.matches("[1-3]") && chapter == null) {
            return Optional.empty();
        }
        return find(bookPart).map(book -> new Reference(
                book,
                chapter == null ? null : Integer.valueOf(chapter),
                verse == null ? null : Integer.valueOf(verse)));
    }

    static String normalize(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }
}
