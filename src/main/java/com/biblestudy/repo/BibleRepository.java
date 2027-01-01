package com.biblestudy.repo;

import com.biblestudy.data.BibleImporter;
import com.biblestudy.model.Book;
import com.biblestudy.model.BookGroups;
import com.biblestudy.model.Books;
import com.biblestudy.model.ChapterSummary;
import com.biblestudy.model.GrammarCode;
import com.biblestudy.model.LxxBooks;
import com.biblestudy.model.LxxGrammar;
import com.biblestudy.model.WordCounts;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** All reads from the Bible database. */
@Repository
public class BibleRepository {

    private final JdbcTemplate jdbc;

    /** Grammar codes (about 2,500), loaded once because almost every word needs one. */
    private final Map<String, GrammarCode> grammar = new HashMap<>();

    /** Depends on the importer so the database is built before the first query. */
    public BibleRepository(JdbcTemplate jdbc, BibleImporter importer) {
        this.jdbc = jdbc;
        jdbc.query("SELECT code, parsing, phrase, meaning, example FROM grammar", rs -> {
            grammar.put(rs.getString(1), new GrammarCode(rs.getString(1), rs.getString(2), rs.getString(3),
                    rs.getString(4), rs.getString(5)));
        });
    }

    // ---------------------------------------------------------------- records returned to the pages

    public record VerseRef(Book book, int chapter, int verse) {
        public String label() {
            return book.name() + " " + chapter + ":" + verse;
        }

        public String url() {
            return "/verse/" + book.code() + "/" + chapter + "/" + verse;
        }
    }

    public record VerseText(int verse, String text) {
    }

    /**
     * A Hebrew or Greek word in a verse. {@code grammarParts} explains {@code grammar} in plain English:
     * one part for a Greek word; for Hebrew, one per piece of the word (e.g. "and" + "the" + noun).
     */
    public record Word(int position, String original, String translit, String gloss, String grammar,
                       List<GrammarCode> grammarParts, List<StrongsTag> prefixes, StrongsTag main,
                       String lemma, String lemmaTranslit, String lemmaGloss, boolean lxxAligned, List<Piece> pieces) {

        /** Tooltip: "רֵאשִׁית (re.shit) – beginning". */
        public String lemmaTitle() {
            if (lemma == null) {
                return "";
            }
            return lemma + (lemmaTranslit == null ? "" : " (" + lemmaTranslit + ")")
                    + (lemmaGloss == null ? "" : " – " + lemmaGloss);
        }
    }

    /**
     * One piece of a Hebrew word that is written as one but made of several (הַ/שָּׁמַיִם, "the" + "heavens"):
     * the piece as written, how to say it, its English, its Strong's number and its grammar.
     */
    public record Piece(String original, String translit, String gloss, StrongsTag tag, GrammarCode grammar) {
    }

    /**
     * A Strong's tag like H7225G: plain number "H7225" for links, shown without leading zeros. For a Hebrew
     * word, {@code lxx} holds the Greek word(s) the LXX translated this part of it with.
     */
    public record StrongsTag(String tag, String strongs, List<LxxLink> lxx) {
        public String display() {
            return displayStrongs(strongs);
        }
    }

    /** A Greek LXX word linked to a Hebrew word: its Strong's number (null if it has none), form and gloss. */
    public record LxxLink(String strongs, String original, String lemma, String gloss) {
        /** "G746", or the Greek dictionary form for a word with no Strong's number. */
        public String display() {
            return strongs != null ? displayStrongs(strongs) : lemma;
        }

        /** Tooltip: "LXX: ἀρχῇ – beginning". */
        public String title() {
            return "LXX: " + original + (gloss == null ? "" : " – " + gloss);
        }
    }

    /**
     * An LXX verse: its label (e.g. "Psalm 22:1 (LXX)"), its English and where that comes from ("LXX2012", or
     * "Brenton 1851" where LXX2012 has no text), and its Greek words.
     */
    public record LxxVerse(String label, boolean sameNumber, String english, String englishSource, List<Word> words) {
        /** LXX2012 marks a plural "you" with ⌃ (e.g. "you⌃"). */
        public boolean hasPluralMark() {
            return english != null && english.indexOf('⌃') >= 0;
        }
    }

    /** How often a word is translated by / translates another word in the LXX. */
    public record Translation(String strongs, String lemma, String gloss, int count) {
        public String display() {
            return strongs != null ? displayStrongs(strongs) : lemma;
        }
    }

    public record LexiconEntry(String tag, String strongs, String lemma, String translit, String morph,
                               String gloss, String definition) {
    }

