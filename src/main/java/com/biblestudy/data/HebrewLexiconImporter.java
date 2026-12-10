package com.biblestudy.data;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Adds two fuller Hebrew lexicons, from the Open Scriptures Hebrew Bible project (CC BY 4.0; the lexicon texts
 * themselves are public domain), to every Hebrew Strong's number:
 *
 * <ul>
 *   <li><b>Brown-Driver-Briggs</b> (BDB, 1906): the standard scholarly Hebrew lexicon, with its numbered senses
 *       and verb stems. The Lexical Index links each BDB entry to its Strong's number.</li>
 *   <li><b>Strong's Hebrew Dictionary</b> (1890): where the word comes from, its meaning, and every way the KJV
 *       translates it.</li>
 * </ul>
 *
 * The XML is turned into HTML here, once, and stored in the {@code hebrew_lexicon} table.
 */
final class HebrewLexiconImporter {

    private static final Logger log = LoggerFactory.getLogger(HebrewLexiconImporter.class);

    static final String BDB = "bdb";
    static final String STRONG = "strong";

    private final Connection db;
    private final Path dir;
    /** "bookId:hebrewChapter:hebrewVerse" to "chapter/verse" in English numbering (BDB cites the Hebrew). */
    private final Map<String, String> englishVerse = new HashMap<>();

    HebrewLexiconImporter(Connection db, Path dataDir) {
        this.db = db;
        this.dir = dataDir.resolve(SourceFiles.HEBREW_LEXICON_DIR);
    }

    void run() throws SQLException, IOException {
        try (Statement st = db.createStatement()) {
            st.execute("DROP TABLE IF EXISTS hebrew_lexicon");
            st.execute("""
                    CREATE TABLE hebrew_lexicon (
                        strongs TEXT NOT NULL,       -- plain Strong's, e.g. H0430
                        source TEXT NOT NULL,        -- bdb or strong
                        html TEXT NOT NULL,
                        sort INTEGER NOT NULL)""");
        }
        if (!Files.exists(dir.resolve(SourceFiles.BDB_FILE))) {
            log.warn("The Hebrew lexicons are missing from {}; skipping them", dir);
            return;
        }
        loadVerseNumbers();
        Document bdb = parse(dir.resolve(SourceFiles.BDB_FILE));
        Document index = parse(dir.resolve(SourceFiles.LEXICAL_INDEX_FILE));
        Document strong = parse(dir.resolve(SourceFiles.HEBREW_STRONG_FILE));

        Map<String, Element> bdbById = new HashMap<>();
        NodeList entries = bdb.getElementsByTagName("entry");
        for (int i = 0; i < entries.getLength(); i++) {
            Element e = (Element) entries.item(i);
            bdbById.put(e.getAttribute("id"), e);
        }

        // Strong's number -> BDB entries, in the order of their augmented letters (a, b, ...).
        record Link(String aug, int order, String bdb) {
        }
        Map<String, List<Link>> links = new LinkedHashMap<>();
        NodeList xrefs = index.getElementsByTagName("xref");
        for (int i = 0; i < xrefs.getLength(); i++) {
            Element x = (Element) xrefs.item(i);
            String number = x.getAttribute("strong");
            String id = x.getAttribute("bdb");
            if (number.matches("\\d{1,4}") && bdbById.containsKey(id)) {
                List<Link> list = links.computeIfAbsent(strongs(number), k -> new ArrayList<>());
                if (list.stream().noneMatch(l -> l.bdb().equals(id))) {
                    list.add(new Link(x.getAttribute("aug"), i, id));
                }
            }
        }

        int bdbCount = 0;
        int strongCount = 0;
        try (PreparedStatement ps = db.prepareStatement(
                "INSERT INTO hebrew_lexicon(strongs, source, html, sort) VALUES (?, ?, ?, ?)")) {
            for (Map.Entry<String, List<Link>> e : links.entrySet()) {
                StringBuilder html = new StringBuilder();
                e.getValue().stream()
                        .sorted(Comparator.comparing(Link::aug).thenComparingInt(Link::order))
                        .forEach(l -> html.append(bdbEntry(bdbById.get(l.bdb()))));
                if (!html.isEmpty()) {
                    add(ps, e.getKey(), BDB, html.toString(), 0);
                    bdbCount++;
                }
            }
            NodeList strongEntries = strong.getElementsByTagName("entry");
            for (int i = 0; i < strongEntries.getLength(); i++) {
                Element e = (Element) strongEntries.item(i);
                Matcher m = Pattern.compile("^H(\\d{1,4})$").matcher(e.getAttribute("id"));
                if (m.matches()) {
                    add(ps, strongs(m.group(1)), STRONG, strongEntry(e), 1);
                    strongCount++;
                }
            }
            ps.executeBatch();
        }
        try (Statement st = db.createStatement()) {
            st.execute("CREATE INDEX idx_hebrew_lexicon ON hebrew_lexicon(strongs, sort)");
        }
        log.info("Imported Brown-Driver-Briggs for {} and Strong's dictionary for {} Hebrew numbers",
                bdbCount, strongCount);
    }

