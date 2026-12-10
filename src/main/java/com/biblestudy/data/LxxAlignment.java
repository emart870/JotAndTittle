package com.biblestudy.data;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Helpers for lining up three texts: the Hebrew words (TAHOT), the CATSS Hebrew-Greek parallel text, and the
 * Rahlfs LXX words. The texts are compared letter by letter after reducing each word to bare consonants
 * (Hebrew) or bare letters (Greek), so the different spellings systems (Unicode, Michigan-Claremont, Beta Code)
 * can be matched.
 */
final class LxxAlignment {

    private LxxAlignment() {
    }

    /**
     * A CATSS verse header or Rahlfs verse label: "Gen 1:1", "1/3Kgs 2:46", "Exod 28:29a", or "Obad 1" for a
     * one-chapter book. Groups: 1 book, 2 chapter (or the verse, when group 3 is absent), 3 verse.
     */
    static final Pattern HEADER = Pattern.compile("^(\\S+) (\\d+)(?::(\\d+[a-z]?))?\\s*$");

    /** A parsed {@link #HEADER}; a one-chapter book's "Obad 3" is chapter 1, verse "3". */
    record VerseLabel(String book, int chapter, String verse) {
        static VerseLabel parse(String text) {
            Matcher m = HEADER.matcher(text.strip());
            if (!m.matches()) {
                return null;
            }
            return m.group(3) == null
                    ? new VerseLabel(m.group(1), 1, m.group(2))
                    : new VerseLabel(m.group(1), Integer.parseInt(m.group(2)), m.group(3));
        }

        /** The verse number without a letter suffix: "29a" is 29. */
        int verseNumber() {
            return Integer.parseInt(verse.replaceAll("\\D", ""));
        }
    }

    /** The LXX verse when it differs from the Hebrew: "[38.31]" (chapter and verse) or "[5]" / "[5a]" (verse). */
    private static final Pattern BRACKET = Pattern.compile("\\[(?:(\\d+)\\.)?(\\d+[a-z]?)]");
    private static final Pattern NOTES = Pattern.compile("\\{[^}]*}|<[^>]*>|\\[[^]]*]");
    private static final Pattern RETROVERSION = Pattern.compile("\\s=|^=");

    // ---------------------------------------------------------------- normalizing words

    private static final String HEBREW_LETTERS = "אבגדהוזחטיכךלמםנןסעפףצץקרשת";
    private static final String HEBREW_CODES = ")BGDHWZX+YKKLMMNNS(PPCCQR$T";
    private static final String MC_CONSONANTS = ")BGDHWZX+YKLMNS(PCQR$T";