    /**
     * One verse containing a Strong's number, with the forms and glosses used there. {@code label} and
     * {@code url} name and link the verse page; for an LXX verse they add the LXX numbering when it differs
     * ("Psalms 23:1 (LXX 22:1)") and open the page in the LXX view.
     */
    /** A verse containing a word. {@code html} is the English with the word's translation in bold. */
    public record Occurrence(VerseRef ref, String label, String url, String text, String html, String forms,
                             String glosses, int count) {
    }

    /** How often a word occurs in one chapter. */
    public record ChapterCount(int chapter, int count) {
    }

    public record BookCount(Book book, int count) {
    }

    // ---------------------------------------------------------------- verses

    public Optional<String> verseText(Book book, int chapter, int verse) {
        return jdbc.query("SELECT text FROM verses WHERE book_id = ? AND chapter = ? AND verse = ?",
                (rs, i) -> rs.getString(1), book.id(), chapter, verse).stream().findFirst();
    }

    public boolean verseExists(Book book, int chapter, int verse) {
        Integer n = jdbc.queryForObject("""
                SELECT (SELECT COUNT(*) FROM verses WHERE book_id = ?1 AND chapter = ?2 AND verse = ?3)
                     + (SELECT COUNT(*) FROM words  WHERE book_id = ?1 AND chapter = ?2 AND verse = ?3)""",
                Integer.class, book.id(), chapter, verse);
        return n != null && n > 0;
    }

    public int chapterCount(Book book) {
        Integer n = jdbc.queryForObject("SELECT MAX(chapter) FROM verses WHERE book_id = ?", Integer.class, book.id());
        return n == null ? 0 : n;
    }

    /** Every chapter of a book with its number of verses and its first verse, for the book page. */
    public List<ChapterSummary> chapterSummaries(Book book) {
        return jdbc.query("""
                SELECT chapter, COUNT(*),
                       (SELECT text FROM verses f WHERE f.book_id = v.book_id AND f.chapter = v.chapter
                        ORDER BY verse LIMIT 1)
                FROM verses v WHERE book_id = ? GROUP BY chapter ORDER BY chapter""",
                (rs, i) -> ChapterSummary.of(rs.getInt(1), rs.getInt(2), rs.getString(3)), book.id());
    }

    /** Every Hebrew or Greek word of a book, by dictionary word and grammar (for its most used words). */
    public List<WordCounts.Use> bookWords(Book book) {
        return jdbc.query("""
                SELECT strongs, grammar, lemma, lemma_gloss, COUNT(*), MIN(id) FROM words
                WHERE book_id = ? AND strongs IS NOT NULL
                GROUP BY strongs, grammar, lemma, lemma_gloss""",
                (rs, i) -> new WordCounts.Use(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getInt(5), rs.getInt(6)), book.id());
    }

    public List<VerseText> chapter(Book book, int chapter) {
        return jdbc.query("SELECT verse, text FROM verses WHERE book_id = ? AND chapter = ? ORDER BY verse",
                (rs, i) -> new VerseText(rs.getInt(1), rs.getString(2)), book.id(), chapter);
    }

    /**
     * The verse before this one. Across books it follows the home page's order (the Hebrew Bible's for the Old
     * Testament), so before Isaiah 1:1 comes 2 Kings 25:30 and before Matthew 1:1 comes 2 Chronicles 36:23.
     */
    public Optional<VerseRef> previousVerse(Book book, int chapter, int verse) {
        Optional<VerseRef> inBook = jdbc.query("""
                SELECT chapter, verse FROM verses
                WHERE book_id = ? AND (chapter, verse) < (?, ?)
                ORDER BY chapter DESC, verse DESC LIMIT 1""",
                (rs, i) -> new VerseRef(book, rs.getInt(1), rs.getInt(2)),
                book.id(), chapter, verse).stream().findFirst();
        if (inBook.isPresent()) {
            return inBook;
        }
        for (Optional<Book> b = BookGroups.bookBefore(book); b.isPresent(); b = BookGroups.bookBefore(b.get())) {
            Book prev = b.get();
            Optional<VerseRef> last = jdbc.query(
                    "SELECT chapter, verse FROM verses WHERE book_id = ? ORDER BY chapter DESC, verse DESC LIMIT 1",
                    (rs, i) -> new VerseRef(prev, rs.getInt(1), rs.getInt(2)), prev.id()).stream().findFirst();
            if (last.isPresent()) {
                return last;
            }
        }
        return Optional.empty();
    }

