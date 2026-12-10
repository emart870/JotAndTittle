package com.biblestudy.data;

import com.biblestudy.data.LxxAlignment.Unit;
import com.biblestudy.data.LxxAlignment.VerseLabel;
import com.biblestudy.model.LxxBooks;
import com.biblestudy.model.LxxBooks.LxxBook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Adds the Greek Old Testament (LXX) to the database:
 * <ul>
 *   <li>{@code lxx_words}: every word of the Rahlfs LXX with its Strong's number, gloss and grammar;</li>
 *   <li>{@code lxx_english}: Brenton's English translation of the LXX (LXX2012 wording), by LXX verse;</li>
 *   <li>{@code lxx_map}: which LXX verse(s) each Hebrew verse corresponds to (the numbering often differs,
 *       e.g. Psalm 23 is Psalm 22 in the LXX and Jeremiah 31:31 is Jeremiah 38:31);</li>
 *   <li>{@code word_lxx}: for each Hebrew word, the Greek word(s) the LXX translated it with.</li>
 * </ul>
 * The link between Hebrew and Greek comes from the CATSS parallel text, which pairs each Hebrew word (or short
 * phrase) with its Greek translation. Each CATSS line is matched to the TAHOT Hebrew words and the Rahlfs Greek
 * words by spelling. Inside a line, each Greek word goes to the Hebrew word part (e.g. the prefix "in" or the
 * main word "beginning") it is most often paired with across the whole Bible.
 */
final class LxxImporter {

    private static final Logger log = LoggerFactory.getLogger(LxxImporter.class);

    /** "2CH 35:19a ...": verses only the LXX has keep a letter, as in the Rahlfs text (2 Chronicles 35:19a-d). */
    private static final Pattern BRENTON_ROW = Pattern.compile("^([1-3A-Z]{3}) (\\d+):(\\d+[a-z]?) (.*)$");
    private static final Pattern GREEK_STRONGS = Pattern.compile("^G(\\d{1,4})$");
    private static final Set<String> SKIPPED_CATSS = Set.of("07.JoshA.par", "09.JudgesA.par", "45.DanielOG.par");

    private final Connection db;
    private final Path dir;

    LxxImporter(Connection db, Path rawDir) {
        this.db = db;
        this.dir = rawDir;
    }

    static List<String> tables() {
        return List.of("lxx_words", "lxx_english", "lxx_map", "word_lxx", "lxx_verse_ref");
    }

    void run() throws IOException, SQLException {
        createTables();
        Rahlfs lxx = loadRahlfs();
        writeWords(lxx);
        importBrenton();
        align(lxx);
        try (Statement st = db.createStatement()) {
            st.execute("CREATE INDEX idx_lxx_words_verse ON lxx_words(book, chapter, verse, position)");
            st.execute("CREATE INDEX idx_lxx_words_strongs ON lxx_words(strongs)");
            st.execute("CREATE INDEX idx_lxx_map ON lxx_map(book_id, heb_chapter, heb_verse)");
            st.execute("CREATE INDEX idx_word_lxx ON word_lxx(word_id)");
            st.execute("CREATE INDEX idx_word_lxx_tag ON word_lxx(tag)");
            st.execute("CREATE INDEX idx_word_lxx_greek ON word_lxx(lxx_word_id)");
        }
    }

