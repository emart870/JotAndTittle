package com.biblestudy.data;

import com.biblestudy.model.GrammarCode;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads STEPBible's TEHMC / TEGMC files, which explain each grammar code in plain English.
 * Each entry looks like this (tab-separated, blank line between entries):
 * <pre>
 * V-AAI-3S  Function=Verb; Tense=Aorist; Voice=Active; Mood=Indicative; Person=3rd; Number=Singular
 *           Verb Aorist Active Indicative 3rd Singular
 *           an ACTION that happened - by a person or thing being discussed
 *           "_he/she/it taught _"
 * </pre>
 */
public final class GrammarCodeParser {

    /** Full codes as used in the text: no spaces, and no ":" (that marks the lexicon's brief codes). */
    private static final Pattern CODE = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9-]*$");
    private static final Pattern UNDERLINED = Pattern.compile("_([^_]+?)\\s*_");
    private static final Pattern SHOUTED = Pattern.compile("\\b[A-Z]{2,}(?:\\s+[A-Z]{2,})*\\b");
    private static final Pattern PARENTHESES = Pattern.compile("\\s*\\([^)]*\\)");

    private GrammarCodeParser() {
    }

    public static Map<String, GrammarCode> parse(BufferedReader in) throws IOException {
        Map<String, GrammarCode> codes = new LinkedHashMap<>();
        String code = null;
        String parsing = null;
        List<String> lines = new ArrayList<>();
        String line;
        while ((line = in.readLine()) != null) {
            String[] c = line.split("\t", -1);
            String first = c[0].trim();
            String second = c.length > 1 ? c[1].trim() : "";
            boolean startsEntry = !first.isEmpty() && CODE.matcher(first).matches() && second.contains("=");
            if (startsEntry || line.isBlank() || !first.isEmpty()) {
                if (code != null) {
                    codes.putIfAbsent(code, build(code, parsing, lines));
                }
                code = startsEntry ? first : null;
                parsing = startsEntry ? second : null;
                lines.clear();
            } else if (code != null && !second.isEmpty()) {
                lines.add(second);
            }
        }
        if (code != null) {
            codes.putIfAbsent(code, build(code, parsing, lines));
        }
        return codes;
    }

    private static GrammarCode build(String code, String parsing, List<String> lines) {
        String phrase = null;
        String meaning = null;
        String example = null;
        for (String text : lines) {
            if (text.startsWith("Example:")) {
                example = text.substring("Example:".length()).trim();
            } else if (phrase == null) {
                phrase = text;
            } else if (text.startsWith("\"") && meaning != null) {
                example = text;
            } else if (meaning == null) {
                meaning = text;
            } else if (example == null) {
                example = text;
            }
        }
        if (phrase == null || phrase.isBlank()) {
            phrase = phraseFromParsing(parsing);
        }
        return new GrammarCode(code, parsing.trim(), cleanPhrase(phrase),
                meaning == null ? null : emphasize(escape(unquote(meaning))),
                example == null ? null : underline(escape(unquote(example))));
    }

    /** "Function=Verb ; Stem=Qal (hence ...); Person=Third" becomes "Verb Qal Third". */
    static String phraseFromParsing(String parsing) {
        StringBuilder out = new StringBuilder();
        for (String part : PARENTHESES.matcher(parsing).replaceAll("").split(";")) {
            int eq = part.indexOf('=');
            if (eq >= 0 && !part.substring(eq + 1).isBlank()) {
                out.append(out.length() == 0 ? "" : " ").append(part.substring(eq + 1).trim());
            }
        }
        return out.toString();
    }

    private static String cleanPhrase(String phrase) {
        return unquote(phrase).replace(" : ", ": ").replaceAll("\\s+", " ").trim();
    }

    private static String unquote(String s) {
        String t = s.trim();
        if (t.length() >= 2 && t.startsWith("\"") && t.endsWith("\"") && t.indexOf('"', 1) == t.length() - 1) {
            t = t.substring(1, t.length() - 1).trim();
        }
        return t;
    }

    /** The files mark key words in capitals ("an ACTION that happened"): show them as bold lower case. */
    private static String emphasize(String html) {
        Matcher m = SHOUTED.matcher(html);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(out, Matcher.quoteReplacement("<strong>" + m.group().toLowerCase() + "</strong>"));
        }
        m.appendTail(out);
        return out.toString();
    }

    /** Examples mark the word in question with underscores ("a _woman_ giving"): show it in bold. */
    private static String underline(String html) {
        return UNDERLINED.matcher(html).replaceAll("<strong>$1</strong>");
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