    /** The verse after this one, across books in the home page's order (see {@link #previousVerse}). */
    public Optional<VerseRef> nextVerse(Book book, int chapter, int verse) {
        Optional<VerseRef> inBook = jdbc.query("""
                SELECT chapter, verse FROM verses
                WHERE book_id = ? AND (chapter, verse) > (?, ?)
                ORDER BY chapter, verse LIMIT 1""",
                (rs, i) -> new VerseRef(book, rs.getInt(1), rs.getInt(2)),
                book.id(), chapter, verse).stream().findFirst();
        if (inBook.isPresent()) {
            return inBook;
        }
        for (Optional<Book> b = BookGroups.bookAfter(book); b.isPresent(); b = BookGroups.bookAfter(b.get())) {
            Book next = b.get();
            Optional<VerseRef> first = jdbc.query(
                    "SELECT chapter, verse FROM verses WHERE book_id = ? ORDER BY chapter, verse LIMIT 1",
                    (rs, i) -> new VerseRef(next, rs.getInt(1), rs.getInt(2)), next.id()).stream().findFirst();
            if (first.isPresent()) {
                return first;
            }
        }
        return Optional.empty();
    }

    // ---------------------------------------------------------------- interlinear words

    public List<Word> words(Book book, int chapter, int verse) {
        Map<Long, Map<String, List<LxxLink>>> lxx = book.isOldTestament() ? lxxLinks(book, chapter, verse) : Map.of();
        return jdbc.query("""
                SELECT id, position, original, translit, gloss, grammar, tags, main_tag, strongs,
                       lemma, lemma_translit, lemma_gloss, lxx_aligned, original_parts, translit_parts, gloss_parts
                FROM words WHERE book_id = ? AND chapter = ? AND verse = ?
                ORDER BY position, id""",
                (rs, i) -> {
                    Map<String, List<LxxLink>> links = lxx.getOrDefault(rs.getLong("id"), Map.of());
                    String mainTag = rs.getString("main_tag");
                    String mainStrongs = rs.getString("strongs");
                    StrongsTag main = mainTag == null ? null
                            : new StrongsTag(mainTag, mainStrongs, links.getOrDefault(mainStrongs, List.of()));
                    List<StrongsTag> prefixes = Arrays.stream(rs.getString("tags").split(" "))
                            .filter(t -> !t.isBlank() && !t.equals(mainTag))
                            .map(t -> new StrongsTag(t, t.substring(0, 5), links.getOrDefault(t.substring(0, 5), List.of())))
                            .toList();
                    String code = rs.getString("grammar");
                    List<GrammarCode> grammar = grammarParts(code);
                    List<StrongsTag> tags = Arrays.stream(rs.getString("tags").split(" "))
                            .filter(t -> !t.isBlank())
                            .map(t -> t.equals(mainTag) ? main
                                    : new StrongsTag(t, t.substring(0, 5), links.getOrDefault(t.substring(0, 5), List.of())))
                            .toList();
                    return new Word(rs.getInt("position"), rs.getString("original"), rs.getString("translit"),
                            rs.getString("gloss"), code, grammar, prefixes, main, rs.getString("lemma"),
                            rs.getString("lemma_translit"), rs.getString("lemma_gloss"), rs.getInt("lxx_aligned") == 1,
                            pieces(rs.getString("original_parts"), rs.getString("translit_parts"),
                                    rs.getString("gloss_parts"), tags, grammar));
                },
                book.id(), chapter, verse);
    }