    /** Hebrew Unicode to Michigan-Claremont consonants: "בְּרֵאשִׁ֖ית" becomes "BR)$YT". Vowels and accents are dropped. */
    static String hebrewConsonants(String unicode) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < unicode.length(); i++) {
            int k = HEBREW_LETTERS.indexOf(unicode.charAt(i));
            if (k >= 0) {
                out.append(HEBREW_CODES.charAt(k));
            }
        }
        return out.toString();
    }

    /** CATSS Michigan-Claremont Hebrew to bare consonants: "B/R)$YT" becomes "BR)$YT"; sin and shin are both "$". */
    static String hebrewFromCatss(String mc) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < mc.length(); i++) {
            char c = mc.charAt(i);
            if (c == '&' || c == '#') {
                c = '$';
            }
            if (MC_CONSONANTS.indexOf(c) >= 0) {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static final String GREEK_LETTERS = "αβγδεζηθικλμνξοπρσςτυφχψω";
    private static final String GREEK_CODES = "ABGDEZHQIKLMNCOPRSSTUFXYW";

    /** Greek Unicode to bare Beta Code letters: "ἀρχῇ" becomes "ARXH". */
    static String greekLetters(String unicode) {
        String plain = Normalizer.normalize(unicode.toLowerCase(), Normalizer.Form.NFD);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < plain.length(); i++) {
            int k = GREEK_LETTERS.indexOf(plain.charAt(i));
            if (k >= 0) {
                out.append(GREEK_CODES.charAt(k));
            }
        }
        return out.toString();
    }

    /** CATSS Beta Code to bare letters: "A)RXH=|" becomes "ARXH". */
    static String greekFromBeta(String beta) {
        StringBuilder out = new StringBuilder();
        for (char c : beta.toUpperCase().toCharArray()) {
            if (c == 'J') {
                c = 'S'; // final sigma
            }
            if (c >= 'A' && c <= 'Z' && c != 'V') {
                out.append(c);
            }
        }
        return out.toString();
    }

    // ---------------------------------------------------------------- CATSS lines

    /**
     * One line of the CATSS parallel text: some Hebrew words (as normalized consonants) and the Greek words that
     * translate them. {@code lxxChapter} is 0 when the LXX chapter is the same as the Hebrew one.
     */
    record Unit(int lxxChapter, String lxxVerse, List<String> hebrew, List<String> greek) {
    }

    /**
     * Reads a line such as "B/R)$YT\tE)N A)RXH=|" or "HNH\tI)DOU\ [38.31]". The Hebrew column stops at a
     * retroversion (text from " =" on, the Hebrew the translator seems to have read). Notes in braces, angle and
     * square brackets are dropped. Hebrew tokens starting "--" (no Hebrew here) or a single "*" (Ketiv, written
     * but not read) are skipped; "**" (Qere, read) is kept. Returns null for a blank line.
     */
    static Unit parseLine(String line) {
        if (line.isBlank()) {
            return null;
        }
        String[] parts = line.split("\t");
        String heb = parts[0];
        String grk = parts.length > 1 ? parts[parts.length - 1] : "";

        int lxxChapter = 0;
        String lxxVerse = null;
        Matcher br = BRACKET.matcher(grk);
        if (!br.find()) {
            br = BRACKET.matcher(heb);
            br = br.find() ? br : null;
        }
        if (br != null) {
            lxxChapter = br.group(1) != null ? Integer.parseInt(br.group(1)) : 0;
            lxxVerse = br.group(2);
        }

        List<String> hebrew = new ArrayList<>();
        String hebA = NOTES.matcher(RETROVERSION.split(heb, 2)[0]).replaceAll(" ");
        for (String token : hebA.trim().split("\\s+")) {
            if (token.isEmpty() || token.startsWith("--") || token.equals("~") || token.equals("''")) {
                continue;
            }
            if (token.startsWith("*") && !token.startsWith("**")) {
                continue;
            }
            for (String t : token.split("-")) { // words joined by maqqef are separate words in TAHOT
                String n = hebrewFromCatss(t);
                if (!n.isEmpty()) {
                    hebrew.add(n);
                }
            }
        }

        List<String> greek = new ArrayList<>();
        for (String t : NOTES.matcher(grk).replaceAll(" ").trim().split("\\s+")) {
            if (t.startsWith("---")) {
                continue;
            }
            String n = greekFromBeta(t);
            if (!n.isEmpty()) {
                greek.add(n);
            }
        }
        return new Unit(lxxChapter, lxxVerse, hebrew, greek);
    }

    // ---------------------------------------------------------------- matching sequences

    /**
     * Lines up two word lists by their longest common subsequence. Returns, for each word of {@code a}, the index
     * of the equal word in {@code b} it was paired with, or -1.
     */
    static int[] match(List<String> a, List<String> b) {
        int n = a.size();
        int m = b.size();
        int[] result = new int[n];
        Arrays.fill(result, -1);
        if (n == 0 || m == 0) {
            return result;
        }
        int[][] len = new int[n + 1][m + 1]; // len[i][j]: LCS of a[i..] and b[j..]
        for (int i = n - 1; i >= 0; i--) {
            for (int j = m - 1; j >= 0; j--) {
                len[i][j] = a.get(i).equals(b.get(j)) ? len[i + 1][j + 1] + 1 : Math.max(len[i + 1][j], len[i][j + 1]);
            }
        }
        int i = 0;
        int j = 0;
        while (i < n && j < m) {
            if (a.get(i).equals(b.get(j))) {
                result[i++] = j++;
            } else if (len[i + 1][j] >= len[i][j + 1]) {
                i++;
            } else {
                j++;
            }
        }
        return result;
    }
}