    private static void add(PreparedStatement ps, String strongs, String source, String html, int sort)
            throws SQLException {
        ps.setString(1, strongs);
        ps.setString(2, source);
        ps.setString(3, html);
        ps.setInt(4, sort);
        ps.addBatch();
    }

    /** "430" to "H0430". */
    static String strongs(String number) {
        return "H" + "0".repeat(4 - number.length()) + number;
    }

    private void loadVerseNumbers() throws SQLException {
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("""
                     SELECT book_id, heb_chapter, heb_verse, MIN(chapter * 1000 + verse)
                     FROM words WHERE book_id <= 39 GROUP BY book_id, heb_chapter, heb_verse""")) {
            while (rs.next()) {
                int english = rs.getInt(4);
                englishVerse.put(rs.getInt(1) + ":" + rs.getInt(2) + ":" + rs.getInt(3),
                        english / 1000 + "/" + english % 1000);
            }
        }
    }

    static Document parse(Path file) throws IOException {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setExpandEntityReferences(false);
            return f.newDocumentBuilder().parse(file.toFile());
        } catch (ParserConfigurationException | SAXException e) {
            throw new IOException("Couldn't read " + file + ": " + e.getMessage(), e);
        }
    }

    // ---------------------------------------------------------------- Brown-Driver-Briggs

    private static final Pattern REF = Pattern.compile("^([1-3]?[A-Za-z]+)\\.(\\d+)\\.(\\d+)");
    private static final Pattern LEADING_COUNT = Pattern.compile("^(\\s*)(\\d+)(?=\\s|$)");
    /** In the source, a placeholder for a word in a script it can't show. */
    private static final List<String> SCRIPT_PLACEHOLDERS = List.of("Arabic", "Syriac", "Ethiopic", "Persian");

    String bdbEntry(Element entry) {
        StringBuilder out = new StringBuilder("<div class=\"bdb-entry\">");
        boolean headword = false;
        boolean countChecked = false;
        for (Node n = entry.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (headword && !countChecked && n.getNodeType() == Node.TEXT_NODE) {
                countChecked = true;
                Matcher m = LEADING_COUNT.matcher(n.getTextContent());
                if (m.find()) {
                    out.append(" <span class=\"bdb-count\" title=\"Times it occurs in the Old Testament, counted by BDB\">")
                            .append(m.group(2)).append("×</span>");
                    out.append(text(n.getTextContent().substring(m.end())));
                    continue;
                }
            }
            if (n instanceof Element e && e.getTagName().equals("w")) {
                headword = true;
            } else if (n instanceof Element) {
                countChecked = true;
            }
            bdbNode(n, out);
        }
        return out.append("</div>").toString().replaceAll("\\s+</div>", "</div>");
    }

    private void bdbNode(Node n, StringBuilder out) {
        if (n.getNodeType() == Node.TEXT_NODE) {
            out.append(text(n.getTextContent()));
            return;
        }
        if (!(n instanceof Element e)) {
            return;
        }
        switch (e.getTagName()) {
            case "status", "page" -> {
            }
            case "w" -> {
                String word = e.getTextContent().trim();
                if (!word.isEmpty()) {
                    out.append("<span class=\"heb\" lang=\"he\">").append(escape(word)).append("</span>");
                }
            }
            case "def" -> wrap(e, out, "<b>", "</b>");
            case "em", "asp" -> wrap(e, out, "<i>", "</i>");
            case "foreign" -> {
                String word = e.getTextContent().trim();
                if (!SCRIPT_PLACEHOLDERS.contains(word)) {
                    wrap(e, out, "<i>", "</i>");
                }
            }
            case "pos" -> {
                String raw = e.getTextContent().trim();
                out.append("<span class=\"pos\" title=\"").append(escape(raw)).append("\">")
                        .append(escape(BdbAbbreviations.partOfSpeech(raw))).append("</span>");
            }
            case "stem" -> {
                String raw = e.getTextContent().trim();
                String name = BdbAbbreviations.stem(raw);
                String meaning = BdbAbbreviations.stemMeaning(name);
                out.append("<span class=\"stem\">").append(escape(name)).append("</span>");
                if (meaning != null) {
                    out.append(" <span class=\"stem-note\">(").append(meaning).append(")</span>");
                }
            }
            case "ref" -> {
                String link = verseLink(e.getAttribute("r"));
                String label = escape(e.getTextContent().trim());
                out.append(link == null ? label : "<a href=\"" + link + "\">" + label + "</a>");
            }
            case "sense" -> {
                out.append("<div class=\"def-sense\">");
                String n2 = e.getAttribute("n");
                if (!n2.isEmpty()) {
                    out.append("<span class=\"sense-n\">")
                            .append(escape(n2.matches("[a-z]") ? "(" + n2 + ")" : n2 + ".")).append("</span>");
                }
                out.append("<div class=\"sense-text\">");
                children(e, out);
                out.append("</div></div>");
            }
            default -> children(e, out);
        }
    }

    private void wrap(Element e, StringBuilder out, String open, String close) {
        out.append(open);
        children(e, out);
        out.append(close);
    }

    private void children(Element e, StringBuilder out) {
        for (Node c = e.getFirstChild(); c != null; c = c.getNextSibling()) {
            bdbNode(c, out);
        }
    }

    /** "Job.8.12" to "/verse/Job/8/12", in English verse numbering; null if the book isn't recognised. */
    String verseLink(String osis) {
        Matcher m = REF.matcher(osis == null ? "" : osis);
        if (!m.find()) {
            return null;
        }
        Optional<Book> book = Books.find(m.group(1));
        if (book.isEmpty()) {
            return null;
        }
        Book b = book.get();
        if (b.id() > 39) {
            return "/verse/" + b.code() + "/" + m.group(2) + "/" + m.group(3);
        }
        String english = englishVerse.get(b.id() + ":" + m.group(2) + ":" + m.group(3));
        return english == null ? null : "/verse/" + b.code() + "/" + english;
    }

    // ---------------------------------------------------------------- Strong's Hebrew Dictionary

    static String strongEntry(Element entry) {
        StringBuilder out = new StringBuilder("<div class=\"strong-entry\">");
        Element head = firstChild(entry, "w");
        if (head != null) {
            out.append("<p class=\"def-head\"><span class=\"heb\" lang=\"he\">").append(escape(head.getTextContent().trim()))
                    .append("</span>");
            if (!head.getAttribute("xlit").isEmpty()) {
                out.append(" <span class=\"translit\">").append(escape(head.getAttribute("xlit"))).append("</span>");
            }
            if (!head.getAttribute("pron").isEmpty()) {
                out.append(" <span class=\"pron\" title=\"Pronunciation\">(").append(escape(head.getAttribute("pron")))
                        .append(")</span>");
            }
            String pos = BdbAbbreviations.strongPartOfSpeech(head.getAttribute("pos"));
            if (!pos.isEmpty()) {
                out.append(" · <span class=\"pos\">").append(escape(pos)).append("</span>");
            }
            if ("arc".equals(head.getAttribute("xml:lang"))) {
                out.append(" · <span class=\"pos\">Aramaic</span>");
            }
            out.append("</p>");
        }
        section(entry, "source", "Origin", out);
        section(entry, "meaning", "Meaning", out);
        String usage = section(entry, "usage", "In the KJV", out);
        if (usage.contains("×") || usage.contains("+")) {
            out.append("<p class=\"def-note\">In the KJV list, × marks a rendering that comes from a Hebrew idiom, "
                    + "and + one where this word is translated together with other words.</p>");
        }
        return out.append("</div>").toString();
    }

    private static String section(Element entry, String tag, String label, StringBuilder out) {
        Element e = firstChild(entry, tag);
        if (e == null) {
            return "";
        }
        StringBuilder body = new StringBuilder();
        strongNode(e, body);
        String html = body.toString().trim().replaceAll("\\s+", " ");
        if (!html.isEmpty()) {
            out.append("<p><span class=\"def-label\">").append(label).append("</span> ").append(html).append("</p>");
        }
        return html;
    }

    private static void strongNode(Node n, StringBuilder out) {
        for (Node c = n.getFirstChild(); c != null; c = c.getNextSibling()) {
            if (c.getNodeType() == Node.TEXT_NODE) {
                out.append(text(c.getTextContent()));
            } else if (c instanceof Element e) {
                switch (e.getTagName()) {
                    case "def" -> {
                        out.append("<b>");
                        strongNode(e, out);
                        out.append("</b>");
                    }
                    case "w" -> {
                        String src = e.getAttribute("src");
                        if (src.matches("H\\d{1,4}")) {
                            String number = "H" + Integer.parseInt(src.substring(1)); // H433
                            out.append("<a href=\"/strongs/").append(number).append("\">").append(number).append("</a>");
                        } else {
                            out.append("<span class=\"heb\" lang=\"he\">").append(escape(e.getTextContent().trim()))
                                    .append("</span>");
                            if (!e.getAttribute("xlit").isEmpty()) {
                                out.append(" <span class=\"translit\">").append(escape(e.getAttribute("xlit")))
                                        .append("</span>");
                            }
                        }
                    }
                    case "note" -> {
                    }
                    default -> strongNode(e, out);
                }
            }
        }
    }

    private static Element firstChild(Element parent, String tag) {
        for (Node c = parent.getFirstChild(); c != null; c = c.getNextSibling()) {
            if (c instanceof Element e && e.getTagName().equals(tag)) {
                return e;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- text

    private static String text(String s) {
        return escape(s.replaceAll("\\s+", " "));
    }

    static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
