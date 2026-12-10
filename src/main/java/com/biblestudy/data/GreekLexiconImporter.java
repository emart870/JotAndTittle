package com.biblestudy.data;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Adds Strong's Greek Dictionary (James Strong, 1890; public domain), in Ulrik Petersen's XML edition from the Open
 * Scriptures Strong's project, to every Greek Strong's number: where the word comes from, what it means, and every
 * way the KJV translates it, the Greek counterpart of the Strong's Hebrew Dictionary on Hebrew pages. (The main
 * Greek definition, from STEPBible, is already Abbott-Smith's lexicon, or the Middle Liddell for words outside the
 * New Testament.)
 *
 * <p>The XML is turned into HTML here, once, and stored in the {@code greek_lexicon} table.
 */
final class GreekLexiconImporter {

    private static final Logger log = LoggerFactory.getLogger(GreekLexiconImporter.class);

    static final String STRONG = "strong";

    /** The file declares its elements in a DOCTYPE, which the parser refuses (to keep entity tricks out). */
    private static final Pattern DOCTYPE = Pattern.compile("<!DOCTYPE[^\\[>]*(\\[.*?]\\s*)?>", Pattern.DOTALL);

    private final Connection db;
    private final Path file;

    GreekLexiconImporter(Connection db, Path dataDir) {
        this.db = db;
        this.file = dataDir.resolve(SourceFiles.GREEK_STRONG_FILE);
    }

    void run() throws SQLException, IOException {
        try (Statement st = db.createStatement()) {
            st.execute("DROP TABLE IF EXISTS greek_lexicon");
            st.execute("""
                    CREATE TABLE greek_lexicon (
                        strongs TEXT NOT NULL,       -- plain Strong's, e.g. G0026
                        source TEXT NOT NULL,        -- strong
                        html TEXT NOT NULL,
                        sort INTEGER NOT NULL)""");
        }
        if (!Files.exists(file)) {
            log.warn("Strong's Greek Dictionary is missing ({}); skipping it", file);
            return;
        }
        Document doc = parse(Files.readString(file, StandardCharsets.UTF_8));
        int count = 0;
        try (PreparedStatement ps = db.prepareStatement(
                "INSERT INTO greek_lexicon(strongs, source, html, sort) VALUES (?, ?, ?, 0)")) {
            NodeList entries = doc.getElementsByTagName("entry");
            for (int i = 0; i < entries.getLength(); i++) {
                Element e = (Element) entries.item(i);
                String number = e.getAttribute("strongs").replaceFirst("^0+", "");
                if (!number.matches("\\d{1,4}")) {
                    continue;
                }
                ps.setString(1, "G" + "0".repeat(4 - number.length()) + number);
                ps.setString(2, STRONG);
                ps.setString(3, entry(e));
                ps.addBatch();
                count++;
            }
            ps.executeBatch();
        }
        try (Statement st = db.createStatement()) {
            st.execute("CREATE INDEX idx_greek_lexicon ON greek_lexicon(strongs, sort)");
        }
        log.info("Imported Strong's Greek Dictionary for {} Greek numbers", count);
    }

