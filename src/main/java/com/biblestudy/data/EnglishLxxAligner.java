package com.biblestudy.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Puts the wording of one English LXX translation into the verse divisions of another.
 *
 * <p>LXX2012 (Brenton with modern spelling and wording) numbers many verses the way English Bibles do: Psalm
 * titles are merged into verse 1, Genesis 31:55 is the LXX's 32:1, Malachi 4 is the LXX's 3:19-24. Brenton's
 * 1851 edition keeps the LXX numbering that the Greek text uses. The two share almost all their words, so the
 * modern text is matched to the 1851 text word by word and cut at the 1851 verse boundaries.
 *
 * <p>First, verses that clearly correspond one-to-one (similar words, similar length) are paired, in order.
 * Between two such pairs, the remaining verses are lined up word by word (longest common subsequence) and each
 * modern word goes to the 1851 verse of the nearest matched word before it.
 */
final class EnglishLxxAligner {

    private EnglishLxxAligner() {
    }

    record Verse(String key, String text) {
    }

    private static final Pattern WORD = Pattern.compile("[A-Za-z0-9]+(?:'[A-Za-z]+)?");
    private static final int WINDOW = 60;
    private static final double ANCHOR_SIMILARITY = 0.75;
    private static final long MAX_CELLS = 6_000_000;

    /** A word of a verse: its normalized form and where it starts in the verse text. */
    private record Token(String word, int start) {
    }

    /**
     * Lines up one book. Returns, for each key of {@code target} (the verse divisions wanted), the
     * {@code source} wording that belongs to it; verses with no matching wording are left out.
     */
    static Map<String, String> align(List<Verse> target, List<Verse> source) {
        List<List<Token>> t = target.stream().map(v -> tokens(v.text())).toList();
        List<List<Token>> s = source.stream().map(v -> tokens(v.text())).toList();

        // 1. One-to-one pairs, found in order within a window ahead of the last pair.
        List<int[]> anchors = new ArrayList<>();
        anchors.add(new int[]{-1, -1});
        int next = 0;
        for (int i = 0; i < t.size() && next < s.size(); i++) {
            int best = -1;
            double bestScore = ANCHOR_SIMILARITY;
            for (int j = next; j < Math.min(s.size(), next + WINDOW); j++) {
                double score = similarity(t.get(i), s.get(j));
                if (score > bestScore) {
                    bestScore = score;
                    best = j;
                }
            }
            if (best >= 0) {
                anchors.add(new int[]{i, best});
                next = best + 1;
            }
        }
        anchors.add(new int[]{t.size(), s.size()});

        // 2. Assign words: anchored verses whole, the verses between anchors word by word.
        Map<Integer, List<String>> pieces = new HashMap<>();
        for (int a = 0; a + 1 < anchors.size(); a++) {
            int[] from = anchors.get(a);
            int[] to = anchors.get(a + 1);
            if (from[0] >= 0 && from[0] < t.size()) {
                pieces.computeIfAbsent(from[0], k -> new ArrayList<>()).add(source.get(from[1]).text().trim());
            }
            alignGap(from[0] + 1, to[0], from[1] + 1, to[1], t, s, source, pieces);
        }

        // 3. Keep a result only if it reads like the verse it replaces: most words in common, in order.
        //    Repetitive passages (e.g. the offering lists of Numbers 28-29) can otherwise be cut in the wrong place.
        Map<String, String> out = new LinkedHashMap<>();
        for (int i = 0; i < target.size(); i++) {
            List<String> p = pieces.get(i);
            if (p != null) {
                String text = String.join(" ", p).replaceAll("\\s+", " ").trim();
                if (!text.isEmpty() && sameVerse(t.get(i), tokens(text))) {
                    out.put(target.get(i).key(), text);
                }
            }
        }
        return out;
    }

