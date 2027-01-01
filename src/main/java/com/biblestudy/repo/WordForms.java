package com.biblestudy.repo;

import com.biblestudy.model.Book;
import com.biblestudy.model.BookGroups;
import com.biblestudy.model.Books;
import com.biblestudy.model.GrammarCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The forms a word of a Strong's number is written in (ἠγάπησεν, ἀγαπᾷ…), each with its grammar and how often it
 * occurs, and where (the user's request, 2027-01-01), for its Strong's page. A form is a spelling
 * with one parsing, so a spelling that can be two things is two forms. Accents that only change with the word's place
 * in the sentence, punctuation and the Hebrew chant marks are taken off first ({@link #spelling}); of a Hebrew word
 * written with others ("and he said"), the form is the word's own piece.
 */
@Repository
public class WordForms {

    /** One piece of a form's grammar: title "Tense", value "Aorist" ("2nd Aorist" too), words as in the text's own
     *  parsing ("2nd Aorist"), and its colour slot ({@code --g-tense}). */
    public record Fact(String title, String value, String words, String slot) {
    }

    /**
     * A form: its place in the list, how it is written and said, its grammar code and the same in words
     * ("Verb · Aorist · Active · Indicative · 3rd · Singular"), what that means, when it happens for a verb ({@link
     * #time}), its most common English in the texts, the other common ones, and how often it occurs.
     */
    public record Form(int id, String spelling, String translit, String code, String phrase, List<Fact> facts,
                       String means, String time, String gloss, List<String> glosses, int count) {
    }

    public record BookRef(String code, String name) {
    }

    /**
     * A word in one text. {@code text} is "ot", "nt" or "lxx"; {@code texts} the ones it is in, with its count.
     * {@code occ}: each occurrence in the home page's order as {form id, place in books, chapter, verse, place in
     * wholes}; {@code wholes}: the whole words as they stand in the text (a Hebrew form with its "and", "the"…).
     */
    public record Word(String strongs, String display, String lemma, String translit, String gloss, String lang,
                       String text, Map<String, Integer> texts, int total, List<Form> forms, List<BookRef> books,
                       List<int[]> occ, List<String> wholes) {
    }

    /** A word of a verse in its own language: as written, its English, and whether it is the occurrence asked for. */
    public record VerseWord(String original, String translit, String gloss, boolean hit) {
    }

    /** An occurrence's verse: its place in {@link Word#occ}, label, page, English with the word in {@code <b>} (null if
     *  the LXX verse has none), and the words of the verse. */
    public record Verse(int i, String label, String url, String html, List<VerseWord> words) {
    }

    private record Loaded(Word word, List<Long> ids) {
    }

    private final JdbcTemplate jdbc;
    private final BibleRepository repo;
    /** The words looked at last: a page asks for the same one again with each click. */
    private final Map<String, Loaded> loaded = Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Loaded> eldest) {
            return size() > 40;
        }
    });

    public WordForms(JdbcTemplate jdbc, BibleRepository repo) {
        this.jdbc = jdbc;
        this.repo = repo;
    }

    /** A word's forms in a text (null: the one it is in; "lxx" for the Greek Old Testament); empty if it is in none. */
    public Optional<Word> word(String number, String text) {
        return load(number, text).map(Loaded::word);
    }

    private Optional<Loaded> load(String number, String text) {
        Optional<String> strongs = BibleRepository.normalizeStrongs(number);
        if (strongs.isEmpty()) {
            return Optional.empty();
        }
        String s = strongs.get();
        Map<String, Integer> texts = new LinkedHashMap<>();
        int here = repo.occurrenceCount(s), lxx = s.startsWith("G") ? repo.lxxOccurrenceCount(s) : 0;
        if (here > 0) {
            texts.put(s.startsWith("G") ? "nt" : "ot", here);
        }
        if (lxx > 0) {
            texts.put("lxx", lxx);
        }
        if (texts.isEmpty()) {
            return Optional.empty();
        }
        String t = texts.containsKey(text) ? text : texts.keySet().iterator().next();
        return Optional.of(loaded.computeIfAbsent(s + t, k -> read(s, t, texts)));
    }

    private record Row(long id, int book, int chapter, int verse, String original, String parts, String translit,
                       String translitParts, String gloss, String glossParts, String grammar, String tags, String lemma) {
    }

    private Loaded read(String strongs, String text, Map<String, Integer> texts) {
        boolean lxx = text.equals("lxx"), hebrew = strongs.startsWith("H");
        List<Row> rows = jdbc.query(lxx ? """
                SELECT lw.id, r.book_id, r.chapter, r.verse, lw.original, NULL, lw.translit, NULL, lw.gloss, NULL, lw.grammar, NULL, lw.lemma
                FROM lxx_words lw
                JOIN lxx_verse_ref r ON r.lxx_book = lw.book AND r.lxx_chapter = lw.chapter AND r.lxx_verse = lw.verse
                WHERE lw.strongs = ? ORDER BY\s""" + BookGroups.homeOrderSql("r.book_id") + ", lw.id" : """
                SELECT w.id, w.book_id, w.chapter, w.verse, w.original, w.original_parts, w.translit, w.translit_parts, w.gloss, w.gloss_parts, w.grammar, w.tags, w.lemma
                FROM word_strongs ws JOIN words w ON w.id = ws.word_id
                WHERE ws.strongs = ? ORDER BY\s""" + BookGroups.homeOrderSql("w.book_id") + ", w.chapter, w.verse, w.position, w.id",
                (rs, i) -> new Row(rs.getLong(1), rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getString(5), rs.getString(6),
                        rs.getString(7), rs.getString(8), rs.getString(9), rs.getString(10), rs.getString(11),
                        rs.getString(12), rs.getString(13)), strongs);
        List<BibleRepository.LexiconEntry> lexicon = repo.lexicon(strongs);
        String lemma = lexicon.isEmpty() ? rows.get(0).lemma() : lexicon.get(0).lemma();
        boolean name = lemma != null && !lemma.isEmpty() && Character.isUpperCase(lemma.codePointAt(0));

        // the forms, by spelling and grammar
        class Sum {
            final String spelling;
            final GrammarCode grammar;
            final Map<String, Integer> translits = new HashMap<>();
            final Map<String, Map<String, Integer>> glosses = new LinkedHashMap<>(); // in small letters: as written
            int count;

            Sum(String spelling, GrammarCode grammar) {
                this.spelling = spelling;
                this.grammar = grammar;
            }
        }
        Map<String, Sum> sums = new LinkedHashMap<>();
        List<String> keys = new ArrayList<>();
        for (Row r : rows) {
            List<GrammarCode> codes = lxx ? repo.lxxGrammarParts(r.grammar(), r.lemma()) : repo.grammarParts(r.grammar());
            int at = piece(r.tags(), strongs, codes.size());
            GrammarCode code = codes.isEmpty() ? new GrammarCode(r.grammar(), null, null, null, null) : codes.get(at);
            String spelling = spelling(part(r.parts(), at, codes.size(), r.original()), hebrew, name);
            String key = spelling + " " + code.code();
            keys.add(key);
            Sum sum = sums.computeIfAbsent(key, k -> new Sum(spelling, code));
            sum.count++;
            String translit = part(r.translitParts(), at, codes.size(), r.translit());
            if (translit != null) {
                sum.translits.merge(translit.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("[.,;·’]+$", ""), 1, Integer::sum);
            }
            String gloss = english(part(r.glossParts(), at, codes.size(), r.gloss()));
            if (gloss != null) {
                sum.glosses.computeIfAbsent(gloss.toLowerCase(java.util.Locale.ROOT), k -> new HashMap<>()).merge(gloss, 1, Integer::sum);
            }
        }
        List<Map.Entry<String, Sum>> order = new ArrayList<>(sums.entrySet());
        order.sort(Comparator.comparingInt((Map.Entry<String, Sum> e) -> -e.getValue().count));
        Map<String, Integer> ids = new HashMap<>();
        List<Form> forms = new ArrayList<>();
        for (Map.Entry<String, Sum> e : order) {
            Sum s = e.getValue();
            List<Fact> facts = facts(s.grammar);
            List<String> glosses = s.glosses.values().stream()
                    .sorted(Comparator.comparingInt((Map<String, Integer> m) -> -m.values().stream().mapToInt(n -> n).sum()))
                    .limit(4).map(m -> m.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey()).toList();
            ids.put(e.getKey(), forms.size());
            forms.add(new Form(forms.size(), s.spelling, s.translits.entrySet().stream().max(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey).orElse(null), s.grammar.code(),
                    facts.isEmpty() ? s.grammar.phrase() : facts.stream().map(Fact::words).collect(Collectors.joining(" · ")),
                    facts, s.grammar.explained().stream().map(GrammarCode.Segment::text).collect(Collectors.joining()),
                    time(s.grammar), glosses.isEmpty() ? null : glosses.get(0), glosses, s.count));
        }
        List<BookRef> books = new ArrayList<>();
        Map<Integer, Integer> bookAt = new HashMap<>();
        List<String> wholes = new ArrayList<>();
        Map<String, Integer> wholeAt = new HashMap<>();
        List<int[]> occ = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int b = bookAt.computeIfAbsent(r.book(), k -> {
                Book book = Books.byId(k);
                books.add(new BookRef(book.code(), book.name()));
                return books.size() - 1;
            });
            int w = wholeAt.computeIfAbsent(spelling(r.original(), hebrew, name), k -> {
                wholes.add(k);
                return wholes.size() - 1;
            });
            occ.add(new int[] {ids.get(keys.get(i)), b, r.chapter(), r.verse(), w});
        }
        return new Loaded(new Word(strongs, BibleRepository.displayStrongs(strongs), lemma,
                lexicon.isEmpty() ? null : lexicon.get(0).translit(), lexicon.isEmpty() ? null : lexicon.get(0).gloss(),
                hebrew ? "he" : "grc", text, texts, rows.size(), forms, books, occ, wholes), rows.stream().map(Row::id).toList());
    }

    /** A gloss without the words the translators added ("[the] king of") and the sentence's punctuation; null if empty. */
    static String english(String gloss) {
        if (gloss == null) {
            return null;
        }
        String g = gloss.replaceAll("[\\[<][^\\]>]*[\\]>]", " ").replaceAll("\\s+", " ")
                .replaceAll("^[\\s,.;:!?“”\"‘’'(]+|[\\s,.;:!?“”\"‘’')]+$", "");
        return g.isEmpty() ? null : g;
    }

    /** Which piece of a word written with others carries the number: its tag's place, if each piece has one tag. */
    private static int piece(String tags, String strongs, int pieces) {
        if (pieces < 2 || tags == null) {
            return 0;
        }
        String[] t = tags.trim().split("\\s+");
        for (int i = 0; i < t.length && i < pieces; i++) {
            if (t[i].startsWith(strongs)) {
                return i;
            }
        }
        return 0;
    }

    private static String part(String parts, int at, int pieces, String whole) {
        String[] p = parts == null ? new String[0] : parts.split("/", -1);
        return p.length > 1 && p.length == pieces ? p[at] : whole;
    }

    /**
     * A form's spelling as listed: without punctuation; Greek with the accent it has on its own (ἀγαπὴ is ἀγαπή, and
     * the second accent before a small word goes) and a small first letter unless it is a name; Hebrew without the
     * chant marks.
     */
    static String spelling(String original, boolean hebrew, boolean name) {
        if (hebrew) {
            // a section mark after the verse's end ("׃ ס", "׃ פ") is not part of the word
            return original.replaceFirst("(?<=[\\u05C3\\s])\\s*[\\u05E1\\u05E4](\\s+[\\u05E1\\u05E4])*\\s*$", "")
                    .replaceAll("[\\u0591-\\u05AF\\u05BD\\u05BE\\u05C0\\u05C3-\\u05C6/\\\\]", "").trim().replaceAll("\\s+", " ");
        }
        StringBuilder out = new StringBuilder();
        boolean accented = false;
        for (char c : Normalizer.normalize(original, Normalizer.Form.NFD).toCharArray()) {
            if (c == '\u0300' || c == '\u0301' || c == '\u0342') {
                if (!accented) {
                    out.append(c == '\u0300' ? '\u0301' : c);
                }
                accented = true;
            } else if (Character.isLetter(c) || Character.getType(c) == Character.NON_SPACING_MARK || c == '’' || c == '᾽') {
                out.append(c == '᾽' ? '’' : c);
            }
        }
        String s = Normalizer.normalize(out, Normalizer.Form.NFC);
        return name || s.isEmpty() ? s : s.substring(0, 1).toLowerCase(java.util.Locale.ROOT) + s.substring(1);
    }

    /** A form's grammar: "2nd Aorist" counts as Aorist, and a voice as Active, Middle, Passive or "Middle or Passive". */
    static List<Fact> facts(GrammarCode code) {
        return code.facts().stream().map(f -> {
            String v = f.value();
            if (f.title().equals("Tense")) {
                v = v.replaceFirst("^2nd ", "");
            } else if (f.title().equals("Voice")) {
                v = v.replaceFirst(" Deponent$", "");
            } else if (f.title().equals("Person")) {
                v = v.replace("First", "1st").replace("Second", "2nd").replace("Third", "3rd").replaceFirst("^(\\S+) .*", "$1");
            }
            return new Fact(f.title(), v, f.words(), f.slot());
        }).toList();
    }

    /**
     * When a verb's form usually happens, in plain groups: "past", "perfect" (done, and still so: Greek only),
     * "present", "future", "command", "wish" (may, might, let), "participle" (loving), "infinitive" (to love); null for
     * other words. Only usually: neither language's forms are tenses as English has them.
     */
    static String time(GrammarCode code) {
        Map<String, String> f = new HashMap<>();
        Map<String, Map<String, String>> notes = new HashMap<>();
        for (GrammarCode.Fact x : code.facts()) {
            f.putIfAbsent(x.title(), x.value());
            notes.putIfAbsent(x.title(), x.notes());
        }
        if (!"Verb".equals(f.get("Part of Speech"))) {
            return null;
        }
        String form = f.get("Form"), mood = f.get("Mood"), tense = f.getOrDefault("Tense", "");
        if (form != null) { // Hebrew
            String m = notes.get("Form").getOrDefault("Mood", "").toLowerCase(java.util.Locale.ROOT);
            return form.startsWith("Participle") ? "participle" : form.startsWith("Infinitive") ? "infinitive"
                    : form.startsWith("Imperative") ? "command"
                    : m.startsWith("juss") || m.startsWith("cohort") || form.startsWith("Conjunction") ? "wish" // "that he may"
                    : form.equals("Perfect") || form.equals("Consecutive Imperfect") ? "past" : "future";
        }
        if (mood == null) {
            return null;
        }
        return switch (mood) {
            case "Participle" -> "participle";
            case "Infinitive" -> "infinitive";
            case "Imperative" -> "command";
            case "Subjunctive", "Optative" -> "wish";
            default -> tense.endsWith("Aorist") || tense.equals("Imperfect") || tense.endsWith("Pluperfect") ? "past"
                    : tense.endsWith("Perfect") ? "perfect" : tense.endsWith("Future") ? "future" : "present";
        };
    }

    /** The verses of some occurrences, by their places in {@link Word#occ}, in the order asked. */
    public List<Verse> verses(String number, String text, List<Integer> places) {
        Loaded l = load(number, text).orElse(null);
        if (l == null) {
            return List.of();
        }
        boolean lxx = l.word().text().equals("lxx");
        List<Verse> out = new ArrayList<>();
        for (int i : places) {
            if (i < 0 || i >= l.ids().size()) {
                continue;
            }
            int[] o = l.word().occ().get(i);
            Book book = Books.find(l.word().books().get(o[1]).code()).orElseThrow();
            BibleRepository.VerseRef ref = new BibleRepository.VerseRef(book, o[2], o[3]);
            long id = l.ids().get(i);
            String label = ref.label();
            if (lxx) {
                label = jdbc.query("SELECT book, chapter, verse FROM lxx_words WHERE id = ?",
                        (rs, n) -> BibleRepository.lxxLabel(ref, rs.getString(1), rs.getInt(2), rs.getString(3)), id).get(0);
            }
            List<VerseWord> words = jdbc.query(lxx ? """
                    SELECT x.id, x.original, x.translit, x.gloss FROM lxx_words w JOIN lxx_words x ON x.book = w.book AND x.chapter = w.chapter AND x.verse = w.verse
                    WHERE w.id = ? ORDER BY x.position""" : """
                    SELECT x.id, x.original, x.translit, x.gloss FROM words w JOIN words x ON x.book_id = w.book_id AND x.chapter = w.chapter AND x.verse = w.verse
                    WHERE w.id = ? ORDER BY x.position, x.id""",
                    (rs, n) -> new VerseWord(rs.getString(2), rs.getString(3), rs.getString(4), rs.getLong(1) == id), id);
            String gloss = words.stream().filter(VerseWord::hit).map(VerseWord::gloss).findFirst().orElse(null);
            String html = jdbc.query(lxx ? """
                    SELECT e.text, NULL FROM lxx_words w JOIN lxx_english e ON e.book = w.book AND e.chapter = w.chapter AND e.verse = w.verse WHERE w.id = ?""" : """
                    SELECT v.text, v.tags FROM words w JOIN verses v ON v.book_id = w.book_id AND v.chapter = w.chapter AND v.verse = w.verse WHERE w.id = ?""",
                    (rs, n) -> Optional.ofNullable(EnglishHighlight.html(rs.getString(1), rs.getString(2), l.word().strongs(), gloss)), id)
                    .stream().flatMap(Optional::stream).findFirst().orElse(null);
            out.add(new Verse(i, label, ref.url() + (lxx ? "?text=lxx" : ""), html, words));
        }
        return out;
    }

    /**
     * The occurrence at a place in the text, as its place in {@link Word#occ}: "Jhn.3.16.5" is John 3:16, the word at
     * position 5 (as the verse page numbers them). Empty if the word isn't there.
     */
    public Optional<Integer> at(Word word, String place) {
        String[] p = place == null ? new String[0] : place.split("\\.");
        if (p.length != 4 || !(p[1] + p[2] + p[3]).matches("\\d{3,12}")) {
            return Optional.empty();
        }
        Loaded l = load(word.strongs(), word.text()).orElseThrow();
        int chapter = Integer.parseInt(p[1]), verse = Integer.parseInt(p[2]), position = Integer.parseInt(p[3]);
        for (int i = 0; i < word.occ().size(); i++) {
            int[] o = word.occ().get(i);
            if (o[2] == chapter && o[3] == verse && word.books().get(o[1]).code().equals(p[0])) {
                Integer here = jdbc.queryForObject("SELECT position FROM " + (word.text().equals("lxx") ? "lxx_words" : "words")
                        + " WHERE id = ?", Integer.class, l.ids().get(i));
                if (here != null && here == position) {
                    return Optional.of(i);
                }
            }
        }
        return Optional.empty();
    }

    /** The words of an occurrence's verse with their numbers and grammar, as on its verse page. */
    public List<BibleRepository.Word> verseWords(Word word, int i) {
        Loaded l = load(word.strongs(), word.text()).orElseThrow();
        int[] o = word.occ().get(i);
        if (!word.text().equals("lxx")) {
            return repo.words(Books.find(word.books().get(o[1]).code()).orElseThrow(), o[2], o[3]);
        }
        return jdbc.query("SELECT book, chapter, verse FROM lxx_words WHERE id = ?",
                (rs, n) -> repo.lxxWords(rs.getString(1), rs.getInt(2), rs.getString(3)), l.ids().get(i)).get(0);
    }
}
