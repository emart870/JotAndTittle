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

    /** Text that is still only (the start of) a book's name: "Psa", "1 jo", "song of"; not "Psa 23". */
    private static final Pattern BOOK_SO_FAR = Pattern.compile("^\\s*(?:[1-3]\\s*)?\\p{L}[\\p{L} .]*$");

    /**
     * Books to suggest while a book's name is being typed (the cross-reference field): first the book it is a code or
     * short form of ("jn": John), then those whose name starts with it ("Psa": Psalms), then those with a code or
     * short form that does ("jnh": Jonah), then those whose name has it inside ("john": 1 John, 2 John, 3 John), each
     * group in Bible order. Nothing once a chapter is typed.
     */
    public static List<Book> suggest(String text, int max) {
        if (text == null || !BOOK_SO_FAR.matcher(text).matches()) {
            return List.of();
        }
        String key = normalize(text);
        Book exact = BY_KEY.get(key); // "jn" is John's own short form, ahead of Jonah's "jnh"
        List<List<Book>> groups = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (Book book : ALL) {
            if (book == exact) {
                groups.get(0).add(book);
            } else if (normalize(book.name()).startsWith(key) || normalize(book.bsbName()).startsWith(key)) {
                groups.get(1).add(book);
            } else if (BY_KEY.entrySet().stream().anyMatch(e -> e.getValue() == book && e.getKey().startsWith(key))) {
                groups.get(2).add(book);
            } else if (normalize(book.name()).contains(key)) {
                groups.get(3).add(book);
            }
        }
        return groups.stream().flatMap(List::stream).limit(max).toList();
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

    /** A book's number (optional), its name, a chapter and a verse, with or without spaces: "jhon3", "1 jhon 3:16". */
    private static final Pattern LOOSE_REFERENCE = Pattern.compile(
            "^([1-3])?\\s*([a-z][a-z .']*?)\\s*(\\d+)?(?:\\s*[:.\\s]\\s*(\\d+))?$");

    /**
     * Like {@link #parseReference}, but forgiving: no space is needed between the book and the chapter ("John3"), and
     * a misspelt book name is read as the book spelt most like it ("Jhon 3" is John 3, "Mathew 5" Matthew 5,
     * "Revelatoin" Revelation). Empty if no book's name is close enough.
     */
    public static Optional<Reference> parseLooseReference(String input) {
        Optional<Reference> exact = parseReference(input);
        if (exact.isPresent() || input == null) {
            return exact;
        }
        String text = input.trim().toLowerCase(Locale.ROOT)
                .replaceFirst("^(iii|third)\\s+", "3 ")
                .replaceFirst("^(ii|second)\\s+", "2 ")
                .replaceFirst("^(i|first)\\s+", "1 ");
        Matcher m = LOOSE_REFERENCE.matcher(text);
        if (!m.matches()) {
            return Optional.empty();
        }
        String number = m.group(1) == null ? "" : m.group(1);
        Optional<Book> book = find(number + m.group(2)).or(() -> closestBook(number + normalize(m.group(2))));
        return book.map(b -> new Reference(b,
                m.group(3) == null ? null : Integer.valueOf(m.group(3)),
                m.group(4) == null ? null : Integer.valueOf(m.group(4))));
    }

    /**
     * The book whose name (or code or abbreviation) is spelt most like {@code key} ("jhon" is John): a letter out for
     * up to 5 letters, two up to 8, three for longer names. A full name beats a code at the same distance ("jhon" is
     * John, one from "john", not Jonah, one from its code "jon"); a tie between names goes to the first in the Bible.
     */
    static Optional<Book> closestBook(String key) {
        if (key.replaceAll("[0-9]", "").length() < 3) {
            return Optional.empty();
        }
        int max = key.length() <= 5 ? 1 : key.length() <= 8 ? 2 : 3;
        Book best = null;
        int bestRank = Integer.MAX_VALUE;
        for (Map.Entry<String, Book> e : BY_KEY.entrySet()) {
            int d = EnglishSearch.distance(key, e.getKey(), max);
            if (d > max) {
                continue;
            }
            boolean name = e.getKey().equals(normalize(e.getValue().name()))
                    || e.getKey().equals(normalize(e.getValue().bsbName()));
            int rank = (d * 2 + (name ? 0 : 1)) * 100 + e.getValue().id();
            if (rank < bestRank) {
                bestRank = rank;
                best = e.getValue();
            }
        }
        return Optional.ofNullable(best);
    }

    static String normalize(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }
}