    /** True if the two word lists share at least {@link #KEEP_SIMILARITY} of their words in order. */
    static boolean sameVerse(List<Token> a, List<Token> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return false;
        }
        int[] match = LxxAlignment.match(a.stream().map(Token::word).toList(), b.stream().map(Token::word).toList());
        long common = java.util.Arrays.stream(match).filter(m -> m >= 0).count();
        return 2.0 * common / (a.size() + b.size()) >= KEEP_SIMILARITY;
    }

    private static final double KEEP_SIMILARITY = 0.6;

    /** Target verses [t0, t1) and source verses [s0, s1), between two anchors. */
    private static void alignGap(int t0, int t1, int s0, int s1, List<List<Token>> t, List<List<Token>> s,
                                 List<Verse> source, Map<Integer, List<String>> pieces) {
        if (t0 >= t1 || s0 >= s1) {
            return;
        }
        List<String> a = new ArrayList<>();
        List<Integer> aVerse = new ArrayList<>();
        for (int i = t0; i < t1; i++) {
            for (Token tok : t.get(i)) {
                a.add(tok.word());
                aVerse.add(i);
            }
        }
        List<String> b = new ArrayList<>();
        List<int[]> bWhere = new ArrayList<>(); // source verse, token index
        for (int j = s0; j < s1; j++) {
            for (int k = 0; k < s.get(j).size(); k++) {
                b.add(s.get(j).get(k).word());
                bWhere.add(new int[]{j, k});
            }
        }
        if ((long) a.size() * b.size() > MAX_CELLS || a.isEmpty() || b.isEmpty()) {
            return; // too far apart to line up word by word: keep the old wording there
        }
        int[] match = LxxAlignment.match(b, a); // for each source word, the target word it matches
        int[] owner = new int[b.size()];
        int last = -1;
        for (int k = 0; k < b.size(); k++) {
            if (match[k] >= 0) {
                last = aVerse.get(match[k]);
            }
            owner[k] = last;
        }
        int firstMatched = -1;
        for (int k = 0; k < b.size() && firstMatched < 0; k++) {
            if (match[k] >= 0) {
                firstMatched = aVerse.get(match[k]);
            }
        }
        if (firstMatched < 0) {
            return; // nothing in common
        }
        for (int k = 0; k < b.size() && owner[k] < 0; k++) {
            owner[k] = firstMatched;
        }

        // Cut each source verse where the owning target verse changes.
        int k = 0;
        for (int j = s0; j < s1; j++) {
            String text = source.get(j).text();
            List<Token> toks = s.get(j);
            int runStart = 0;
            int runOwner = toks.isEmpty() ? -1 : owner[k];
            for (int w = 0; w < toks.size(); w++, k++) {
                if (owner[k] != runOwner) {
                    add(pieces, runOwner, text.substring(runStart, toks.get(w).start()));
                    runStart = toks.get(w).start();
                    runOwner = owner[k];
                }
            }
            if (runOwner >= 0) {
                add(pieces, runOwner, text.substring(runStart));
            }
        }
    }

    private static void add(Map<Integer, List<String>> pieces, int verse, String text) {
        if (verse >= 0 && !text.isBlank()) {
            pieces.computeIfAbsent(verse, v -> new ArrayList<>()).add(text.trim());
        }
    }

    private static List<Token> tokens(String text) {
        List<Token> out = new ArrayList<>();
        Matcher m = WORD.matcher(text);
        while (m.find()) {
            out.add(new Token(m.group().toLowerCase(), m.start()));
        }
        return out;
    }

    /** Shared words (Dice score over word counts), 0 when the lengths are too different to be the same verse. */
    private static double similarity(List<Token> a, List<Token> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        double ratio = (double) a.size() / b.size();
        if (ratio < 0.8 || ratio > 1.25) {
            return 0;
        }
        Map<String, Integer> counts = new HashMap<>();
        for (Token t : a) {
            counts.merge(t.word(), 1, Integer::sum);
        }
        int shared = 0;
        for (Token t : b) {
            Integer c = counts.get(t.word());
            if (c != null && c > 0) {
                shared++;
                counts.put(t.word(), c - 1);
            }
        }
        return 2.0 * shared / (a.size() + b.size());
    }
}