    private void createTables() throws SQLException {
        try (Statement st = db.createStatement()) {
            for (String table : tables()) {
                st.execute("DROP TABLE IF EXISTS " + table);
            }
            st.execute("""
                    CREATE TABLE lxx_words (
                        id INTEGER PRIMARY KEY,      -- Rahlfs word number
                        book TEXT NOT NULL,          -- Rahlfs book name, e.g. Ps, 1/3Kgs, 2Esdr
                        chapter INTEGER NOT NULL,
                        verse TEXT NOT NULL,         -- may have a letter, e.g. 29a
                        position INTEGER NOT NULL,
                        original TEXT NOT NULL, translit TEXT, gloss TEXT,
                        grammar TEXT,                -- CATSS code, e.g. V.AAI3S
                        strongs TEXT,                -- e.g. G0746, or null for words with no Strong's number
                        lemma TEXT)""");
            st.execute("""
                    CREATE TABLE lxx_english (
                        book TEXT NOT NULL, chapter INTEGER NOT NULL, verse TEXT NOT NULL, text TEXT NOT NULL,
                        source TEXT NOT NULL,        -- LXX2012, or Brenton 1851 where LXX2012 has no text
                        PRIMARY KEY (book, chapter, verse))""");
            // The English Bible verse page for each LXX verse (the reverse of lxx_map), for LXX concordance links.
            st.execute("""
                    CREATE TABLE lxx_verse_ref (
                        lxx_book TEXT NOT NULL, lxx_chapter INTEGER NOT NULL, lxx_verse TEXT NOT NULL,
                        book_id INTEGER NOT NULL, chapter INTEGER NOT NULL, verse INTEGER NOT NULL,
                        PRIMARY KEY (lxx_book, lxx_chapter, lxx_verse))""");
            st.execute("""
                    CREATE TABLE lxx_map (
                        book_id INTEGER NOT NULL, heb_chapter INTEGER NOT NULL, heb_verse INTEGER NOT NULL,
                        lxx_book TEXT NOT NULL, lxx_chapter INTEGER NOT NULL, lxx_verse TEXT NOT NULL,
                        sort INTEGER NOT NULL)""");
            st.execute("""
                    CREATE TABLE word_lxx (
                        word_id INTEGER NOT NULL,    -- Hebrew word (words.id)
                        tag TEXT NOT NULL,           -- which part of it, e.g. H9003 (prefix) or H7225
                        lxx_word_id INTEGER NOT NULL,
                        sort INTEGER NOT NULL)""");
        }
    }

    // ---------------------------------------------------------------- Rahlfs words

    /** The Rahlfs LXX, one array entry per word (index = word number), and the word range of each verse. */
    private record Rahlfs(String[] text, String[] translit, String[] gloss, String[] grammar, String[] strongs,
                          String[] lemma, Map<String, int[]> verses, Map<Integer, VerseLabel> verseAt) {
    }

    private Rahlfs loadRahlfs() throws IOException {
        Path lxx = dir.resolve("lxx");
        String[] text = readColumn(lxx.resolve("text_accented.csv"));
        int n = text.length;
        Rahlfs r = new Rahlfs(text,
                readColumn(lxx.resolve("final_transliteration_SBL.csv"), n),
                readColumn(lxx.resolve("beta.csv"), n),
                readColumn(lxx.resolve("patched_623693.csv"), n),
                readColumn(lxx.resolve("final_Strongs.csv"), n),
                readColumn(lxx.resolve("OSSP_lexemes.csv"), n),
                new HashMap<>(), new LinkedHashMap<>());

        List<int[]> starts = new ArrayList<>();
        List<VerseLabel> labels = new ArrayList<>();
        try (BufferedReader in = Files.newBufferedReader(lxx.resolve("E-verse.csv"), StandardCharsets.UTF_8)) {
            String line;
            while ((line = in.readLine()) != null) {
                String[] c = line.replace("﻿", "").split("\t");
                if (c.length < 3 || !c[0].matches("\\d+")) {
                    continue;
                }
                starts.add(new int[]{Integer.parseInt(c[0])});
                labels.add(VerseLabel.parse(c[2].replace("「", "").replace("」", "")));
            }
        }
        for (int i = 0; i < starts.size(); i++) {
            VerseLabel label = labels.get(i);
            if (label == null) {
                continue; // e.g. the Odes, which have no verse numbers in this file
            }
            int start = starts.get(i)[0];
            int end = i + 1 < starts.size() ? starts.get(i + 1)[0] : n;
            r.verses().putIfAbsent(key(label.book(), label.chapter(), label.verse()), new int[]{start, end});
            r.verseAt().put(start, label);
        }
        return r;
    }

