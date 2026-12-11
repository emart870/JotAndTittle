package com.biblestudy.data;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Adds Thayer's Greek-English Lexicon of the New Testament (J. H. Thayer, corrected edition 1889; public domain) to
 * the Greek Strong's numbers, shown on Strong's pages under Strong's Greek Dictionary. The text is the
 * Every-Promise edition (CC0): Markdown files, one per range of numbers, each entry a {@code ### headword} heading,
 * a {@code `Strong's G26`} line and the definition in paragraphs. Entries are separated by {@code ---} lines.
 *
 * <p>The text is turned into HTML here, once, and stored in the {@code greek_lexicon} table (source "thayer").
 * Scripture references become links to the verse pages, Strong's numbers links to their pages, and Greek and Hebrew
 * words are marked with their language so they get the right font.
 */
final class ThayerImporter {

    private static final Logger log = LoggerFactory.getLogger(ThayerImporter.class);

    static final String THAYER = "thayer";

    private static final Pattern ENTRY = Pattern.compile("^###\\s*(.+?)\\n`Strong's G(\\d+)`\\n(.*)$", Pattern.DOTALL);

    private final Connection db;
    private final Path dir;

    ThayerImporter(Connection db, Path dataDir) {
        this.db = db;
        this.dir = dataDir.resolve(SourceFiles.THAYER_DIR);
    }

    /** Adds the entries to the {@code greek_lexicon} table, which {@link GreekLexiconImporter} has made. */
    void run() throws SQLException, IOException {
        int count = 0;
        int missing = 0;
        try (PreparedStatement ps = db.prepareStatement(
                "INSERT INTO greek_lexicon(strongs, source, html, sort) VALUES (?, ?, ?, 1)")) {
            for (String name : SourceFiles.THAYER_FILES) {
                Path file = dir.resolve(name);
                if (!Files.exists(file)) {
                    missing++; // Thayer's is optional: see SourceFiles.fetchThayer
                    continue;
                }
                for (Entry e : entries(Files.readString(file, StandardCharsets.UTF_8))) {
                    ps.setString(1, e.strongs());
                    ps.setString(2, THAYER);
                    ps.setString(3, e.html());
                    ps.addBatch();
                    count++;
                }
            }
            ps.executeBatch();
        }
        if (missing > 0) {
            log.warn("{} of Thayer's {} files are missing from {}; those entries are left out",
                    missing, SourceFiles.THAYER_FILES.size(), dir);
        }
        log.info("Imported Thayer's Greek-English Lexicon for {} Greek numbers", count);
    }

    record Entry(String strongs, String html) {
    }

    /** Every entry in one of the Markdown files. */
    static List<Entry> entries(String markdown) {
        List<Entry> out = new ArrayList<>();
        for (String block : markdown.replace("\r\n", "\n").split("\n---\n")) {
            Matcher m = ENTRY.matcher(block.strip());
            if (!m.matches()) {
                continue; // the file's title and its links back to the contents
            }
            String number = m.group(2);
            if (number.length() > 4) {
                continue;
            }
            String html = html(m.group(3));
            if (!html.isEmpty()) {
                out.add(new Entry("G" + "0".repeat(4 - number.length()) + number, html));
            }
        }
        return out;
    }

    /** A list marker at the start of a paragraph: I., 1., a. or α. */
    private static final Pattern MARKER = Pattern.compile("^((?:[IVX]{1,4})|\\d{1,2}|[a-z]|[α-ω])\\.\\s+(.*)$", Pattern.DOTALL);
    /** "STRONGS NT 14: ἀγαθουργέωἀγαθουργέω, ..." at the start of some entries: the number, and the headword twice. */
    private static final Pattern STRONGS_PREFIX = Pattern.compile("^STRON[gG][sS] NT \\d+[a-z]?:\\s*");
    private static final Pattern DOUBLED_HEAD = Pattern.compile("^(\\S{2,}?)\\1");
    /** A field of the short entries ("- Definition:", "- Origin: from G575"). */
    private static final Pattern FIELD = Pattern.compile("^- ([A-Za-z() ]+):\\s*(.*)$", Pattern.DOTALL);

    /** The definition (everything under the Strong's line) as HTML. */
    static String html(String body) {
        List<String> paragraphs = new ArrayList<>();
        for (String p : body.strip().split("\\n\\s*\\n")) {
            String s = p.strip().replaceAll("\\s*\\n\\s*", " ");
            if (!s.isEmpty()) {
                paragraphs.add(s);
            }
        }
        // About 100 entries are only the short "Thayer's Definitions" (Original, Transliteration, Definition,
        // Origin, ...), sometimes after a copy of the same in another layout. Keep the definition and the origin.
        int fields = -1;
        for (int i = 0; i < paragraphs.size(); i++) {
            if (paragraphs.get(i).startsWith("- Original:")) {
                fields = i;
                break;
            }
        }
        List<String> text = new ArrayList<>();
        String origin = null;
        if (fields >= 0) {
            String field = "";
            for (String p : paragraphs.subList(fields, paragraphs.size())) {
                Matcher f = FIELD.matcher(p);
                if (f.matches()) {
                    field = f.group(1);
                    if (field.equals("Origin") && !f.group(2).isBlank()) {
                        origin = f.group(2);
                    }
                } else if (field.equals("Definition")) {
                    text.add(p);
                }
            }
        } else {
            for (String p : paragraphs) {
                Matcher prefix = STRONGS_PREFIX.matcher(p);
                text.add(prefix.find() ? DOUBLED_HEAD.matcher(p.substring(prefix.end())).replaceFirst("$1") : p);
            }
        }
        if (text.isEmpty() && origin == null) {
            return "";
        }
        // The kinds of marker the entry uses (I., 1., a., α.), outermost first: the outermost is level 0.
        boolean[] used = new boolean[4];
        for (String p : text) {
            Matcher m = MARKER.matcher(p);
            if (m.matches()) {
                used[kind(m.group(1))] = true;
            }
        }
        StringBuilder out = new StringBuilder("<div class=\"thayer-entry\">");
        for (String p : text) {
            Matcher m = MARKER.matcher(p);
            if (m.matches()) {
                int kind = kind(m.group(1));
                int level = 0;
                for (int k = 0; k < kind; k++) {
                    level += used[k] ? 1 : 0;
                }
                out.append("<div class=\"def-sense level-").append(level).append("\"><span class=\"sense-n\">")
                        .append(m.group(1)).append(".</span><span class=\"sense-text\">").append(inline(m.group(2)))
                        .append("</span></div>");
            } else {
                out.append("<p>").append(inline(p)).append("</p>");
            }
        }
        if (origin != null) {
            out.append("<p><span class=\"def-label\">Origin</span> ").append(inline(origin)).append("</p>");
        }
        if (EDITIONS.matcher(body).find()) {
            out.append("<p class=\"def-note\">Thayer notes which printed Greek New Testaments read a word: "
                    + "R or Rec. the Received Text, G Griesbach, L Lachmann, T Tischendorf, Tr Tregelles, "
                    + "WH Westcott and Hort. Sept. is the Septuagint (LXX), the Greek Old Testament.</p>");
        }
        return out.append("</div>").toString();
    }

    /** The edition letters Thayer cites ("Act 14:17 L T Tr WH for R ..."), or the Septuagint. */
    private static final Pattern EDITIONS = Pattern.compile("\\b(?:L T|T Tr|Tr WH|WH|Rec\\.|Sept\\.)(?![\\p{L}])");

    /** 0 for I., II.; 1 for 1., 2.; 2 for a., b.; 3 for α., β. */
    private static int kind(String marker) {
        return marker.matches("[IVX]+") ? 0 : marker.matches("\\d+") ? 1 : marker.matches("[a-z]") ? 2 : 3;
    }

    private static final String GREEK = "\\x{0370}-\\x{03FF}\\x{1F00}-\\x{1FFF}";
    private static final Pattern GREEK_RUN = Pattern.compile(
            "[" + GREEK + "][" + GREEK + "\\x{0300}-\\x{036F}´]*(?:[ ,'’]+[" + GREEK + "][" + GREEK + "\\x{0300}-\\x{036F}´]*)*");
    private static final String HEBREW = "\\x{0590}-\\x{05FF}\\x{FB1D}-\\x{FB4F}";
    private static final Pattern HEBREW_RUN = Pattern.compile("[" + HEBREW + "]+(?:[ ,]+[" + HEBREW + "]+)*");
    /** Strong's numbers in the text ("from G150"). */
    private static final Pattern STRONGS_REF = Pattern.compile("\\b([GH])(\\d{1,4})\\b");
    /** "Latin" run together with the Latin word that followed it in italics ("Latinstella"). */
    private static final Pattern LATIN = Pattern.compile("\\bLatin(?!(?:ism|isms|ity|ized?|s)\\b)(?=[a-z])");

    /** Thayer's book abbreviations, and the app's codes for them (books outside the 66 are not linked). */
    static final Map<String, String> BOOKS = Map.ofEntries(
            Map.entry("Gen", "Gen"), Map.entry("Exo", "Exo"), Map.entry("Lev", "Lev"), Map.entry("Num", "Num"),
            Map.entry("Deu", "Deu"), Map.entry("Jos", "Jos"), Map.entry("Jdg", "Jdg"), Map.entry("Rth", "Rut"),
            Map.entry("1Sa", "1Sa"), Map.entry("2Sa", "2Sa"), Map.entry("1Ki", "1Ki"), Map.entry("2Ki", "2Ki"),
            Map.entry("1Ch", "1Ch"), Map.entry("2Ch", "2Ch"), Map.entry("Ezr", "Ezr"), Map.entry("Neh", "Neh"),
            Map.entry("Est", "Est"), Map.entry("Job", "Job"), Map.entry("Psa", "Psa"), Map.entry("Pro", "Pro"),
            Map.entry("Ecc", "Ecc"), Map.entry("Son", "Sng"), Map.entry("Isa", "Isa"), Map.entry("Jer", "Jer"),
            Map.entry("Lam", "Lam"), Map.entry("Eze", "Ezk"), Map.entry("Dan", "Dan"), Map.entry("Hos", "Hos"),
            Map.entry("Joe", "Jol"), Map.entry("Amo", "Amo"), Map.entry("Oba", "Oba"), Map.entry("Jon", "Jon"),
            Map.entry("Mic", "Mic"), Map.entry("Nah", "Nam"), Map.entry("Hab", "Hab"), Map.entry("Zep", "Zep"),
            Map.entry("Hag", "Hag"), Map.entry("Zec", "Zec"), Map.entry("Mal", "Mal"),
            Map.entry("Mat", "Mat"), Map.entry("Mar", "Mrk"), Map.entry("Luk", "Luk"), Map.entry("Joh", "Jhn"),
            Map.entry("Act", "Act"), Map.entry("Rom", "Rom"), Map.entry("1Co", "1Co"), Map.entry("2Co", "2Co"),
            Map.entry("Gal", "Gal"), Map.entry("Eph", "Eph"), Map.entry("Php", "Php"), Map.entry("Col", "Col"),
            Map.entry("1Th", "1Th"), Map.entry("2Th", "2Th"), Map.entry("1Ti", "1Ti"), Map.entry("2Ti", "2Ti"),
            Map.entry("Tit", "Tit"), Map.entry("Phm", "Phm"), Map.entry("Heb", "Heb"), Map.entry("Jas", "Jas"),
            Map.entry("1Pe", "1Pe"), Map.entry("2Pe", "2Pe"), Map.entry("1Jn", "1Jn"), Map.entry("2Jn", "2Jn"),
            Map.entry("3Jn", "3Jn"), Map.entry("Jud", "Jud"), Map.entry("Rev", "Rev"));
    private static final Pattern VERSE_REF = Pattern.compile(
            "\\b(" + String.join("|", BOOKS.keySet()) + ") (\\d{1,3}):(\\d{1,3})((?:[-–]\\d{1,3})?)(?![\\d:])");

    /**
     * The text of a paragraph as HTML: escaped, with links for verses and Strong's numbers, and Greek and Hebrew
     * marked with their language. The links are put in first, since the language marks are made of ASCII.
     */
    static String inline(String text) {
        String s = HebrewLexiconImporter.escape(LATIN.matcher(text).replaceAll("Latin "));
        s = replace(VERSE_REF, s, m -> {
            String code = BOOKS.get(m.group(1));
            return "<a href=\"/verse/" + code + "/" + m.group(2) + "/" + m.group(3) + "\">" + m.group(0) + "</a>";
        });
        s = replace(STRONGS_REF, s, m -> "<a href=\"/strongs/" + m.group(1) + m.group(2) + "\">" + m.group(0) + "</a>");
        s = replace(GREEK_RUN, s, m -> "<span class=\"grk\" lang=\"grc\">" + m.group(0) + "</span>");
        s = replace(HEBREW_RUN, s, m -> "<span class=\"heb\" lang=\"he\" dir=\"rtl\">" + m.group(0) + "</span>");
        return s;
    }

    private static String replace(Pattern p, String s, java.util.function.Function<Matcher, String> f) {
        Matcher m = p.matcher(s);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(out, Matcher.quoteReplacement(f.apply(m)));
        }
        m.appendTail(out);
        return out.toString();
    }
}