    static Document parse(String xml) throws IOException {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setExpandEntityReferences(false);
            return f.newDocumentBuilder().parse(new InputSource(new StringReader(DOCTYPE.matcher(xml).replaceFirst(""))));
        } catch (ParserConfigurationException | SAXException e) {
            throw new IOException("Couldn't read Strong's Greek Dictionary: " + e.getMessage(), e);
        }
    }

    /** One entry as HTML: the headword line, then Origin, Meaning, In the KJV and See also. */
    static String entry(Element entry) {
        StringBuilder out = new StringBuilder("<div class=\"strong-entry\">");
        Element head = firstChild(entry, "greek");
        Element pron = firstChild(entry, "pronunciation");
        if (head != null) {
            out.append("<p class=\"def-head\"><span class=\"grk\" lang=\"grc\">")
                    .append(HebrewLexiconImporter.escape(head.getAttribute("unicode"))).append("</span>");
            if (!head.getAttribute("translit").isEmpty()) {
                out.append(" <span class=\"translit\">").append(HebrewLexiconImporter.escape(head.getAttribute("translit")))
                        .append("</span>");
            }
            if (pron != null && !pron.getAttribute("strongs").isEmpty()) {
                out.append(" <span class=\"pron\" title=\"Pronunciation\">(")
                        .append(HebrewLexiconImporter.escape(pron.getAttribute("strongs"))).append(")</span>");
            }
            out.append("</p>");
        }
        section(entry, "strongs_derivation", "Origin", out);
        section(entry, "strongs_def", "Meaning", out);
        String usage = section(entry, "kjv_def", "In the KJV", out);
        if (usage.contains("X ") || usage.contains("+")) {
            out.append("<p class=\"def-note\">In the KJV list, X marks a rendering that comes from a Greek idiom, "
                    + "and + one where this word is translated together with other words.</p>");
        }
        // A few entries go on after the KJV list (G1, alpha: "Often used ... in the sense of privation").
        StringBuilder more = new StringBuilder();
        boolean afterKjv = false;
        for (Node c = entry.getFirstChild(); c != null; c = c.getNextSibling()) {
            if (c instanceof Element e && e.getTagName().equals("kjv_def")) {
                afterKjv = true;
            } else if (afterKjv && !(c instanceof Element e2 && e2.getTagName().equals("see"))) {
                child(c, more);
            }
        }
        String extra = more.toString().replaceAll("\s+", " ").trim();
        if (!extra.isEmpty()) {
            out.append("<p><span class=\"def-label\">Note</span> ").append(extra).append("</p>");
        }
        Set<String> see = new LinkedHashSet<>();
        for (Node c = entry.getFirstChild(); c != null; c = c.getNextSibling()) {
            if (c instanceof Element e && e.getTagName().equals("see")) {
                String link = link(e);
                if (link != null) {
                    see.add(link);
                }
            }
        }
        if (!see.isEmpty()) {
            out.append("<p><span class=\"def-label\">See also</span> ").append(String.join(", ", see)).append("</p>");
        }
        return out.append("</div>").toString();
    }

    private static String section(Element entry, String tag, String label, StringBuilder out) {
        Element e = firstChild(entry, tag);
        if (e == null) {
            return "";
        }
        StringBuilder body = new StringBuilder();
        node(e, body);
        String text = tag.equals("strongs_def") ? generally(body.toString()) : body.toString();
        String html = text.replaceAll("\\s+", " ").trim()
                .replaceFirst("^:?\\s*--\\s*", "")  // the KJV list starts ":--"
                .replaceFirst("\\s+([;,.])$", "$1");
        if (!html.isEmpty() && !html.matches("[;,.:]")) {
            out.append("<p><span class=\"def-label\">").append(label).append("</span> ").append(html).append("</p>");
        }
        return html;
    }

    private static final Pattern GENITIVE = Pattern.compile("(?<!with the )(?<!with )genitive\\s+case");

    /**
     * In this XML edition, Strong's abbreviation "gen." (generally) was expanded to "genitive case" throughout the
     * definitions: "a judge (genitive case or specially)", "law ..., genitive case (regulation)". Put "generally"
     * back, keeping the real grammar ("with the genitive case", said of prepositions).
     */
    static String generally(String def) {
        String s = def.replaceAll("in\\s+genitive\\s+case\\)", "in general)")
                .replaceAll("special or genitive\\s+case", "special or general");
        return GENITIVE.matcher(s).replaceAll("generally");
    }

    private static void node(Node n, StringBuilder out) {
        for (Node c = n.getFirstChild(); c != null; c = c.getNextSibling()) {
            child(c, out);
        }
    }

    private static void child(Node c, StringBuilder out) {
        if (c.getNodeType() == Node.TEXT_NODE) {
            out.append(HebrewLexiconImporter.escape(c.getTextContent()));
        } else if (c instanceof Element e) {
            switch (e.getTagName()) {
                case "greek" -> {
                    out.append("<span class=\"grk\" lang=\"grc\">")
                            .append(HebrewLexiconImporter.escape(e.getAttribute("unicode"))).append("</span>");
                    if (!e.getAttribute("translit").isEmpty()) {
                        out.append(" <span class=\"translit\">")
                                .append(HebrewLexiconImporter.escape(e.getAttribute("translit"))).append("</span>");
                    }
                }
                case "strongsref" -> {
                    String link = link(e);
                    if (link != null) {
                        out.append(link);
                    }
                }
                case "latin" -> {
                    out.append("<i>");
                    node(e, out);
                    out.append("</i>");
                }
                case "pronunciation" -> {
                }
                default -> node(e, out);
            }
        }
    }

    /** A link to another Strong's number, Greek or Hebrew ({@code <strongsref language="HEBREW" strongs="8451"/>}). */
    private static String link(Element e) {
        String number = e.getAttribute("strongs").replaceFirst("^0+", "");
        if (!number.matches("\\d{1,4}")) {
            return null;
        }
        String prefix = e.getAttribute("language").equalsIgnoreCase("HEBREW") ? "H" : "G";
        return "<a href=\"/strongs/" + prefix + number + "\">" + prefix + number + "</a>";
    }

    private static Element firstChild(Element parent, String tag) {
        for (Node c = parent.getFirstChild(); c != null; c = c.getNextSibling()) {
            if (c instanceof Element e && e.getTagName().equals(tag)) {
                return e;
            }
        }
        return null;
    }
}