    private static String[] readColumn(Path file) throws IOException {
        Map<Integer, String> values = new HashMap<>();
        int max = 0;
        try (BufferedReader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = in.readLine()) != null) {
                String[] c = line.replace("﻿", "").split("\t", -1);
                if (c[0].matches("\\d+")) {
                    int id = Integer.parseInt(c[0]);
                    values.put(id, c.length > 1 ? c[c.length - 1].trim() : "");
                    max = Math.max(max, id);
                }
            }
        }
        String[] out = new String[max + 1];
        values.forEach((id, v) -> out[id] = v);
        return out;
    }

    private static String[] readColumn(Path file, int size) throws IOException {
        String[] values = readColumn(file);
        String[] out = new String[size];
        System.arraycopy(values, 0, out, 0, Math.min(size, values.length));
        return out;
    }

    private void writeWords(Rahlfs r) throws SQLException {
        try (PreparedStatement ps = db.prepareStatement("""
                INSERT INTO lxx_words(id, book, chapter, verse, position, original, translit, gloss, grammar,
                                      strongs, lemma)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")) {
            int count = 0;
            for (Map.Entry<Integer, VerseLabel> e : r.verseAt().entrySet()) {
                VerseLabel label = e.getValue();
                int[] range = r.verses().get(key(label.book(), label.chapter(), label.verse()));
                if (range == null || range[0] != e.getKey()) {
                    continue; // a repeated verse label
                }
                for (int id = range[0], pos = 1; id < range[1]; id++) {
                    if (r.text()[id] == null || r.text()[id].isBlank()) {
                        continue;
                    }
                    ps.setInt(1, id);
                    ps.setString(2, label.book());
                    ps.setInt(3, label.chapter());
                    ps.setString(4, label.verse());
                    ps.setInt(5, pos++);
                    ps.setString(6, r.text()[id]);
                    ps.setString(7, blankToNull(r.translit()[id]));
                    ps.setString(8, gloss(r.gloss()[id]));
                    ps.setString(9, blankToNull(r.grammar()[id]));
                    ps.setString(10, strongs(r.strongs()[id]));
                    ps.setString(11, blankToNull(r.lemma()[id]));
                    ps.addBatch();
                    if (++count % 5000 == 0) {
                        ps.executeBatch();
                    }
                }
            }
            ps.executeBatch();
            log.info("Imported {} LXX words", count);
        }
    }

    /** "G746" becomes "G0746"; anything else (blank) is null. */
    static String strongs(String value) {
        if (value == null) {
            return null;
        }
        Matcher m = GREEK_STRONGS.matcher(value.trim());
        return m.matches() ? String.format("G%04d", Integer.parseInt(m.group(1))) : null;
    }

    /** "origin;<br>beginning" becomes "origin; beginning". */
    static String gloss(String value) {
        return value == null ? null : blankToNull(value.replaceAll("<br\\s*/?>", " ").replaceAll("\\s+", " "));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String key(String book, int chapter, String verse) {
        return book + "|" + chapter + "|" + verse;
    }

    // ---------------------------------------------------------------- English LXX

    /** LXX2012 book codes that differ from the 1851 Brenton file's. */
    private static final Map<String, String> LXX2012_CODES = Map.of("EST", "ESG", "DAN", "DNG");
    /** LXX2012 starts the first verse of each Psalm with the Hebrew Psalm number, e.g. "(51) ". */
    private static final Pattern PSALM_NUMBER = Pattern.compile("^\\(\\d+\\)\\s*");

    /**
     * lxx_english: the LXX2012 wording (Brenton updated to modern American English), cut to the LXX verse
     * numbering of Brenton's 1851 edition (see {@link EnglishLxxAligner}). Where LXX2012 has nothing for a verse
     * (it leaves out Nehemiah, for example), the 1851 wording is kept and marked as such.
     */
    private void importBrenton() throws IOException, SQLException {
        Map<String, String> rahlfsByBrenton = new HashMap<>();
        for (LxxBook b : LxxBooks.all()) {
            rahlfsByBrenton.putIfAbsent(b.brenton(), b.rahlfs());
        }
        Map<String, List<EnglishLxxAligner.Verse>> brenton = readVpl(dir.resolve(SourceFiles.LXX_ENGLISH), Map.of());
        Map<String, List<EnglishLxxAligner.Verse>> modern = readVpl(dir.resolve(SourceFiles.LXX_ENGLISH_MODERN),
                LXX2012_CODES);
        try (PreparedStatement ps = db.prepareStatement(
                "INSERT OR REPLACE INTO lxx_english(book, chapter, verse, text, source) VALUES (?, ?, ?, ?, ?)")) {
            int updated = 0;
            int old = 0;
            for (Map.Entry<String, List<EnglishLxxAligner.Verse>> e : brenton.entrySet()) {
                String book = rahlfsByBrenton.get(e.getKey());
                if (book == null) {
                    continue;
                }
                Map<String, String> aligned = EnglishLxxAligner.align(e.getValue(),
                        modern.getOrDefault(e.getKey(), List.of()));
                for (EnglishLxxAligner.Verse v : e.getValue()) {
                    String[] ref = v.key().split(":");
                    String text = aligned.get(v.key());
                    ps.setString(1, book);
                    ps.setInt(2, Integer.parseInt(ref[0]));
                    ps.setString(3, ref[1]);
                    ps.setString(4, text != null ? text : v.text());
                    ps.setString(5, text != null ? "LXX2012" : "Brenton 1851");
                    ps.addBatch();
                    if (text != null) {
                        updated++;
                    } else {
                        old++;
                    }
                }
            }
            ps.executeBatch();
            log.info("English LXX: {} verses in LXX2012 wording, {} kept from Brenton 1851", updated, old);
        }
    }

    /** A verse-per-line file ("GEN 1:1 In the beginning...") by book code, keys "chapter:verse", in file order. */
    private static Map<String, List<EnglishLxxAligner.Verse>> readVpl(Path file, Map<String, String> renameBooks)
            throws IOException {
        Map<String, List<EnglishLxxAligner.Verse>> books = new LinkedHashMap<>();
        try (BufferedReader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = in.readLine()) != null) {
                Matcher m = BRENTON_ROW.matcher(line.replace("\uFEFF", ""));
                if (!m.matches() || m.group(4).isBlank()) {
                    continue;
                }
                String book = renameBooks.getOrDefault(m.group(1), m.group(1));
                String text = PSALM_NUMBER.matcher(m.group(4).trim()).replaceFirst("");
                books.computeIfAbsent(book, k -> new ArrayList<>())
                        .add(new EnglishLxxAligner.Verse(m.group(2) + ":" + m.group(3), text));
            }
        }
        return books;
    }

    // ---------------------------------------------------------------- alignment

    /** A Hebrew word: its consonants, the base Strong's numbers of its parts, and its main part. */
    private record HebrewWord(long id, String consonants, List<String> tags, String mainTag) {
    }

    /** A CATSS line with where it belongs, and the Hebrew and Greek words it was matched to. */
    private static final class Line {
        final LxxBook book;
        final int chapter;
        final int verse;
        final String lxxKey;
        final Unit unit;
        final List<HebrewWord> hebrew = new ArrayList<>();
        final List<Integer> greek = new ArrayList<>();

        Line(LxxBook book, int chapter, int verse, String lxxKey, Unit unit) {
            this.book = book;
            this.chapter = chapter;
            this.verse = verse;
            this.lxxKey = lxxKey;
            this.unit = unit;
        }
    }

    private void align(Rahlfs r) throws IOException, SQLException {
        List<Line> lines = readCatss();
        Map<String, List<HebrewWord>> hebrewVerses = loadHebrew();

        // Match each LXX verse's Greek words to the Rahlfs words of that verse.
        Map<String, List<Line>> byLxxVerse = new LinkedHashMap<>();
        Map<String, List<Line>> byHebrewVerse = new LinkedHashMap<>();
        for (Line line : lines) {
            byLxxVerse.computeIfAbsent(line.lxxKey, k -> new ArrayList<>()).add(line);
            byHebrewVerse.computeIfAbsent(line.book.code() + "|" + line.chapter + "|" + line.verse,
                    k -> new ArrayList<>()).add(line);
        }
        long greekTokens = 0;
        long greekMatched = 0;
        for (Map.Entry<String, List<Line>> e : byLxxVerse.entrySet()) {
            int[] range = r.verses().get(e.getKey());
            List<Line> owner = new ArrayList<>();
            List<String> tokens = new ArrayList<>();
            for (Line line : e.getValue()) {
                for (String t : line.unit.greek()) {
                    owner.add(line);
                    tokens.add(t);
                }
            }
            greekTokens += tokens.size();
            if (range == null) {
                continue;
            }
            List<String> words = new ArrayList<>();
            for (int id = range[0]; id < range[1]; id++) {
                words.add(r.text()[id] == null ? "" : LxxAlignment.greekLetters(r.text()[id]));
            }
            int[] match = LxxAlignment.match(tokens, words);
            for (int i = 0; i < match.length; i++) {
                if (match[i] >= 0) {
                    owner.get(i).greek.add(range[0] + match[i]);
                    greekMatched++;
                }
            }
        }

        // Match each Hebrew verse's CATSS Hebrew to the TAHOT words of that verse.
        long hebrewWords = 0;
        long hebrewMatched = 0;
        List<Long> alignedWords = new ArrayList<>();
        for (Map.Entry<String, List<Line>> e : byHebrewVerse.entrySet()) {
            List<HebrewWord> verse = hebrewVerses.get(e.getKey());
            if (verse == null) {
                continue;
            }
            hebrewWords += verse.size();
            List<Line> owner = new ArrayList<>();
            List<String> tokens = new ArrayList<>();
            for (Line line : e.getValue()) {
                for (String t : line.unit.hebrew()) {
                    owner.add(line);
                    tokens.add(t);
                }
            }
            List<String> words = verse.stream().map(HebrewWord::consonants).toList();
            int[] match = LxxAlignment.match(tokens, words);
            for (int i = 0; i < match.length; i++) {
                if (match[i] >= 0) {
                    HebrewWord w = verse.get(match[i]);
                    owner.get(i).hebrew.add(w);
                    alignedWords.add(w.id());
                    hebrewMatched++;
                }
            }
        }
        log.info("LXX alignment: {}/{} Hebrew words and {}/{} CATSS Greek words matched",
                hebrewMatched, hebrewWords, greekMatched, greekTokens);

        writeMap(lines, r);
        writeVerseRefs(r);
        writeWordLinks(lines, r);
        try (PreparedStatement ps = db.prepareStatement("UPDATE words SET lxx_aligned = 1 WHERE id = ?")) {
            for (long id : alignedWords) {
                ps.setLong(1, id);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private List<Line> readCatss() throws IOException {
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir.resolve("catss"), "*.par")) {
            ds.forEach(files::add);
        }
        files.sort(null);
        List<Line> lines = new ArrayList<>();
        for (Path file : files) {
            if (SKIPPED_CATSS.contains(file.getFileName().toString())) {
                continue; // other Greek versions of Joshua, Judges and Daniel; Rahlfs/Brenton follow the ones kept
            }
            try (BufferedReader in = Files.newBufferedReader(file, StandardCharsets.ISO_8859_1)) {
                LxxBook book = null;
                int chapter = 0;
                int verse = 0;
                String text;
                while ((text = in.readLine()) != null) {
                    VerseLabel header = text.indexOf('\t') < 0 ? VerseLabel.parse(text) : null;
                    if (header != null) {
                        book = LxxBooks.byCatss(header.book()).orElse(null);
                        chapter = header.chapter();
                        verse = header.verseNumber();
                        continue;
                    }
                    Unit unit = book == null ? null : LxxAlignment.parseLine(text);
                    if (unit == null) {
                        continue;
                    }
                    int lxxChapter = unit.lxxChapter() != 0 ? unit.lxxChapter() : chapter;
                    if (lxxChapter == chapter) {
                        lxxChapter += book.chapterOffset();
                    }
                    String lxxVerse = unit.lxxVerse() != null ? unit.lxxVerse() : String.valueOf(verse);
                    lines.add(new Line(book, chapter, verse, key(book.rahlfs(), lxxChapter, lxxVerse), unit));
                }
            }
        }
        return lines;
    }

    /** The Old Testament words, by book code and Hebrew chapter and verse, in text order. */
    private Map<String, List<HebrewWord>> loadHebrew() throws SQLException {
        Map<String, List<HebrewWord>> verses = new HashMap<>();
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("""
                     SELECT w.id, b.code, w.heb_chapter, w.heb_verse, w.original, w.tags, w.main_tag
                     FROM words w JOIN books b ON b.id = w.book_id
                     WHERE w.book_id <= 39 ORDER BY w.id""")) {
            while (rs.next()) {
                Set<String> tags = new LinkedHashSet<>();
                for (String t : rs.getString(6).split(" ")) {
                    if (!t.isBlank()) {
                        tags.add(BibleImporter.baseStrongs(t));
                    }
                }
                String main = rs.getString(7);
                verses.computeIfAbsent(rs.getString(2) + "|" + rs.getInt(3) + "|" + rs.getInt(4),
                        k -> new ArrayList<>()).add(new HebrewWord(rs.getLong(1),
                        LxxAlignment.hebrewConsonants(rs.getString(5)), List.copyOf(tags),
                        main == null ? null : BibleImporter.baseStrongs(main)));
            }
        }
        return verses;
    }

    /** lxx_map: for each Hebrew verse, the LXX verses its CATSS lines point to (only those Rahlfs has). */
    private void writeMap(List<Line> lines, Rahlfs r) throws SQLException {
        Map<String, Integer> bookIds = new HashMap<>();
        try (Statement st = db.createStatement(); ResultSet rs = st.executeQuery("SELECT id, code FROM books")) {
            while (rs.next()) {
                bookIds.put(rs.getString(2), rs.getInt(1));
            }
        }
        Set<String> written = new HashSet<>();
        try (PreparedStatement ps = db.prepareStatement("""
                INSERT INTO lxx_map(book_id, heb_chapter, heb_verse, lxx_book, lxx_chapter, lxx_verse, sort)
                VALUES (?, ?, ?, ?, ?, ?, ?)""")) {
            int sort = 0;
            for (Line line : lines) {
                if (!r.verses().containsKey(line.lxxKey)
                        || !written.add(line.book.code() + "|" + line.chapter + "|" + line.verse + "|" + line.lxxKey)) {
                    continue;
                }
                String[] k = line.lxxKey.split("\\|");
                ps.setInt(1, bookIds.get(line.book.code()));
                ps.setInt(2, line.chapter);
                ps.setInt(3, line.verse);
                ps.setString(4, k[0]);
                ps.setInt(5, Integer.parseInt(k[1]));
                ps.setString(6, k[2]);
                ps.setInt(7, sort++);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /**
     * lxx_verse_ref: for every LXX verse of the 39 books, the English Bible verse page that shows it. Taken from
     * the alignment where possible (Psalm 22:1 in the LXX is Psalm 23:1); otherwise the same chapter and verse,
     * or failing that the page of the LXX verse before it (e.g. for the LXX's extra verses like 1 Kings 2:46a).
     */
    private void writeVerseRefs(Rahlfs r) throws SQLException {
        Map<String, int[]> aligned = new HashMap<>();
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("""
                     SELECT m.lxx_book, m.lxx_chapter, m.lxx_verse, w.book_id, w.chapter, w.verse
                     FROM lxx_map m
                     JOIN (SELECT DISTINCT book_id, heb_chapter, heb_verse, chapter, verse FROM words
                           WHERE book_id <= 39) w
                       ON w.book_id = m.book_id AND w.heb_chapter = m.heb_chapter AND w.heb_verse = m.heb_verse
                     ORDER BY m.sort, w.chapter, w.verse""")) {
            while (rs.next()) {
                aligned.putIfAbsent(key(rs.getString(1), rs.getInt(2), rs.getString(3)),
                        new int[]{rs.getInt(4), rs.getInt(5), rs.getInt(6)});
            }
        }
        Set<String> englishVerses = new HashSet<>();
        Map<String, Integer> bookIds = new HashMap<>();
        try (Statement st = db.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT book_id, chapter, verse FROM verses")) {
                while (rs.next()) {
                    englishVerses.add(rs.getInt(1) + "|" + rs.getInt(2) + "|" + rs.getInt(3));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT id, code FROM books")) {
                while (rs.next()) {
                    bookIds.put(rs.getString(2), rs.getInt(1));
                }
            }
        }
        try (PreparedStatement ps = db.prepareStatement("""
                INSERT OR IGNORE INTO lxx_verse_ref(lxx_book, lxx_chapter, lxx_verse, book_id, chapter, verse)
                VALUES (?, ?, ?, ?, ?, ?)""")) {
            int[] previous = null;
            String previousBook = null;
            for (VerseLabel label : r.verseAt().values()) {
                LxxBook book = bookFor(label.book(), label.chapter());
                if (book == null) {
                    continue; // books outside the Hebrew Bible (e.g. Tobit, Sirach)
                }
                int[] ref = aligned.get(key(label.book(), label.chapter(), label.verse()));
                if (ref == null) {
                    int id = bookIds.get(book.code());
                    int chapter = label.chapter() - book.chapterOffset();
                    if (label.verse().matches("\\d+") && englishVerses.contains(id + "|" + chapter + "|" + label.verse())) {
                        ref = new int[]{id, chapter, Integer.parseInt(label.verse())};
                    } else if (label.book().equals(previousBook)) {
                        ref = previous;
                    }
                }
                if (ref != null) {
                    ps.setString(1, label.book());
                    ps.setInt(2, label.chapter());
                    ps.setString(3, label.verse());
                    ps.setInt(4, ref[0]);
                    ps.setInt(5, ref[1]);
                    ps.setInt(6, ref[2]);
                    ps.addBatch();
                    previous = ref;
                    previousBook = label.book();
                }
            }
            ps.executeBatch();
        }
    }

    /** The Hebrew Bible book an LXX chapter belongs to: 2 Esdras 1-10 is Ezra, 11-23 Nehemiah. */
    private static LxxBook bookFor(String rahlfs, int chapter) {
        LxxBook found = null;
        for (LxxBook b : LxxBooks.all()) {
            if (b.rahlfs().equals(rahlfs) && chapter > b.chapterOffset()
                    && (found == null || b.chapterOffset() > found.chapterOffset())) {
                found = b;
            }
        }
        return found;
    }

    /**
     * word_lxx: within each CATSS line, gives each Greek word to the Hebrew word part it goes with best.
     * "Best" is measured over the whole Bible by the Dice score 2·both / (hebrew + greek): how often the two
     * appear in the same line compared with how often each appears at all. A Greek word that never co-occurs
     * with any part goes to the main word when the line has only one Hebrew word, and is otherwise left out.
     */
    private void writeWordLinks(List<Line> lines, Rahlfs r) throws SQLException {
        Map<String, Integer> hebrewCount = new HashMap<>();
        Map<String, Integer> greekCount = new HashMap<>();
        Map<String, Integer> pairCount = new HashMap<>();
        for (Line line : lines) {
            Set<String> hs = new TreeSet<>();
            line.hebrew.forEach(w -> hs.addAll(w.tags()));
            Set<String> gs = new TreeSet<>();
            for (int id : line.greek) {
                String g = greekKey(r, id);
                if (g != null) {
                    gs.add(g);
                }
            }
            hs.forEach(h -> hebrewCount.merge(h, 1, Integer::sum));
            gs.forEach(g -> greekCount.merge(g, 1, Integer::sum));
            for (String h : hs) {
                for (String g : gs) {
                    pairCount.merge(h + "|" + g, 1, Integer::sum);
                }
            }
        }

        try (PreparedStatement ps = db.prepareStatement(
                "INSERT INTO word_lxx(word_id, tag, lxx_word_id, sort) VALUES (?, ?, ?, ?)")) {
            int sort = 0;
            int links = 0;
            for (Line line : lines) {
                if (line.hebrew.isEmpty()) {
                    continue;
                }
                for (int id : line.greek) {
                    String g = greekKey(r, id);
                    if (g == null) {
                        continue;
                    }
                    HebrewWord bestWord = null;
                    String bestTag = null;
                    double best = 0;
                    for (HebrewWord w : line.hebrew) {
                        for (String h : w.tags()) {
                            int both = pairCount.getOrDefault(h + "|" + g, 0);
                            double dice = both == 0 ? 0 : 2.0 * both / (hebrewCount.get(h) + greekCount.get(g));
                            if (dice > best) {
                                best = dice;
                                bestWord = w;
                                bestTag = h;
                            }
                        }
                    }
                    if (bestWord == null && line.hebrew.size() == 1 && line.hebrew.get(0).mainTag() != null) {
                        bestWord = line.hebrew.get(0);
                        bestTag = bestWord.mainTag();
                    }
                    if (bestWord == null) {
                        continue;
                    }
                    ps.setLong(1, bestWord.id());
                    ps.setString(2, bestTag);
                    ps.setInt(3, id);
                    ps.setInt(4, sort++);
                    ps.addBatch();
                    if (++links % 5000 == 0) {
                        ps.executeBatch();
                    }
                }
            }
            ps.executeBatch();
            log.info("Linked {} LXX Greek words to Hebrew words", links);
        }
    }

    /** The Strong's number of a Greek word, or its dictionary form for words with no number. */
    private static String greekKey(Rahlfs r, int id) {
        String s = strongs(r.strongs()[id]);
        if (s != null) {
            return s;
        }
        String lemma = blankToNull(r.lemma()[id]);
        return lemma == null ? null : "L:" + lemma;
    }
}
