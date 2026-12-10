package com.biblestudy.repo;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bolds, in a verse's English, the words that translate one Hebrew or Greek word.
 *
 * <p>For the Bible text (BSB) the verse's {@code tags} say exactly which words translate which Strong's number
 * (from the BSB's own translation tables). Where they don't cover the word (the LXX English, or a Hebrew prefix
 * like "in" or "and", which the tables leave inside the main word), the English is matched to the word's glosses
 * instead: "loved" for the gloss "love".
 */
public final class EnglishHighlight {

    private EnglishHighlight() {
    }

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+(?:['’][\\p{L}]+)*");
    /** Words in glosses that are not themselves the meaning: grammar notes and small helper words. */
    private static final Set<String> SKIP = Set.of("obj", "the", "a", "an", "of", "to", "be", "is", "was", "will",
            "s", "his", "her", "my", "your", "their", "our", "its", "him", "them", "it", "he", "she", "they",
            "i", "me", "we", "us", "you", "not", "with", "and", "or", "who", "which", "that", "this");

    /** The verse text as HTML, with the translation of {@code strongs} in {@code <b>}; null if no text. */
    public static String html(String text, String tags, String strongs, String glosses) {
        if (text == null) {
            return null;
        }
        List<int[]> spans = fromTags(tags, strongs);
        if (spans.isEmpty()) {
            spans = fromGlosses(text, glosses);
        }
        StringBuilder out = new StringBuilder();
        int at = 0;
        for (int[] s : spans) {
            if (s[0] < at || s[1] > text.length()) {
                continue;
            }
            out.append(escape(text.substring(at, s[0]))).append("<b>").append(escape(text.substring(s[0], s[1])))
                    .append("</b>");
            at = s[1];
        }
        return out.append(escape(text.substring(at))).toString();
    }

    /**
     * The verse text as HTML with the translation of each of several words marked, for the word search: word
     * {@code i} of {@code terms} in {@code <b class="term term-i">}, so each has its own colour. {@code glosses}
     * holds, for each word that is in the verse, its glosses there (for verses the tags don't cover). Null if no text.
     */
    public static String htmlTerms(String text, String tags, List<String> terms, java.util.Map<String, String> glosses) {
        if (text == null) {
            return null;
        }
        List<int[]> spans = new ArrayList<>();
        for (int i = 0; i < terms.size(); i++) {
            String term = terms.get(i);
            List<int[]> found = fromTags(tags, term);
            if (found.isEmpty() && glosses.containsKey(term)) {
                found = fromGlosses(text, glosses.get(term));
            }
            for (int[] s : found) {
                spans.add(new int[]{s[0], s[1], i});
            }
        }
        spans.sort((a, b) -> a[0] != b[0] ? a[0] - b[0] : a[2] - b[2]);
        StringBuilder out = new StringBuilder();
        int at = 0;
        for (int[] s : spans) {
            if (s[0] < at || s[1] > text.length()) {
                continue;
            }
            out.append(escape(text.substring(at, s[0]))).append("<b class=\"term term-").append(s[2]).append("\">")
                    .append(escape(text.substring(s[0], s[1]))).append("</b>");
            at = s[1];
        }
        return out.append(escape(text.substring(at))).toString();
    }

    /** "0,16,H7225;17,20,H0430" to the ranges tagged with {@code strongs}. */
    static List<int[]> fromTags(String tags, String strongs) {
        List<int[]> out = new ArrayList<>();
        if (tags == null || tags.isEmpty()) {
            return out;
        }
        for (String t : tags.split(";")) {
            String[] p = t.split(",");
            if (p.length == 3 && p[2].equals(strongs)) {
                out.add(new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1])});
            }
        }
        out.sort((a, b) -> a[0] - b[0]);
        return out;
    }

    /** Words of the verse that match a word of the glosses ("love" matches "loved", "loving"). */
    static List<int[]> fromGlosses(String text, String glosses) {
        List<int[]> out = new ArrayList<>();
        if (glosses == null || glosses.isBlank()) {
            return out;
        }
        Set<String> all = new LinkedHashSet<>();
        Matcher g = WORD.matcher(glosses.toLowerCase(Locale.ROOT));
        while (g.find()) {
            all.add(g.group());
        }
        Set<String> keys = new LinkedHashSet<>();
        for (String w : all) {
            if (!SKIP.contains(w)) {
                keys.add(w);
            }
        }
        if (keys.isEmpty()) {
            keys = all; // the gloss is itself a small word, e.g. "and" for a Hebrew prefix
        }
        Matcher m = WORD.matcher(text);
        while (m.find()) {
            String word = m.group().toLowerCase(Locale.ROOT);
            for (String k : keys) {
                if (matches(word, k)) {
                    out.add(new int[]{m.start(), m.end()});
                    break;
                }
            }
        }
        return out;
    }

    /** Same word, or (for longer words) the same stem with a short ending: love / loved, glory / glorified. */
    private static boolean matches(String word, String gloss) {
        if (word.equals(gloss)) {
            return true;
        }
        if (gloss.length() < 4) {
            return false;
        }
        String stem = gloss;
        if (stem.endsWith("e") || (stem.endsWith("y") && stem.length() >= 5)) {
            stem = stem.substring(0, stem.length() - 1);
        }
        return word.startsWith(stem) && word.length() <= stem.length() + 5;
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
