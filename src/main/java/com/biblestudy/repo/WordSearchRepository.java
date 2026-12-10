package com.biblestudy.repo;

import com.biblestudy.data.BibleImporter;
import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.model.PassageFinder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The word search (/word-search): verses or short passages where several Strong's numbers all appear, in the
 * Bible text (Hebrew Old Testament, Greek New Testament) or in the LXX (Greek Old Testament, the books of the
 * Hebrew Bible). The passages themselves are found by {@link PassageFinder}; this class numbers the verses in
 * reading order, looks the words up and builds what the page shows.
 */
@Repository
public class WordSearchRepository {

    private final JdbcTemplate jdbc;
    private volatile BibleVerses bible;
    private volatile LxxVerses lxx;

    /** Depends on the importer so the database is built before the first query. */
    public WordSearchRepository(JdbcTemplate jdbc, BibleImporter importer) {
        this.jdbc = jdbc;
    }

    // ---------------------------------------------------------------- what the page shows

    /** A word searched for: its number, its place in the search (for its colour) and its dictionary entry. */
    public record Term(String strongs, String display, int index, String lemma, String translit, String gloss) {
        public boolean hebrew() {
            return strongs.startsWith("H");
        }
    }

    /** The passages found, and in how many verses each word appears on its own. */
    public record Found(List<PassageFinder.Passage> passages, int[] verseCounts) {
    }

    /** A searched word found in a verse: the Hebrew or Greek as written, and which word of the search it is. */
    public record Hit(String original, int term) {
    }

    /** One verse of a passage: its label ("3:16"), link, English with the words marked, and the words found. */
    public record ResultVerse(String label, String url, String html, List<Hit> hits) {
        public boolean hasHits() {
            return !hits.isEmpty();
        }
    }

    /** A passage: its label ("John 3:14–16"), link to its first verse, and its verses. */
    public record ResultPassage(String label, String url, List<ResultVerse> verses) {
    }

    /** How many matches a book has. */
    public record BookMatches(Book book, int matches) {
    }

    /** The matches in each book, in Bible order. */
    public List<BookMatches> byBook(List<PassageFinder.Passage> passages, boolean lxx) {
        int[] bookIds = lxx ? lxxVerses().bookId : bibleVerses().book;
        Map<Integer, Integer> counts = new java.util.TreeMap<>();
        for (PassageFinder.Passage p : passages) {
            counts.merge(bookIds[p.start()], 1, Integer::sum);
        }
        List<BookMatches> out = new ArrayList<>();
        counts.forEach((id, n) -> out.add(new BookMatches(Books.byId(id), n)));
        return out;
    }

    /** The matches in one book. */
    public List<PassageFinder.Passage> inBook(List<PassageFinder.Passage> passages, boolean lxx, Book book) {
        int[] bookIds = lxx ? lxxVerses().bookId : bibleVerses().book;
        return passages.stream().filter(p -> bookIds[p.start()] == book.id()).toList();
    }

    /** The word's first dictionary entry, or just its number if it isn't in the lexicon. */
    public Term term(String strongs, int index) {
        return jdbc.query("SELECT lemma, translit, gloss FROM lexicon WHERE strongs = ? ORDER BY sort LIMIT 1",
                        (rs, i) -> new Term(strongs, BibleRepository.displayStrongs(strongs), index, rs.getString(1),
                                rs.getString(2), rs.getString(3)), strongs)
                .stream().findFirst()
                .orElse(new Term(strongs, BibleRepository.displayStrongs(strongs), index, null, null, null));
    }

    /**
     * The passages where all the words appear within {@code range} verses of each other: in the LXX
     * ({@code lxx} true) or in the Bible text.
     */
    public Found find(List<String> terms, boolean lxx, int range) {
        Verses verses = lxx ? lxxVerses() : bibleVerses();
        List<int[]> found = new ArrayList<>();
        int[] counts = new int[terms.size()];
        for (int i = 0; i < terms.size(); i++) {
            int[] in = verses.containing(terms.get(i));
            found.add(in);
            counts[i] = in.length;
        }
        return new Found(PassageFinder.find(found, verses.book(), range), counts);
    }

