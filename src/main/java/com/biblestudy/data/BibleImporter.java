package com.biblestudy.data;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.model.GrammarCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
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
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds the SQLite database from the STEPBible and BSB source files the first time the app starts
 * (or whenever {@link #SCHEMA_VERSION} changes). Later starts skip straight to serving pages.
 */
@Component
public class BibleImporter implements InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(BibleImporter.class);

    /** Bump this when the tables or the parsing change, to force a rebuild on the next start. */
    static final String SCHEMA_VERSION = "15";

    /**
     * "Gen.1.1#01=L" or "Gen.31.55(32.1)#01=L". Groups: 1 book, 2 chapter, 3 verse (English numbering),
     * 4-5 Hebrew chapter and verse when they differ, 6 word number, 7 type.
     */
    private static final Pattern WORD_REF = Pattern.compile(
            "^([1-3A-Z][A-Za-z]{2})\\.(\\d+)\\.(\\d+)(?:\\((\\d+)\\.(\\d+)\\))?[^#]*#(\\d+)=(\\S+)");
    private static final Pattern STRONG_TAG = Pattern.compile("[HG]\\d{4}[A-Za-z]?");
    private static final Pattern MAIN_TAG = Pattern.compile("\\{([HG]\\d{4}[A-Za-z]?)}");
    private static final Pattern PUNCTUATION_TAG = Pattern.compile("\\\\[HG]\\d{4}[A-Za-z]?");
    private static final Pattern GREEK_TAG = Pattern.compile("([HG]\\d{4}[A-Za-z]?)=(\\S*)\\s*$");
    private static final Pattern LEXICON_ROW = Pattern.compile("^[HG]\\d{4}[A-Za-z]?\\t");
    private static final Pattern LEXICON_REF =
            Pattern.compile("<ref=['\"]([1-3A-Z][A-Za-z]{2})\\.(\\d+)\\.(\\d+)[^'\"]*['\"]>(.*?)</ref>");
    private static final Pattern BSB_ROW = Pattern.compile("^(.+?) (\\d+):(\\d+)\\t(.*)$");

    private final DataSource dataSource;
    private final Path dataDir;
    private final Path dbDir;

    public BibleImporter(DataSource dataSource, @Value("${bible.data-dir}") Path dataDir,
                         @Value("${bible.home:.}") String home) {
        this.dataSource = dataSource;
        this.dataDir = dataDir;
        // A String, not a Path: Spring would read "." as a place on the classpath (target/classes), not the
        // working folder that the database address in application.properties means.
        this.dbDir = Path.of(home, "data").toAbsolutePath().normalize();
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        // SQLite creates the database file but not its folder, and "data" is not in the repository: a fresh
        // copy started with mvnw has no such folder ("SQLITE_CANTOPEN: unable to open database file").
        Files.createDirectories(dbDir);
        try (Connection db = dataSource.getConnection()) {
            if (SCHEMA_VERSION.equals(readVersion(db))) {
                return;
            }
            log.info("Building the Bible database (first start only, about a minute)...");
            SourceFiles.downloadMissing(dataDir);
            long start = System.currentTimeMillis();
            build(db);
            log.info("Bible database ready in {} s", (System.currentTimeMillis() - start) / 1000);
        }
    }

    /**
     * The schema version of the existing database, or null if there is no database yet. Any other error
     * (such as the file being busy) is thrown, so it can never cause a rebuild over a working database.
     */
    static String readVersion(Connection db) throws SQLException {
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("SELECT value FROM meta WHERE key = 'schema_version'")) {
            return rs.next() ? rs.getString(1) : null;
        } catch (SQLException e) {
            if (String.valueOf(e.getMessage()).contains("no such table")) {
                return null; // a new, empty database
            }
            throw e;
        }
    }

    private void build(Connection db) throws SQLException, IOException {
        try (Statement st = db.createStatement()) {
            st.execute("PRAGMA journal_mode = OFF");
            st.execute("PRAGMA synchronous = OFF");
        }
        db.setAutoCommit(false);
        try {
            createTables(db);
            insertBooks(db);
            Map<String, LexiconEntry> lexicon = new HashMap<>();
            Map<String, LexiconEntry> lexiconByBase = new HashMap<>();
            importLexicon(db, dataDir.resolve(SourceFiles.HEBREW_LEXICON), lexicon, lexiconByBase);
            importLexicon(db, dataDir.resolve(SourceFiles.GREEK_LEXICON), lexicon, lexiconByBase);
            importEnglish(db, dataDir.resolve(SourceFiles.ENGLISH_BSB));
            BsbTags.run(db, dataDir.resolve(SourceFiles.BSB_TABLES));
            importGrammar(db, dataDir.resolve(SourceFiles.HEBREW_GRAMMAR));
            importGrammar(db, dataDir.resolve(SourceFiles.GREEK_GRAMMAR));
            try (WordWriter writer = new WordWriter(db, lexicon, lexiconByBase)) {
                for (String file : SourceFiles.HEBREW_OT) {
                    importHebrew(dataDir.resolve(file), writer);
                }
                for (String file : SourceFiles.GREEK_NT) {
                    importGreek(dataDir.resolve(file), writer);
                }
                log.info("Imported {} Hebrew/Greek words", writer.count);
            }
            new LxxImporter(db, dataDir).run();
            new HebrewLexiconImporter(db, dataDir).run();
            new GreekLexiconImporter(db, dataDir).run();
            new ThayerImporter(db, dataDir).run();
            countWords(db);
            try (Statement st = db.createStatement()) {
                st.execute("CREATE INDEX idx_words_verse ON words(book_id, chapter, verse, position)");
                st.execute("CREATE INDEX idx_word_strongs ON word_strongs(strongs, book_id, chapter, verse)");
                st.execute("CREATE INDEX idx_lexicon_base ON lexicon(strongs)");
                st.execute("INSERT INTO meta(key, value) VALUES ('schema_version', '" + SCHEMA_VERSION + "')");
            }
            db.commit();
        } catch (SQLException | IOException | RuntimeException e) {
            db.rollback();
            throw e;
        } finally {
            db.setAutoCommit(true);
            try (Statement st = db.createStatement()) {
                st.execute("PRAGMA journal_mode = DELETE");
                st.execute("PRAGMA synchronous = FULL");
            }
        }
    }

    /**
     * Words per chapter, for "what share of the words in Matthew is this word": Hebrew/Greek words of the
     * Bible text ({@code bible}) and LXX Greek words by the English chapter they belong to ({@code lxx}).
     */
    private static void countWords(Connection db) throws SQLException {
        try (Statement st = db.createStatement()) {
            st.execute("DROP TABLE IF EXISTS word_totals");
            st.execute("""
                    CREATE TABLE word_totals (
                        text TEXT NOT NULL, book_id INTEGER NOT NULL, chapter INTEGER NOT NULL, words INTEGER NOT NULL,
                        PRIMARY KEY (text, book_id, chapter))""");
            st.execute("""
                    INSERT INTO word_totals(text, book_id, chapter, words)
                    SELECT 'bible', book_id, chapter, COUNT(*) FROM words GROUP BY book_id, chapter""");
            st.execute("""
                    INSERT INTO word_totals(text, book_id, chapter, words)
                    SELECT 'lxx', r.book_id, r.chapter, COUNT(*) FROM lxx_words lw
                    JOIN lxx_verse_ref r ON r.lxx_book = lw.book AND r.lxx_chapter = lw.chapter AND r.lxx_verse = lw.verse
                    GROUP BY r.book_id, r.chapter""");
        }
    }

    private static void createTables(Connection db) throws SQLException {
        try (Statement st = db.createStatement()) {
            for (String table : List.of("meta", "books", "verses", "words", "word_strongs", "lexicon", "grammar")) {
                st.execute("DROP TABLE IF EXISTS " + table);
            }
            st.execute("CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT)");
            st.execute("CREATE TABLE books (id INTEGER PRIMARY KEY, code TEXT NOT NULL, name TEXT NOT NULL)");
            st.execute("""
                    CREATE TABLE verses (
                        book_id INTEGER NOT NULL, chapter INTEGER NOT NULL, verse INTEGER NOT NULL,
                        text TEXT NOT NULL,
                        tags TEXT,                   -- which words translate which Strong's number, see BsbTags
                        PRIMARY KEY (book_id, chapter, verse))""");
            // One row per Hebrew/Greek word in a verse.
            st.execute("""
                    CREATE TABLE words (
                        id INTEGER PRIMARY KEY,
                        book_id INTEGER NOT NULL, chapter INTEGER NOT NULL, verse INTEGER NOT NULL,
                        position INTEGER NOT NULL,
                        original TEXT NOT NULL,      -- the word as written, e.g. בְּרֵאשִׁ֖ית
                        translit TEXT,               -- e.g. be.re.Shit
                        gloss TEXT,                  -- English for this word in this verse
                        grammar TEXT,                -- morphology code, e.g. HR/Ncfsa or N-NSF
                        tags TEXT NOT NULL,          -- all Strong's tags, e.g. "H9003 H7225G" (prefixes first)
                        main_tag TEXT,               -- the main word's extended Strong's, e.g. H7225G
                        strongs TEXT,                -- the main word's plain Strong's, e.g. H7225
                        lemma TEXT,                  -- dictionary form, e.g. רֵאשִׁית
                        lemma_translit TEXT,
                        lemma_gloss TEXT,
                        heb_chapter INTEGER,         -- Hebrew Bible numbering (differs from English in places)
                        heb_verse INTEGER,
                        lxx_aligned INTEGER NOT NULL DEFAULT 0,  -- 1 if matched in the CATSS Hebrew-Greek alignment
                        original_parts TEXT,         -- Hebrew only: the word split into its pieces, e.g. הַ/שָּׁמַ֖יִם
                        translit_parts TEXT,         -- e.g. ha./sha.Ma.yim
                        gloss_parts TEXT)            -- e.g. the/ heavens""");
            // Every Strong's number used by every word (including Hebrew prefixes), for the concordance.
            st.execute("""
                    CREATE TABLE word_strongs (
                        strongs TEXT NOT NULL, word_id INTEGER NOT NULL,
                        book_id INTEGER NOT NULL, chapter INTEGER NOT NULL, verse INTEGER NOT NULL)""");
            st.execute("""
                    CREATE TABLE lexicon (
                        tag TEXT PRIMARY KEY,        -- extended Strong's, e.g. H0430G
                        strongs TEXT NOT NULL,       -- plain Strong's, e.g. H0430
                        lemma TEXT, translit TEXT, morph TEXT, gloss TEXT,
                        definition TEXT,             -- HTML
                        sort INTEGER NOT NULL)""");
            // Plain-English explanations of grammar codes like V-AAI-3S or HVqp3ms.
            st.execute("""
                    CREATE TABLE grammar (
                        code TEXT PRIMARY KEY,
                        parsing TEXT,                -- Function=Verb; Tense=Aorist; ...
                        phrase TEXT,                 -- Verb Aorist Active Indicative 3rd Singular
                        meaning TEXT,                -- HTML
                        example TEXT)                -- HTML""");
        }
    }

    private static void insertBooks(Connection db) throws SQLException {
        try (PreparedStatement ps = db.prepareStatement("INSERT INTO books(id, code, name) VALUES (?, ?, ?)")) {
            for (Book book : Books.all()) {
                ps.setInt(1, book.id());
                ps.setString(2, book.code());
                ps.setString(3, book.name());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    // ---------------------------------------------------------------- lexicon

    record LexiconEntry(String tag, String lemma, String translit, String gloss) {
    }

    private static void importLexicon(Connection db, Path file, Map<String, LexiconEntry> byTag,
                                      Map<String, LexiconEntry> byBase) throws IOException, SQLException {
        String sql = "INSERT OR IGNORE INTO lexicon(tag, strongs, lemma, translit, morph, gloss, definition, sort) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (BufferedReader in = Files.newBufferedReader(file, StandardCharsets.UTF_8);
             PreparedStatement ps = db.prepareStatement(sql)) {
            String line;
            int sort = 0;
            while ((line = in.readLine()) != null) {
                if (!LEXICON_ROW.matcher(line).find()) {
                    continue;
                }
                String[] c = line.split("\t", -1);
                if (c.length < 8) {
                    continue;
                }
                String tag = c[1].trim().split("\\s+")[0];
                if (!STRONG_TAG.matcher(tag).matches()) {
                    continue;
                }
                String base = baseStrongs(tag);
                LexiconEntry entry = new LexiconEntry(tag, c[3].trim(), c[4].trim(), c[6].trim());
                byTag.putIfAbsent(tag, entry);
                byBase.putIfAbsent(base, entry);
                ps.setString(1, tag);
                ps.setString(2, base);
                ps.setString(3, entry.lemma());
                ps.setString(4, entry.translit());
                ps.setString(5, c[5].trim());
                ps.setString(6, entry.gloss());
                String definition = linkReferences(c[7].trim());
                ps.setString(7, tag.startsWith("G") ? GreekDefinition.format(definition) : definition);
                ps.setInt(8, sort++);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /** Turns the lexicon's {@code <ref='Mat.5.43'>Mat.5:43</ref>} tags into links to that verse. */
    static String linkReferences(String html) {
        Matcher m = LEXICON_REF.matcher(html);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String link = "<a href=\"/verse/" + m.group(1) + "/" + m.group(2) + "/" + m.group(3) + "\">"
                    + m.group(4) + "</a>";
            m.appendReplacement(out, Matcher.quoteReplacement(link));
        }
        m.appendTail(out);
        return out.toString().replaceAll("</?ref[^>]*>", "");
    }

    // ---------------------------------------------------------------- grammar codes

    private static void importGrammar(Connection db, Path file) throws IOException, SQLException {
        Map<String, GrammarCode> codes;
        try (BufferedReader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            codes = GrammarCodeParser.parse(in);
        }
        try (PreparedStatement ps = db.prepareStatement(
                "INSERT OR IGNORE INTO grammar(code, parsing, phrase, meaning, example) VALUES (?, ?, ?, ?, ?)")) {
            for (GrammarCode g : codes.values()) {
                ps.setString(1, g.code());
                ps.setString(2, g.parsing());
                ps.setString(3, g.phrase());
                ps.setString(4, g.meaning());
                ps.setString(5, g.example());
                ps.addBatch();
            }
            ps.executeBatch();
        }
        log.info("Imported {} grammar codes from {}", codes.size(), file.getFileName().toString().substring(0, 5));
    }

    // ---------------------------------------------------------------- English

    private static void importEnglish(Connection db, Path file) throws IOException, SQLException {
        Map<String, Book> byBsbName = new HashMap<>();
        for (Book book : Books.all()) {
            byBsbName.put(book.bsbName(), book);
        }
        try (BufferedReader in = Files.newBufferedReader(file, StandardCharsets.UTF_8);
             PreparedStatement ps = db.prepareStatement(
                     "INSERT OR REPLACE INTO verses(book_id, chapter, verse, text) VALUES (?, ?, ?, ?)")) {
            String line;
            int count = 0;
            while ((line = in.readLine()) != null) {
                Matcher m = BSB_ROW.matcher(line);
                if (!m.matches()) {
                    continue;
                }
                Book book = byBsbName.get(m.group(1));
                if (book == null) {
                    continue;
                }
                ps.setInt(1, book.id());
                ps.setInt(2, Integer.parseInt(m.group(2)));
                ps.setInt(3, Integer.parseInt(m.group(3)));
                ps.setString(4, m.group(4).trim());
                ps.addBatch();
                count++;
            }
            ps.executeBatch();
            log.info("Imported {} English verses", count);
        }
    }

    // ---------------------------------------------------------------- Hebrew and Greek words

    /**
     * Hebrew (TAHOT) columns: 0 ref & type, 1 Hebrew, 2 transliteration, 3 English, 4 Strong's tags, 5 grammar.
     * Words are joined morphemes split by "/", e.g. "בְּ/רֵאשִׁ֖ית" with tags "H9003/{H7225G}" (main word in braces).
     */
    private static void importHebrew(Path file, WordWriter writer) throws IOException, SQLException {
        try (BufferedReader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = in.readLine()) != null) {
                Matcher ref = WORD_REF.matcher(line);
                if (!ref.find()) {
                    continue;
                }
                String type = ref.group(7);
                if (type.startsWith("X")) {
                    continue; // extra words reconstructed from the Greek LXX, not in the Hebrew text
                }
                String[] c = line.split("\t", -1);
                if (c.length < 6 || c[1].isBlank()) {
                    continue; // blank rows mark a Ketiv word that is written but not read
                }
                String tagsField = PUNCTUATION_TAG.matcher(c[4]).replaceAll(""); // drop maqqef / sof pasuq tags
                List<String> tags = allTags(tagsField);
                Matcher main = MAIN_TAG.matcher(tagsField);
                String mainTag = main.find() ? main.group(1) : (tags.isEmpty() ? null : tags.get(tags.size() - 1));
                String original = c[1].replace("\\", "");
                writer.add(ref, new Word(
                        original.replace("/", ""),
                        c[2].replace("/", ""),
                        c[3].replace("/ ", " ").replace("/", " ").trim(),
                        c[5].trim(),
                        tags,
                        mainTag,
                        original.indexOf('/') < 0 ? null : original, c[2].indexOf('/') < 0 ? null : c[2],
                        c[3].indexOf('/') < 0 ? null : c[3]));
            }
        }
    }

    /** A Greek word waiting to be written, with the edition letters that say which Greek texts contain it. */
    private record GreekRow(String book, int chapter, int verse, int position, String edition, Word word) {
        boolean nestleAland() {
            return edition.charAt(0) == 'N' || edition.charAt(0) == 'n';
        }

        boolean textusReceptus() {
            return edition.indexOf('K') >= 0 || edition.indexOf('k') >= 0;
        }
    }

    /**
     * Greek (TAGNT) columns: 0 ref & type, 1 "Greek (translit)", 2 English, 3 "Strong's=grammar", 4 "lemma=gloss".
     * Words in the Nestle-Aland text (type starting with N or n) are kept: that is the text modern translations,
     * including the BSB, follow. For a verse with no Nestle-Aland words at all (e.g. Mark 16:9-20, John 8:1-11,
     * Matthew 17:21), which the BSB still prints, the Greek behind the KJV (Textus Receptus, "K") is used instead.
     */
    private static void importGreek(Path file, WordWriter writer) throws IOException, SQLException {
        try (BufferedReader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            List<GreekRow> verse = new ArrayList<>();
            String line;
            while ((line = in.readLine()) != null) {
                Matcher ref = WORD_REF.matcher(line);
                if (!ref.find()) {
                    continue;
                }
                String[] c = line.split("\t", -1);
                if (c.length < 5) {
                    continue;
                }
                GreekRow row = new GreekRow(ref.group(1), Integer.parseInt(ref.group(2)),
                        Integer.parseInt(ref.group(3)), Integer.parseInt(ref.group(6)), ref.group(7), parseGreek(c));
                if (!verse.isEmpty() && !sameVerse(verse.get(0), row)) {
                    writeGreekVerse(verse, writer);
                    verse.clear();
                }
                verse.add(row);
            }
            writeGreekVerse(verse, writer);
        }
    }

    private static boolean sameVerse(GreekRow a, GreekRow b) {
        return a.book().equals(b.book()) && a.chapter() == b.chapter() && a.verse() == b.verse();
    }

    private static void writeGreekVerse(List<GreekRow> verse, WordWriter writer) throws SQLException {
        boolean hasNestleAland = verse.stream().anyMatch(GreekRow::nestleAland);
        for (GreekRow row : verse) {
            if (hasNestleAland ? row.nestleAland() : row.textusReceptus()) {
                writer.add(row.book(), row.chapter(), row.verse(), row.chapter(), row.verse(), row.position(), row.word());
            }
        }
    }

    private static Word parseGreek(String[] c) {
        String greek = c[1].trim();
        String translit = "";
        int paren = greek.lastIndexOf(" (");
        if (paren > 0 && greek.endsWith(")")) {
            translit = greek.substring(paren + 2, greek.length() - 1);
            greek = greek.substring(0, paren);
        }
        greek = greek.replace("[[", "").replace("]]", "").replace("¶", "").trim();
        String gloss = c[2].replaceAll("\\{[^}]*}", "").trim(); // drop alternate verse numbers like "{8.1}"
        Matcher tag = GREEK_TAG.matcher(c[3].trim());
        String mainTag = tag.find() ? tag.group(1) : null;
        String grammar = mainTag != null ? tag.group(2) : "";
        List<String> tags = mainTag != null ? List.of(mainTag) : List.of();
        return new Word(greek, translit, gloss, grammar, tags, mainTag, null, null, null);
    }

    private static List<String> allTags(String field) {
        List<String> tags = new ArrayList<>();
        Matcher m = STRONG_TAG.matcher(field);
        while (m.find()) {
            tags.add(m.group());
        }
        return tags;
    }

    /** "H7225G" becomes "H7225"; "G0025" stays "G0025". */
    static String baseStrongs(String tag) {
        return tag.substring(0, 5);
    }

    /** A word to store. The *Parts are the Hebrew pieces as the source writes them ("ha./sha.Ma.yim"), or null. */
    record Word(String original, String translit, String gloss, String grammar, List<String> tags, String mainTag,
                String originalParts, String translitParts, String glossParts) {
    }

    /** Batches inserts into words and word_strongs. */
    private static final class WordWriter implements AutoCloseable {
        private final PreparedStatement words;
        private final PreparedStatement strongs;
        private final Map<String, LexiconEntry> lexicon;
        private final Map<String, LexiconEntry> lexiconByBase;
        private final Map<String, Book> booksByCode = new HashMap<>();
        private long nextId = 1;
        long count;

        WordWriter(Connection db, Map<String, LexiconEntry> lexicon, Map<String, LexiconEntry> lexiconByBase)
                throws SQLException {
            this.lexicon = lexicon;
            this.lexiconByBase = lexiconByBase;
            this.words = db.prepareStatement("""
                    INSERT INTO words(id, book_id, chapter, verse, position, original, translit, gloss, grammar,
                                      tags, main_tag, strongs, lemma, lemma_translit, lemma_gloss,
                                      heb_chapter, heb_verse, original_parts, translit_parts, gloss_parts)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""");
            this.strongs = db.prepareStatement(
                    "INSERT INTO word_strongs(strongs, word_id, book_id, chapter, verse) VALUES (?, ?, ?, ?, ?)");
            for (Book book : Books.all()) {
                booksByCode.put(book.code(), book);
            }
        }

        void add(Matcher ref, Word word) throws SQLException {
            int chapter = Integer.parseInt(ref.group(2));
            int verse = Integer.parseInt(ref.group(3));
            add(ref.group(1), chapter, verse,
                    ref.group(4) != null ? Integer.parseInt(ref.group(4)) : chapter,
                    ref.group(5) != null ? Integer.parseInt(ref.group(5)) : verse,
                    Integer.parseInt(ref.group(6)), word);
        }

        void add(String bookCode, int chapter, int verse, int hebChapter, int hebVerse, int position, Word word)
                throws SQLException {
            Book book = booksByCode.get(bookCode);
            if (book == null) {
                return;
            }
            if (verse == 0) {
                // Psalm titles are verse 0 in the Hebrew; English Bibles print them as the start of verse 1.
                verse = 1;
                position -= 1000;
            }
            long id = nextId++;
            LexiconEntry lex = word.mainTag() == null ? null
                    : Optional.ofNullable(lexicon.get(word.mainTag()))
                    .orElse(lexiconByBase.get(baseStrongs(word.mainTag())));

            words.setLong(1, id);
            words.setInt(2, book.id());
            words.setInt(3, chapter);
            words.setInt(4, verse);
            words.setInt(5, position);
            words.setString(6, word.original());
            words.setString(7, word.translit());
            words.setString(8, word.gloss());
            words.setString(9, word.grammar());
            words.setString(10, String.join(" ", word.tags()));
            words.setString(11, word.mainTag());
            words.setString(12, word.mainTag() == null ? null : baseStrongs(word.mainTag()));
            words.setString(13, lex == null ? null : lex.lemma());
            words.setString(14, lex == null ? null : lex.translit());
            words.setString(15, lex == null ? null : lex.gloss());
            words.setInt(16, hebChapter);
            words.setInt(17, hebVerse);
            words.setString(18, word.originalParts());
            words.setString(19, word.translitParts());
            words.setString(20, word.glossParts());
            words.addBatch();

            List<String> seen = new ArrayList<>();
            for (String tag : word.tags()) {
                String base = baseStrongs(tag);
                if (seen.contains(base)) {
                    continue;
                }
                seen.add(base);
                strongs.setString(1, base);
                strongs.setLong(2, id);
                strongs.setInt(3, book.id());
                strongs.setInt(4, chapter);
                strongs.setInt(5, verse);
                strongs.addBatch();
            }
            if (++count % 5000 == 0) {
                words.executeBatch();
                strongs.executeBatch();
            }
        }

        @Override
        public void close() throws SQLException {
            words.executeBatch();
            strongs.executeBatch();
            words.close();
            strongs.close();
        }
    }
}