    /**
     * A Hebrew word's pieces, one per part of its grammar ("ha./sha.Ma.yim", "the/ heavens", H9009 H8064, HTd/Ncmpa).
     * Empty for a word in one piece, or when the pieces, Strong's numbers and grammar don't line up one to one.
     */
    static List<Piece> pieces(String originals, String translits, String glosses, List<StrongsTag> tags,
                              List<GrammarCode> grammar) {
        if (originals == null || translits == null || glosses == null) {
            return List.of();
        }
        String[] o = originals.split("/", -1);
        String[] t = translits.split("/", -1);
        String[] g = glosses.split("/", -1);
        int n = o.length;
        if (n < 2 || t.length != n || g.length != n || tags.size() != n || grammar.size() != n) {
            return List.of();
        }
        List<Piece> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String translit = t[i].trim();
            while (translit.endsWith(".")) {
                translit = translit.substring(0, translit.length() - 1); // "ha." is "ha"
            }
            out.add(new Piece(o[i].trim(), translit, g[i].trim(), tags.get(i), grammar.get(i)));
        }
        return out;
    }

    /**
     * The LXX Greek words linked to each Hebrew word of a verse, by word id and then by the base Strong's number
     * of the word part. The article ("the", G3588) is left out of a part that also has another Greek word, and
     * each Strong's number is listed once.
     */
    private Map<Long, Map<String, List<LxxLink>>> lxxLinks(Book book, int chapter, int verse) {
        Map<Long, Map<String, List<LxxLink>>> out = new HashMap<>();
        jdbc.query("""
                SELECT wl.word_id, wl.tag, lw.strongs, lw.original, lw.lemma, lw.gloss
                FROM words w
                JOIN word_lxx wl ON wl.word_id = w.id
                JOIN lxx_words lw ON lw.id = wl.lxx_word_id
                WHERE w.book_id = ? AND w.chapter = ? AND w.verse = ?
                ORDER BY wl.sort""",
                rs -> {
                    out.computeIfAbsent(rs.getLong(1), k -> new LinkedHashMap<>())
                            .computeIfAbsent(rs.getString(2), k -> new ArrayList<>())
                            .add(new LxxLink(rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6)));
                },
                book.id(), chapter, verse);
        for (Map<String, List<LxxLink>> byTag : out.values()) {
            byTag.replaceAll((tag, links) -> {
                List<LxxLink> kept = links.stream().filter(l -> !"G3588".equals(l.strongs())).toList();
                List<LxxLink> unique = new ArrayList<>();
                for (LxxLink l : kept.isEmpty() ? links : kept) {
                    if (unique.stream().noneMatch(u -> u.display().equals(l.display()))) {
                        unique.add(l);
                    }
                }
                return unique;
            });
        }
        return out;
    }

    // ---------------------------------------------------------------- LXX (Greek Old Testament)

    /**
     * The LXX verse(s) that translate a verse of the Hebrew Bible, with Brenton's English and the Greek words.
     * The match comes from the Hebrew verse numbers of the verse's words and the CATSS alignment; a verse the
     * alignment does not cover falls back to the same chapter and verse in the LXX.
     */
    public List<LxxVerse> lxxVerses(Book book, int chapter, int verse) {
        LxxBooks.LxxBook lxxBook = LxxBooks.forBook(book).orElse(null);
        if (lxxBook == null) {
            return List.of();
        }
        record Key(String book, int chapter, String verse) {
        }
        List<Key> keys = jdbc.query("""
                SELECT m.lxx_book, m.lxx_chapter, m.lxx_verse
                FROM lxx_map m
                JOIN (SELECT DISTINCT heb_chapter, heb_verse FROM words
                      WHERE book_id = ?1 AND chapter = ?2 AND verse = ?3) h
                  ON m.heb_chapter = h.heb_chapter AND m.heb_verse = h.heb_verse
                WHERE m.book_id = ?1
                GROUP BY m.lxx_book, m.lxx_chapter, m.lxx_verse
                ORDER BY MIN(m.sort)""",
                (rs, i) -> new Key(rs.getString(1), rs.getInt(2), rs.getString(3)), book.id(), chapter, verse);
        if (keys.isEmpty()) {
            keys = List.of(new Key(lxxBook.rahlfs(), chapter + lxxBook.chapterOffset(), String.valueOf(verse)));
        }
        List<LxxVerse> verses = new ArrayList<>();
        for (Key k : keys) {
            List<Word> words = lxxWords(k.book(), k.chapter(), k.verse());
            String[] english = jdbc.query(
                    "SELECT text, source FROM lxx_english WHERE book = ? AND chapter = ? AND verse = ?",
                    (rs, i) -> new String[]{rs.getString(1), rs.getString(2)}, k.book(), k.chapter(), k.verse())
                    .stream().findFirst().orElse(new String[]{null, null});
            if (words.isEmpty() && english[0] == null) {
                continue;
            }
            boolean same = k.book().equals(lxxBook.rahlfs()) && k.chapter() == chapter + lxxBook.chapterOffset()
                    && k.verse().equals(String.valueOf(verse));
            verses.add(new LxxVerse(lxxLabel(book, k.book(), k.chapter(), k.verse()), same, english[0], english[1],
                    words));
        }
        return verses;
    }

    /** "Psalm 22:1 (LXX)"; Ezra and Nehemiah are "2 Esdras" in the LXX. */
    private static String lxxLabel(Book book, String lxxBook, int chapter, String verse) {
        String name = lxxBook.equals("2Esdr") ? "2 Esdras" : book.name();
        return name + " " + chapter + ":" + verse + " (LXX)";
    }

    private List<Word> lxxWords(String book, int chapter, String verse) {
        return jdbc.query("""
                SELECT lw.position, lw.original, lw.translit, lw.gloss, lw.grammar, lw.strongs, lw.lemma,
                       (SELECT translit FROM lexicon WHERE strongs = lw.strongs ORDER BY sort LIMIT 1),
                       (SELECT gloss FROM lexicon WHERE strongs = lw.strongs ORDER BY sort LIMIT 1)
                FROM lxx_words lw WHERE lw.book = ? AND lw.chapter = ? AND lw.verse = ?
                ORDER BY lw.position""",
                (rs, i) -> {
                    String strongs = rs.getString(6);
                    StrongsTag main = strongs == null ? null : new StrongsTag(strongs, strongs, List.of());
                    String code = rs.getString(5);
                    String lemma = rs.getString(7);
                    return new Word(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4), code,
                            lxxGrammarParts(code, lemma), List.of(), main, lemma, rs.getString(8), rs.getString(9),
                            false, List.of());
                },
                book, chapter, verse);
    }

    /**
     * Explains an LXX grammar code. Where it has a New Testament equivalent (V.AAI3S is V-AAI-3S) the New
     * Testament code and explanation are used, so both read and group the same; otherwise the LXX code with the
     * parsing decoded from it.
     */
    List<GrammarCode> lxxGrammarParts(String code, String lemma) {
        List<GrammarCode> parts = new ArrayList<>();
        for (LxxGrammar.Part p : LxxGrammar.parse(code, lemma)) {
            GrammarCode known = p.robinson() == null ? null : grammar.get(p.robinson());
            parts.add(known != null
                    ? new GrammarCode(p.robinson(), known.parsing(), known.phrase(), known.meaning(), known.example())
                    : new GrammarCode(p.code(), p.parsing(), p.phrase(), null, null));
        }
        return parts;
    }

    /** The Greek words the LXX most often uses for a Hebrew Strong's number. */
    public List<Translation> lxxTranslations(String hebrew) {
        return jdbc.query("""
                SELECT lw.strongs, MIN(lw.lemma), MIN(lw.gloss), COUNT(*) AS n
                FROM word_lxx wl JOIN lxx_words lw ON lw.id = wl.lxx_word_id
                WHERE wl.tag = ?
                GROUP BY COALESCE(lw.strongs, lw.lemma)
                ORDER BY n DESC LIMIT 12""",
                (rs, i) -> new Translation(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4)), hebrew);
    }

    /** The Hebrew words a Greek Strong's number most often translates in the LXX. */
    public List<Translation> lxxSources(String greek) {
        return jdbc.query("""
                SELECT wl.tag, (SELECT lemma FROM lexicon WHERE strongs = wl.tag ORDER BY sort LIMIT 1),
                       (SELECT gloss FROM lexicon WHERE strongs = wl.tag ORDER BY sort LIMIT 1), COUNT(*) AS n
                FROM lxx_words lw JOIN word_lxx wl ON wl.lxx_word_id = lw.id
                WHERE lw.strongs = ?
                GROUP BY wl.tag ORDER BY n DESC LIMIT 12""",
                (rs, i) -> new Translation(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4)), greek);
    }

    /** How many times a Greek Strong's number occurs in the LXX. */
    public int lxxCount(String greek) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM lxx_words WHERE strongs = ?", Integer.class, greek);
        return n == null ? 0 : n;
    }

    /**
     * Splits a grammar code into the parts the explanation files list. Greek codes are looked up whole
     * ("V-AAI-3S"). Hebrew codes join the pieces of a word with "/" and give the language letter only once:
     * "HC/Vqw3ms" is "HC" (conjunction) + "HVqw3ms" (verb). Unknown parts are kept with the code as the phrase.
     */
    List<GrammarCode> grammarParts(String code) {
        if (code == null || code.isBlank()) {
            return List.of();
        }
        GrammarCode whole = grammar.get(code);
        if (whole != null) {
            return List.of(whole);
        }
        char language = code.charAt(0);
        List<GrammarCode> parts = new ArrayList<>();
        String[] pieces = code.substring(1).split("/");
        for (int i = 0; i < pieces.length; i++) {
            if (pieces[i].isBlank()) {
                continue;
            }
            String part = language + pieces[i];
            GrammarCode known = grammar.get(part);
            parts.add(known != null ? known : new GrammarCode(part, null, part, null, null));
        }
        return parts;
    }

    // ---------------------------------------------------------------- Strong's lexicon and concordance

    /** All lexicon senses filed under a plain Strong's number (e.g. H0430 has H0430G, H0430H, ...). */
    public List<LexiconEntry> lexicon(String strongs) {
        return jdbc.query("""
                SELECT tag, strongs, lemma, translit, morph, gloss, definition
                FROM lexicon WHERE strongs = ? ORDER BY sort""",
                (rs, i) -> new LexiconEntry(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getString(6), rs.getString(7)),
                strongs);
    }

    /** A further lexicon entry: Brown-Driver-Briggs, Thayer's, or Strong's Hebrew or Greek Dictionary. */
    public record MoreLexicon(String source, String title, String html) {
    }

    /**
     * The lexicon entries shown below the main definition: Brown-Driver-Briggs and Strong's Hebrew Dictionary for a
     * Hebrew number, Strong's Greek Dictionary and Thayer's Greek-English Lexicon for a Greek one.
     */
    public List<MoreLexicon> moreLexicons(String strongs) {
        boolean greek = strongs.startsWith("G");
        return jdbc.query("SELECT source, html FROM " + (greek ? "greek_lexicon" : "hebrew_lexicon")
                        + " WHERE strongs = ? ORDER BY sort",
                (rs, i) -> new MoreLexicon(rs.getString(1), lexiconTitle(greek, rs.getString(1)), rs.getString(2)),
                strongs);
    }

    private static String lexiconTitle(boolean greek, String source) {
        if (greek) {
            return "thayer".equals(source) ? "Thayer's Greek-English Lexicon" : "Strong's Greek Dictionary";
        }
        return "bdb".equals(source) ? "Brown-Driver-Briggs Hebrew Lexicon" : "Strong's Hebrew Dictionary";
    }

    public int occurrenceCount(String strongs) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM word_strongs WHERE strongs = ?", Integer.class, strongs);
        return n == null ? 0 : n;
    }

    /** Number of occurrences in each book, in canonical order. */
    public List<BookCount> countsByBook(String strongs) {
        return jdbc.query("""
                SELECT book_id, COUNT(*) FROM word_strongs WHERE strongs = ?
                GROUP BY book_id ORDER BY book_id""",
                (rs, i) -> new BookCount(Books.byId(rs.getInt(1)), rs.getInt(2)), strongs);
    }

    public int verseCount(String strongs, Book bookFilter, Integer chapter) {
        Integer n = jdbc.queryForObject("""
                SELECT COUNT(*) FROM (SELECT DISTINCT book_id, chapter, verse FROM word_strongs
                                      WHERE strongs = ? AND (? IS NULL OR book_id = ?) AND (? IS NULL OR chapter = ?))""",
                Integer.class, strongs, bookId(bookFilter), bookId(bookFilter), chapter, chapter);
        return n == null ? 0 : n;
    }

    /**
     * One page of verses containing the Strong's number, optionally limited to one book or chapter; the books in the
     * home page's order, as on the chart (user's request, 2026-12-11: the Hebrew Bible's order for the Old Testament).
     */
    public List<Occurrence> occurrences(String strongs, Book bookFilter, Integer chapter, int limit, int offset) {
        return jdbc.query("""
                SELECT ws.book_id, ws.chapter, ws.verse, v.text, v.tags,
                       GROUP_CONCAT(w.original, '  ') AS forms,
                       GROUP_CONCAT(w.gloss, ' | ') AS glosses,
                       COUNT(*) AS n
                FROM word_strongs ws
                JOIN words w ON w.id = ws.word_id
                LEFT JOIN verses v ON v.book_id = ws.book_id AND v.chapter = ws.chapter AND v.verse = ws.verse
                WHERE ws.strongs = ? AND (? IS NULL OR ws.book_id = ?) AND (? IS NULL OR ws.chapter = ?)
                GROUP BY ws.book_id, ws.chapter, ws.verse
                ORDER BY """ + " " + BookGroups.homeOrderSql("ws.book_id") + """
                , ws.chapter, ws.verse
                LIMIT ? OFFSET ?""",
                (rs, i) -> {
                    VerseRef ref = new VerseRef(Books.byId(rs.getInt(1)), rs.getInt(2), rs.getInt(3));
                    String text = rs.getString(4);
                    String glosses = rs.getString(7);
                    return new Occurrence(ref, ref.label(), ref.url(), text,
                            EnglishHighlight.html(text, rs.getString(5), strongs, glosses), rs.getString(6),
                            cleanGlosses(glosses), rs.getInt(8));
                },
                strongs, bookId(bookFilter), bookId(bookFilter), chapter, chapter, limit, offset);
    }

    /** How often the Strong's number occurs in each chapter of one book (chapters where it occurs). */
    public List<ChapterCount> countsByChapter(String strongs, Book book) {
        return jdbc.query("""
                SELECT chapter, COUNT(*) FROM word_strongs WHERE strongs = ? AND book_id = ?
                GROUP BY chapter ORDER BY chapter""",
                (rs, i) -> new ChapterCount(rs.getInt(1), rs.getInt(2)), strongs, book.id());
    }

    private final Map<String, Map<Integer, Integer>> bookTotals = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Number of words in each book: Hebrew/Greek words of the Bible text ({@code lxx} false), or LXX Greek
     * words (true). Book id to count.
     */
    public Map<Integer, Integer> wordsPerBook(boolean lxx) {
        return bookTotals.computeIfAbsent(lxx ? "lxx" : "bible", text -> {
            Map<Integer, Integer> out = new HashMap<>();
            jdbc.query("SELECT book_id, SUM(words) FROM word_totals WHERE text = ? GROUP BY book_id",
                    rs -> {
                        out.put(rs.getInt(1), rs.getInt(2));
                    }, text);
            return out;
        });
    }

    /** Number of words in each chapter of a book (chapter to count), as {@link #wordsPerBook}. */
    public Map<Integer, Integer> wordsPerChapter(boolean lxx, Book book) {
        Map<Integer, Integer> out = new java.util.TreeMap<>();
        jdbc.query("SELECT chapter, words FROM word_totals WHERE text = ? AND book_id = ?",
                rs -> {
                    out.put(rs.getInt(1), rs.getInt(2));
                }, lxx ? "lxx" : "bible", book.id());
        return out;
    }

    // ---------------------------------------------------------------- LXX concordance (Greek Strong's numbers)

    /** Occurrences of a Greek Strong's number in the LXX books that are in the Hebrew Bible. */
    public int lxxOccurrenceCount(String strongs) {
        Integer n = jdbc.queryForObject("""
                SELECT COUNT(*) FROM lxx_words lw
                JOIN lxx_verse_ref r ON r.lxx_book = lw.book AND r.lxx_chapter = lw.chapter AND r.lxx_verse = lw.verse
                WHERE lw.strongs = ?""", Integer.class, strongs);
        return n == null ? 0 : n;
    }

    /** LXX occurrences per book (in the English Bible's book order). */
    public List<BookCount> lxxCountsByBook(String strongs) {
        return jdbc.query("""
                SELECT r.book_id, COUNT(*) FROM lxx_words lw
                JOIN lxx_verse_ref r ON r.lxx_book = lw.book AND r.lxx_chapter = lw.chapter AND r.lxx_verse = lw.verse
                WHERE lw.strongs = ?
                GROUP BY r.book_id ORDER BY r.book_id""",
                (rs, i) -> new BookCount(Books.byId(rs.getInt(1)), rs.getInt(2)), strongs);
    }

    public int lxxVerseCount(String strongs, Book bookFilter, Integer chapter) {
        Integer n = jdbc.queryForObject("""
                SELECT COUNT(*) FROM (
                    SELECT DISTINCT lw.book, lw.chapter, lw.verse FROM lxx_words lw
                    JOIN lxx_verse_ref r ON r.lxx_book = lw.book AND r.lxx_chapter = lw.chapter
                                        AND r.lxx_verse = lw.verse
                    WHERE lw.strongs = ? AND (? IS NULL OR r.book_id = ?) AND (? IS NULL OR r.chapter = ?))""",
                Integer.class, strongs, bookId(bookFilter), bookId(bookFilter), chapter, chapter);
        return n == null ? 0 : n;
    }

    /** One page of LXX verses containing the Strong's number, with their English (LXX2012/Brenton); books in the home page's order. */
    public List<Occurrence> lxxOccurrences(String strongs, Book bookFilter, Integer chapter, int limit, int offset) {
        return jdbc.query("""
                SELECT r.book_id, r.chapter, r.verse, lw.book, lw.chapter, lw.verse, e.text,
                       GROUP_CONCAT(lw.original, '  '), GROUP_CONCAT(lw.gloss, ' | '), COUNT(*),
                       CASE WHEN e.text IS NULL THEN
                           (SELECT GROUP_CONCAT(x.original || char(1) || IFNULL(x.strongs, ''), char(2))
                            FROM lxx_words x INDEXED BY idx_lxx_words_verse
                            WHERE x.book = lw.book AND x.chapter = lw.chapter AND x.verse = lw.verse) END
                FROM lxx_words lw
                JOIN lxx_verse_ref r ON r.lxx_book = lw.book AND r.lxx_chapter = lw.chapter AND r.lxx_verse = lw.verse
                LEFT JOIN lxx_english e ON e.book = lw.book AND e.chapter = lw.chapter AND e.verse = lw.verse
                WHERE lw.strongs = ? AND (? IS NULL OR r.book_id = ?) AND (? IS NULL OR r.chapter = ?)
                GROUP BY lw.book, lw.chapter, lw.verse
                ORDER BY """ + " " + BookGroups.homeOrderSql("r.book_id") + """
                , MIN(lw.id)
                LIMIT ? OFFSET ?""",
                (rs, i) -> {
                    Book book = Books.byId(rs.getInt(1));
                    VerseRef ref = new VerseRef(book, rs.getInt(2), rs.getInt(3));
                    String lxxNumber = rs.getInt(5) + ":" + rs.getString(6);
                    String english = ref.chapter() + ":" + ref.verse();
                    String label = lxxNumber.equals(english) && !rs.getString(4).equals("2Esdr")
                            ? ref.label()
                            : ref.label() + " (LXX " + (rs.getString(4).equals("2Esdr") ? "2 Esdras " : "") + lxxNumber + ")";
                    String text = rs.getString(7);
                    String glosses = rs.getString(9);
                    String html = text != null ? EnglishHighlight.html(text, null, strongs, glosses)
                            : greekOnly(rs.getString(11), strongs);
                    return new Occurrence(ref, label, ref.url() + "?text=lxx", text, html, rs.getString(8),
                            cleanGlosses(glosses), rs.getInt(10));
                },
                strongs, bookId(bookFilter), bookId(bookFilter), chapter, chapter, limit, offset);
    }

    /**
     * The English glosses of a verse's forms ("love, | love."), as the list of verses shows them: without the
     * punctuation the glosses carry from the sentence ("love"), each different one once, joined by " | ".
     */
    public static String cleanGlosses(String glosses) {
        if (glosses == null) return null;
        return java.util.Arrays.stream(glosses.split("\\s*\\|\\s*"))
                .map(g -> g.replaceAll("^[\\s,.;:!?“”\"]+|[\\s,.;:!?“”\"]+$", ""))
                .filter(g -> !g.isEmpty())
                .distinct()
                .collect(java.util.stream.Collectors.joining(" | "));
    }

    /**
     * The Greek of an LXX verse that has no English (Brenton leaves out a few verses, and Rahlfs orders Proverbs
     * 24-31 differently), with the word in bold, so the list still shows the verse. {@code words} is
     * items "word, character 1, Strong's number" joined by character 2, in verse order.
     */
    static String greekOnly(String words, String strongs) {
        StringBuilder out = new StringBuilder("<span lang=\"grc\" class=\"occ-greek\">");
        if (words != null) {
            boolean first = true;
            for (String item : words.split("\u0002")) {
                String[] w = item.split("\u0001", -1);
                if (!first) {
                    out.append(' ');
                }
                first = false;
                String word = escapeHtml(w[0]);
                out.append(w.length > 1 && w[1].equals(strongs) ? "<b>" + word + "</b>" : word);
            }
        }
        return out.append("</span> <span class=\"occ-note\">(No English for this verse in Brenton's translation; the Greek is shown.)</span>")
                .toString();
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /** LXX occurrences per chapter of one book (English chapter numbering). */
    public List<ChapterCount> lxxCountsByChapter(String strongs, Book book) {
        return jdbc.query("""
                SELECT r.chapter, COUNT(*) FROM lxx_words lw
                JOIN lxx_verse_ref r ON r.lxx_book = lw.book AND r.lxx_chapter = lw.chapter AND r.lxx_verse = lw.verse
                WHERE lw.strongs = ? AND r.book_id = ?
                GROUP BY r.chapter ORDER BY r.chapter""",
                (rs, i) -> new ChapterCount(rs.getInt(1), rs.getInt(2)), strongs, book.id());
    }

    private static Integer bookId(Book book) {
        return book == null ? null : book.id();
    }

    /** "H0430" becomes "H430", "G0025" becomes "G25". */
    public static String displayStrongs(String strongs) {
        if (strongs == null || strongs.length() < 2) {
            return strongs;
        }
        return strongs.charAt(0) + String.valueOf(Integer.parseInt(strongs.substring(1, 5)));
    }

    /** Accepts "H430", "h0430", "G25", "H0430G" and returns the stored form "H0430", or empty if not valid. */
    public static Optional<String> normalizeStrongs(String input) {
        if (input == null) {
            return Optional.empty();
        }
        var m = java.util.regex.Pattern.compile("^\\s*([HhGg])0*(\\d{1,4})[A-Za-z]?\\s*$").matcher(input);
        if (!m.matches()) {
            return Optional.empty();
        }
        return Optional.of(Character.toUpperCase(m.group(1).charAt(0)) + String.format("%04d", Integer.parseInt(m.group(2))));
    }
}