    /** The verses of the given passages, with the searched words marked. */
    public List<ResultPassage> show(List<PassageFinder.Passage> passages, List<String> terms, boolean lxx) {
        List<ResultPassage> out = new ArrayList<>();
        for (PassageFinder.Passage p : passages) {
            out.add(lxx ? lxxVerses().passage(p, terms) : bibleVerses().passage(p, terms));
        }
        return out;
    }

    private BibleVerses bibleVerses() {
        BibleVerses v = bible;
        if (v == null) {
            synchronized (this) {
                if (bible == null) {
                    bible = new BibleVerses();
                }
                v = bible;
            }
        }
        return v;
    }

    private LxxVerses lxxVerses() {
        LxxVerses v = lxx;
        if (v == null) {
            synchronized (this) {
                if (lxx == null) {
                    lxx = new LxxVerses();
                }
                v = lxx;
            }
        }
        return v;
    }

    /** The verses of one text in reading order. */
    private interface Verses {
        /** The book of each verse (by reading-order number), so a passage stays inside one book. */
        int[] book();

        /** The reading-order numbers of the verses a Strong's number appears in, in order. */
        int[] containing(String strongs);
    }

    // ---------------------------------------------------------------- the Bible text (Hebrew OT, Greek NT)

    private final class BibleVerses implements Verses {
        final int[] book;
        final int[] chapter;
        final int[] verse;
        final Map<Long, Integer> number = new HashMap<>();

        BibleVerses() {
            List<int[]> rows = jdbc.query("SELECT book_id, chapter, verse FROM verses ORDER BY book_id, chapter, verse",
                    (rs, i) -> new int[]{rs.getInt(1), rs.getInt(2), rs.getInt(3)});
            book = new int[rows.size()];
            chapter = new int[rows.size()];
            verse = new int[rows.size()];
            for (int i = 0; i < rows.size(); i++) {
                int[] r = rows.get(i);
                book[i] = r[0];
                chapter[i] = r[1];
                verse[i] = r[2];
                number.put(key(r[0], r[1], r[2]), i);
            }
        }

        private static long key(int book, int chapter, int verse) {
            return ((long) book * 1000 + chapter) * 1000 + verse;
        }

        @Override
        public int[] book() {
            return book;
        }

        @Override
        public int[] containing(String strongs) {
            List<Integer> out = new ArrayList<>();
            jdbc.query("SELECT DISTINCT book_id, chapter, verse FROM word_strongs WHERE strongs = ?", rs -> {
                Integer n = number.get(key(rs.getInt(1), rs.getInt(2), rs.getInt(3)));
                if (n != null) {
                    out.add(n);
                }
            }, strongs);
            return sorted(out);
        }

        ResultPassage passage(PassageFinder.Passage p, List<String> terms) {
            Book b = Books.byId(book[p.start()]);
            List<ResultVerse> verses = new ArrayList<>();
            for (int i = p.start(); i <= p.end(); i++) {
                verses.add(verse(i, terms));
            }
            String label = b.name() + " " + range(chapter[p.start()], String.valueOf(verse[p.start()]),
                    chapter[p.end()], String.valueOf(verse[p.end()]));
            return new ResultPassage(label, new BibleRepository.VerseRef(b, chapter[p.start()], verse[p.start()]).url(),
                    verses);
        }

        private ResultVerse verse(int i, List<String> terms) {
            Book b = Books.byId(book[i]);
            BibleRepository.VerseRef ref = new BibleRepository.VerseRef(b, chapter[i], verse[i]);
            String[] text = jdbc.query("SELECT text, tags FROM verses WHERE book_id = ? AND chapter = ? AND verse = ?",
                            (rs, n) -> new String[]{rs.getString(1), rs.getString(2)}, book[i], chapter[i], verse[i])
                    .stream().findFirst().orElse(new String[]{null, null});
            List<Hit> hits = new ArrayList<>();
            Map<String, String> glosses = new LinkedHashMap<>();
            jdbc.query("""
                    SELECT ws.strongs, w.original, w.gloss FROM word_strongs ws JOIN words w ON w.id = ws.word_id
                    WHERE ws.book_id = ? AND ws.chapter = ? AND ws.verse = ? AND ws.strongs IN (%s)
                    ORDER BY w.position, w.id""".formatted(placeholders(terms.size())),
                    rs -> {
                        int term = terms.indexOf(rs.getString(1));
                        hits.add(new Hit(rs.getString(2), term));
                        glosses.merge(rs.getString(1), rs.getString(3) == null ? "" : rs.getString(3),
                                (a, c) -> a + " | " + c);
                    },
                    params(new Object[]{book[i], chapter[i], verse[i]}, terms));
            return new ResultVerse(chapter[i] + ":" + verse[i], ref.url(),
                    EnglishHighlight.htmlTerms(text[0], text[1], terms, glosses), hits);
        }
    }

