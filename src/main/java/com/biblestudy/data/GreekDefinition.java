package com.biblestudy.data;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lays out a Greek lexicon entry (TBESG: Abbott-Smith's NT lexicon, or the Middle Liddell) so it is easy to read.
 *
 * <p>The source text is one run of HTML with {@code <BR />} line breaks and sense numbers written as
 * {@code __1.}, {@code __(a)}, {@code __II.}. This turns it into: a heading line, a "In the LXX" line, one block per
 * numbered sense (indented by level: I. &gt; 1. &gt; (a)), a "Synonyms" box, and the name of the lexicon.
 */
final class GreekDefinition {

    private GreekDefinition() {
    }

    private static final Pattern BREAK = Pattern.compile("(?i)<br\\s*/?>|<lb\\s*/?>");
    private static final Pattern SOURCE = Pattern.compile("\\s*\\((AS|ML)\\)\\s*$");
    private static final Pattern LXX = Pattern.compile("\\[\\s*in LXX\\s*(.*?)\\s*;?\\s*]", Pattern.DOTALL);
    private static final Pattern SYNONYMS = Pattern.compile("<re>(.*?)</re>", Pattern.DOTALL);
    private static final Pattern SYN_LABEL = Pattern.compile("^\\s*(?:<i>\\s*)?SYN\\.?\\s*(?:</i>)?\\s*:?\\s*");
    /** Tags with no meaning for display; their text is kept. */
    private static final Pattern PLAIN_TAGS = Pattern.compile("</?(?:author|date|note|greek|corr|def)>");

    /** A sense number: "I.", "2.", "α.", "(a)", "(ii)", "(3)", "(β)". */
    private static final String MARK =
            "(?:[IVX]{1,4}\\.|\\d{1,2}\\.|[α-ω]\\.|\\((?:[a-z]|[ivx]{2,4}|\\d{1,2}|[α-ω])\\))";
    private static final Pattern MARK_BEFORE = Pattern.compile("\\s*__(?=\\s*" + MARK + ")");
    private static final Pattern SENSE = Pattern.compile("^\\s*(?:__)?\\s*(" + MARK + ")\\s*(.*)$", Pattern.DOTALL);

    /** Kinds of sense number, from the outermost level in. */
    private enum Kind { ROMAN, NUMBER, GREEK, LETTER, INNER }

    private record Sense(Kind kind, String mark, String text) {
    }

    static String format(String html) {
        if (html == null || html.isBlank()) {
            return html;
        }
        String text = PLAIN_TAGS.matcher(html).replaceAll("").trim();

        String source = null;
        Matcher src = SOURCE.matcher(text);
        if (src.find()) {
            source = src.group(1);
            text = text.substring(0, src.start());
        }

        List<String> synonyms = new ArrayList<>();
        Matcher syn = SYNONYMS.matcher(text);
        StringBuilder rest = new StringBuilder();
        while (syn.find()) {
            synonyms.add(SYN_LABEL.matcher(syn.group(1)).replaceFirst("").trim());
            syn.appendReplacement(rest, "");
        }
        syn.appendTail(rest);
        text = rest.toString();

        String lxx = null;
        Matcher l = LXX.matcher(text);
        if (l.find()) {
            lxx = l.group(1).trim();
            text = text.substring(0, l.start()) + text.substring(l.end());
        }

        // One line per sense: start a new line before every "__1." that isn't already on its own line.
        text = MARK_BEFORE.matcher(text).replaceAll("<br>__");
        List<String> intro = new ArrayList<>();
        List<Object> body = new ArrayList<>(); // Sense or String (a paragraph continuing the sense before it)
        for (String line : BREAK.split(text)) {
            String s = line.replaceFirst("^\\s*__", "").trim();
            if (s.isEmpty() || s.equals(",") || s.equals(";")) {
                continue;
            }
            Matcher m = SENSE.matcher(line);
            if (m.matches() && !m.group(2).isBlank()) {
                body.add(new Sense(kind(m.group(1)), m.group(1), m.group(2).trim()));
            } else if (body.isEmpty()) {
                intro.add(s);
            } else {
                body.add(s);
            }
        }

        List<Kind> levels = body.stream().filter(o -> o instanceof Sense).map(o -> ((Sense) o).kind())
                .distinct().sorted().toList();

        StringBuilder out = new StringBuilder("<div class=\"greek-def\">");
        for (int i = 0; i < intro.size(); i++) {
            out.append(i == 0 ? "<p class=\"def-head\">" : "<p class=\"def-intro\">").append(intro.get(i)).append("</p>");
        }
        if (lxx != null && !lxx.isEmpty()) {
            out.append("<p class=\"def-lxx\"><span class=\"def-label\">In the LXX</span> ").append(lxx).append("</p>");
        }
        int level = 0;
        for (Object o : body) {
            if (o instanceof Sense sense) {
                level = levels.indexOf(sense.kind());
                out.append("<div class=\"def-sense level-").append(level).append("\">")
                        .append("<span class=\"sense-n\">").append(sense.mark()).append("</span>")
                        .append("<div class=\"sense-text\">").append(sense.text()).append("</div></div>");
            } else {
                out.append("<div class=\"def-sense level-").append(level).append(" more\">")
                        .append("<div class=\"sense-text\">").append(o).append("</div></div>");
            }
        }
        for (String s : synonyms) {
            out.append("<div class=\"def-syn\"><span class=\"def-label\">Synonyms</span> ").append(s).append("</div>");
        }
        if (source != null) {
            out.append("<p class=\"def-source\">").append(source.equals("AS")
                    ? "Abbott-Smith, <i>A Manual Greek Lexicon of the New Testament</i> (1922)"
                    : "Liddell &amp; Scott, <i>An Intermediate Greek-English Lexicon</i> (1889)").append("</p>");
        }
        return out.append("</div>").toString();
    }

    private static Kind kind(String mark) {
        if (mark.startsWith("(")) {
            char c = mark.charAt(1);
            return c >= 'a' && c <= 'z' && mark.length() == 3 ? Kind.LETTER : Kind.INNER;
        }
        char c = mark.charAt(0);
        if (Character.isDigit(c)) {
            return Kind.NUMBER;
        }
        if (c >= 'α' && c <= 'ω') {
            return Kind.GREEK;
        }
        return Kind.ROMAN;
    }
}