    // ---------------------------------------------------------------- the LXX (books of the Hebrew Bible)

    private final class LxxVerses implements Verses {
        final String[] lxxBook;
        final int[] lxxChapter;
        final String[] lxxVerse;
        final int[] bookId;
        final int[] chapter;
        final int[] verse;
        /** The LXX book of each verse, as a number: JoshA and JoshB, Dan and DanTh are kept apart. */
        final int[] group;
        final Map<String, Integer> number = new HashMap<>();

        LxxVerses() {
            // In LXX reading order: the English Bible's book order, then Rahlfs' order of the words.
            List<Row> rows = jdbc.query("""
                    SELECT lw.book, lw.chapter, lw.verse, r.book_id, r.chapter, r.verse
                    FROM lxx_words lw
                    JOIN lxx_verse_ref r ON r.lxx_book = lw.book AND r.lxx_chapter = lw.chapter AND r.lxx_verse = lw.verse
                    GROUP BY lw.book, lw.chapter, lw.verse
                    ORDER BY r.book_id, MIN(lw.id)""",
                    (rs, i) -> new Row(rs.getString(1), rs.getInt(2), rs.getString(3), rs.getInt(4), rs.getInt(5),
                            rs.getInt(6)));
            int n = rows.size();
            lxxBook = new String[n];
            lxxChapter = new int[n];
            lxxVerse = new String[n];
            bookId = new int[n];
            chapter = new int[n];
            verse = new int[n];
            group = new int[n];
            Map<String, Integer> groups = new HashMap<>();
            for (int i = 0; i < n; i++) {
                Row r = rows.get(i);
                lxxBook[i] = r.lxxBook();
                lxxChapter[i] = r.lxxChapter();
                lxxVerse[i] = r.lxxVerse();
                bookId[i] = r.bookId();
                chapter[i] = r.chapter();
                verse[i] = r.verse();
                group[i] = groups.computeIfAbsent(r.lxxBook(), k -> groups.size());
                number.put(key(r.lxxBook(), r.lxxChapter(), r.lxxVerse()), i);
            }
        }

        private static String key(String book, int chapter, String verse) {
            return book + "|" + chapter + "|" + verse;
        }

        @Override
        public int[] book() {
            return group;
        }

        @Override
        public int[] containing(String strongs) {
            List<Integer> out = new ArrayList<>();
            jdbc.query("SELECT DISTINCT book, chapter, verse FROM lxx_words WHERE strongs = ?", rs -> {
                Integer n = number.get(key(rs.getString(1), rs.getInt(2), rs.getString(3)));
                if (n != null) {
                    out.add(n); // verses of books outside the Hebrew Bible (Tobit, Maccabees...) aren't numbered
                }
            }, strongs);
            return sorted(out);
        }

        ResultPassage passage(PassageFinder.Passage p, List<String> terms) {
            int s = p.start();
            int e = p.end();
            Book b = Books.byId(bookId[s]);
            List<ResultVerse> verses = new ArrayList<>();
            boolean renumbered = false;
            for (int i = s; i <= e; i++) {
                verses.add(verse(i, terms));
                renumbered |= renumbered(i);
            }
            String label = b.name() + " " + range(chapter[s], String.valueOf(verse[s]), chapter[e], String.valueOf(verse[e]));
            if (renumbered) {
                label += " (LXX " + (lxxBook[s].equals("2Esdr") ? "2 Esdras " : "")
                        + range(lxxChapter[s], lxxVerse[s], lxxChapter[e], lxxVerse[e]) + ")";
            }
            return new ResultPassage(label, new BibleRepository.VerseRef(b, chapter[s], verse[s]).url() + "?text=lxx",
                    verses);
        }

        /** True if the LXX numbers this verse differently from the English Bible. */
        private boolean renumbered(int i) {
            return lxxBook[i].equals("2Esdr") || lxxChapter[i] != chapter[i] || !lxxVerse[i].equals(String.valueOf(verse[i]));
        }

        private ResultVerse verse(int i, List<String> terms) {
            Book b = Books.byId(bookId[i]);
            BibleRepository.VerseRef ref = new BibleRepository.VerseRef(b, chapter[i], verse[i]);
            String english = jdbc.query("SELECT text FROM lxx_english WHERE book = ? AND chapter = ? AND verse = ?",
                    (rs, n) -> rs.getString(1), lxxBook[i], lxxChapter[i], lxxVerse[i]).stream().findFirst().orElse(null);
            List<Greek> words = jdbc.query("""
                    SELECT original, strongs, gloss FROM lxx_words INDEXED BY idx_lxx_words_verse
                    WHERE book = ? AND chapter = ? AND verse = ? ORDER BY position""",
                    (rs, n) -> new Greek(rs.getString(1), rs.getString(2), rs.getString(3)),
                    lxxBook[i], lxxChapter[i], lxxVerse[i]);
            List<Hit> hits = new ArrayList<>();
            Map<String, String> glosses = new LinkedHashMap<>();
            StringBuilder greek = new StringBuilder("<span lang=\"grc\" class=\"occ-greek\">");
            boolean first = true;
            for (Greek w : words) {
                int term = w.strongs() == null ? -1 : terms.indexOf(w.strongs());
                String original = escapeHtml(w.original());
                if (!first) {
                    greek.append(' ');
                }
                first = false;
                if (term >= 0) {
                    hits.add(new Hit(w.original(), term));
                    glosses.merge(w.strongs(), w.gloss() == null ? "" : w.gloss(), (a, c) -> a + " | " + c);
                    greek.append("<b class=\"term term-").append(term).append("\">").append(original).append("</b>");
                } else {
                    greek.append(original);
                }
            }
            greek.append("</span> <span class=\"occ-note\">(No English for this verse in Brenton's translation; the Greek is shown.)</span>");
            String label = chapter[i] + ":" + verse[i] + (renumbered(i)
                    ? " (LXX " + (lxxBook[i].equals("2Esdr") ? "2 Esdras " : "") + lxxChapter[i] + ":" + lxxVerse[i] + ")"
                    : "");
            String html = english != null ? EnglishHighlight.htmlTerms(english, null, terms, glosses) : greek.toString();
            return new ResultVerse(label, ref.url() + "?text=lxx", html, hits);
        }
    }

    // ---------------------------------------------------------------- helpers

    /** An LXX verse and the English Bible verse it belongs to. (Not declared inside LxxVerses: javac 17 miscompiles that.) */
    private record Row(String lxxBook, int lxxChapter, String lxxVerse, int bookId, int chapter, int verse) {
    }

    /** A Greek word of an LXX verse. */
    private record Greek(String original, String strongs, String gloss) {
    }

    /** "3:14–16", "3:35–4:2", or "3:16" for one verse. */
    static String range(int chapter1, String verse1, int chapter2, String verse2) {
        if (chapter1 == chapter2 && verse1.equals(verse2)) {
            return chapter1 + ":" + verse1;
        }
        return chapter1 + ":" + verse1 + "–" + (chapter1 == chapter2 ? "" : chapter2 + ":") + verse2;
    }

    private static int[] sorted(List<Integer> list) {
        int[] out = list.stream().mapToInt(Integer::intValue).toArray();
        Arrays.sort(out);
        return out;
    }

    private static String placeholders(int n) {
        return String.join(",", Collections.nCopies(n, "?"));
    }

    private static Object[] params(Object[] first, List<String> terms) {
        Object[] out = Arrays.copyOf(first, first.length + terms.size());
        for (int i = 0; i < terms.size(); i++) {
            out[first.length + i] = terms.get(i);
        }
        return out;
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
