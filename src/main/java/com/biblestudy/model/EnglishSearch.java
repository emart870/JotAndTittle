package com.biblestudy.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A forgiving search of the English text (the BSB), kept in memory. Every word typed must be in the verse, but a
 * word also finds its other forms ("loved" finds love, loves, loving), an unfinished word finds the words it starts
 * ("jerus" finds Jerusalem), and a misspelt word finds the words spelt most like it ("beleive" finds believe).
 * Small words ("the", "of") are not needed, but a verse that has the words in the order typed comes first. Words in
 * quotes ("living water") must stand together, in that order.
 *
 * <p>Verses are numbered from 0 in the order they were given (Bible order).
 */
public final class EnglishSearch {

    /** A word of the text: letters or digits, with an apostrophe inside ("God's"). Hyphens split ("mother-in-law"). */
    private static final Pattern WORD = Pattern.compile("[A-Za-z0-9]+(?:['’][A-Za-z0-9]+)*");

    /** Small words, which carry no meaning of their own ("and", "the", "of", "he", "said" …). */
    private static final Set<String> SMALL_WORDS = Set.of(
            "a", "an", "the", "and", "or", "but", "nor", "so", "yet", "for", "of", "to", "in", "on", "at", "by",
            "with", "from", "into", "onto", "upon", "over", "under", "about", "against", "among", "through",
            "before", "after", "out", "up", "down", "off", "as", "than", "then", "there", "here", "where", "when",
            "what", "which", "who", "whom", "whose", "why", "how", "that", "this", "these", "those", "it", "its",
            "itself", "he", "him", "his", "himself", "she", "her", "hers", "herself", "they", "them", "their",
            "theirs", "themselves", "we", "us", "our", "ours", "ourselves", "you", "your", "yours", "yourself",
            "yourselves", "i", "me", "my", "mine", "myself", "is", "are", "was", "were", "be", "been", "being",
            "am", "have", "has", "had", "having", "do", "does", "did", "not", "no", "all", "any", "some", "each",
            "every", "also", "very", "will", "shall", "would", "should", "may", "might", "must", "can", "could",
            "let", "now", "if", "because", "until", "while", "even", "just", "only", "too", "again", "both",
            "either", "neither", "own", "same", "such", "other", "another", "more", "most", "much", "many",
            "said", "say", "says", "saying", "thee", "thou", "thy", "thine", "ye", "unto", "o", "oh", "whoever",
            "whatever", "therefore", "however", "since", "though", "although", "away", "around", "toward",
            "towards", "along", "within", "without", "across", "behind", "beside", "between", "beyond", "during",
            "except", "near", "throughout", "till", "like", "indeed", "whether", "yes", "s",
            // "no one", "the one who", "everyone who": stand-ins, not things; and "replied", like "said"
            "one", "ones", "everyone", "anyone", "someone", "nothing", "everything", "anything", "something",
            "replied");

    /** Scores of a word found as typed, as another form of it, as the start of a word, or as a close spelling. */
    static final double EXACT = 1.0, FORM = 0.9, START = 0.6, SPELLING_1 = 0.6, SPELLING_2 = 0.45;

    /** How a word typed was found in the Bible. */
    public enum Kind {
        /** As typed (and its other forms, if any). */
        EXACT,
        /** Not as typed, but other forms of it ("believeth" finds believe). */
        FORMS,
        /** As the start of longer words (an unfinished word). */
        START,
        /** By close spellings (a misspelt word). */
        SPELLING,
        /** Not at all. */
        NONE
    }

    /**
     * One word typed: how it was found, the Bible's words it stands for (the most used first) and whether a verse
     * needs it (small words are optional).
     */
    public static final class Term {
        private final String typed;
        private final Kind kind;
        private final boolean optional;
        private final Map<Integer, Double> scores;   // word id -> how well it matches
        private final List<String> words;

        Term(String typed, Kind kind, boolean optional, Map<Integer, Double> scores, List<String> words) {
            this.typed = typed;
            this.kind = kind;
            this.optional = optional;
            this.scores = scores;
            this.words = words;
        }

        public String typed() { return typed; }
        public Kind kind() { return kind; }
        public boolean optional() { return optional; }
        /** The Bible's words found for it, the most used first. */
        public List<String> words() { return words; }
        /** The words found other than the one typed (for "also loves, loving"). */
        public List<String> others() {
            return words.stream().filter(w -> !w.equalsIgnoreCase(typed)).toList();
        }
    }

    /**
     * What a search found: the words typed, and the verses (numbers as given to the constructor) in the order asked
     * for. {@code partial} is true when no verse has every word, so the verses shown have {@code most} of the
     * {@code needed} words.
     */
    public record Result(String query, List<Term> terms, List<List<Integer>> phrases, List<Integer> verses,
                         boolean partial, int most, int needed, boolean loose) {
        public boolean empty() { return terms.isEmpty(); }
    }

    /** A piece of a verse's text, marked when it is one of the words searched for. */
    public record Piece(String text, boolean marked) {
    }

    private final List<String> texts;
    private final int[][] tokens;        // per verse: its words' ids, in order
    private final int[][] starts, ends;  // per verse: where each word starts and ends in the text
    private final String[] vocab;        // word id -> the word, lower case, without apostrophes
    private final String[] stems;        // word id -> its stem (see stem)
    private final String[] display;      // word id -> as the Bible most often writes it ("Jerusalem", "God")
    private final int[] uses;            // word id -> how many times it occurs
    private final int[][] postings;      // word id -> the verses that have it, in order
    private final Map<String, Integer> ids = new HashMap<>();
    private final Map<String, List<Integer>> byStem = new HashMap<>();

    public EnglishSearch(List<String> verseTexts) {
        this.texts = List.copyOf(verseTexts);
        int n = texts.size();
        tokens = new int[n][];
        starts = new int[n][];
        ends = new int[n][];
        List<String> words = new ArrayList<>();
        List<Map<String, Integer>> spellings = new ArrayList<>();
        List<int[]> counts = new ArrayList<>();
        List<List<Integer>> verseLists = new ArrayList<>();
        for (int v = 0; v < n; v++) {
            String text = texts.get(v);
            Matcher m = WORD.matcher(text);
            int[] t = new int[16], s = new int[16], e = new int[16];
            int k = 0;
            while (m.find()) {
                String word = normalize(m.group());
                Integer id = ids.get(word);
                if (id == null) {
                    id = words.size();
                    ids.put(word, id);
                    words.add(word);
                    spellings.add(new HashMap<>());
                    counts.add(new int[1]);
                    verseLists.add(new ArrayList<>());
                }
                spellings.get(id).merge(m.group().replace('’', '\''), 1, Integer::sum);
                counts.get(id)[0]++;
                List<Integer> vl = verseLists.get(id);
                if (vl.isEmpty() || vl.get(vl.size() - 1) != v) {
                    vl.add(v);
                }
                if (k == t.length) {
                    t = Arrays.copyOf(t, k * 2);
                    s = Arrays.copyOf(s, k * 2);
                    e = Arrays.copyOf(e, k * 2);
                }
                t[k] = id;
                s[k] = m.start();
                e[k] = m.end();
                k++;
            }
            tokens[v] = Arrays.copyOf(t, k);
            starts[v] = Arrays.copyOf(s, k);
            ends[v] = Arrays.copyOf(e, k);
        }
        int size = words.size();
        vocab = words.toArray(new String[0]);
        stems = new String[size];
        display = new String[size];
        uses = new int[size];
        postings = new int[size][];
        for (int i = 0; i < size; i++) {
            stems[i] = stem(vocab[i]);
            byStem.computeIfAbsent(stems[i], x -> new ArrayList<>()).add(i);
            display[i] = spellings.get(i).entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
            uses[i] = counts.get(i)[0];
            postings[i] = verseLists.get(i).stream().mapToInt(Integer::intValue).toArray();
        }
    }

    /** How many verses there are. */
    public int size() {
        return texts.size();
    }

    // ---------------------------------------------------------------- searching

    /** Searches; {@code bibleOrder} lists the verses in Bible order instead of the best first. */
    public Result search(String query, boolean bibleOrder) {
        // Curly quotes count as quotes (“living water”)
        String q = query == null ? "" : query.strip().replace('\u201c', '"').replace('\u201d', '"');
        List<Term> terms = new ArrayList<>();
        List<List<Integer>> phrases = new ArrayList<>();
        // Words in quotes stand together; an unclosed quote runs to the end (as it is being typed)
        Matcher part = Pattern.compile("\"([^\"]*)\"?|([^\"]+)").matcher(q);
        List<String> typed = new ArrayList<>();
        List<Boolean> quoted = new ArrayList<>();
        List<Integer> phraseOf = new ArrayList<>();
        while (part.find()) {
            boolean inQuotes = part.group(1) != null;
            List<Integer> phrase = new ArrayList<>();
            Matcher w = WORD.matcher(inQuotes ? part.group(1) : part.group(2));
            while (w.find()) {
                if (inQuotes) {
                    phrase.add(typed.size());
                }
                typed.add(w.group());
                quoted.add(inQuotes);
            }
            if (phrase.size() > 1) {
                phrases.add(phrase);
            }
        }
        if (typed.isEmpty()) {
            return new Result(q, List.of(), List.of(), List.of(), false, 0, 0, false);
        }
        // Small words are optional, unless they are in quotes or there is nothing else
        boolean allSmall = typed.stream().allMatch(t -> SMALL_WORDS.contains(normalize(t)));
        for (int i = 0; i < typed.size(); i++) {
            boolean small = SMALL_WORDS.contains(normalize(typed.get(i)));
            // Only the last word can be unfinished (it is being typed)
            terms.add(term(typed.get(i), small && !allSmall && !quoted.get(i), i == typed.size() - 1));
        }

        List<Term> needed = terms.stream().filter(t -> !t.optional).toList();
        int[] candidates = null;
        for (Term t : needed) {
            int[] found = versesWith(t);
            candidates = candidates == null ? found : intersect(candidates, found);
        }
        boolean partial = false;
        int most = needed.size();
        if (candidates == null) {
            candidates = new int[0];
        }
        // Words in quotes must stand together
        if (!phrases.isEmpty()) {
            candidates = Arrays.stream(candidates).filter(v -> phrases.stream().allMatch(p -> phraseAt(v, p, terms) >= 0))
                    .toArray();
            if (candidates.length == 0) {
                // No verse has the words word for word: perhaps it was remembered a little differently, so look for
                // the words as if they had no quotes (the verses with them in the order typed come first)
                Result r = search(q.replace("\"", " "), bibleOrder);
                return new Result(q, r.terms(), List.of(), r.verses(), r.partial(), r.most(), r.needed(), true);
            }
        }
        if (candidates.length == 0 && needed.size() > 1 && phrases.isEmpty()) {
            // No verse has them all: show the verses with the most of them
            Map<Integer, Integer> hits = new HashMap<>();
            for (Term t : needed) {
                for (int v : versesWith(t)) {
                    hits.merge(v, 1, Integer::sum);
                }
            }
            most = hits.values().stream().mapToInt(Integer::intValue).max().orElse(0);
            int best = most;
            candidates = best == 0 ? new int[0]
                    : hits.entrySet().stream().filter(e -> e.getValue() == best).mapToInt(Map.Entry::getKey).sorted().toArray();
            partial = true;
        }

        List<Integer> verses = new ArrayList<>(candidates.length);
        for (int v : candidates) {
            verses.add(v);
        }
        if (!bibleOrder) {
            Map<Integer, Double> score = new HashMap<>();
            for (int v : candidates) {
                score.put(v, score(v, terms));
            }
            verses.sort(Comparator.comparingDouble((Integer v) -> -score.get(v)).thenComparingInt(v -> v));
        }
        return new Result(q, terms, phrases, verses, partial, most, needed.size(), false);
    }

    /** The verse's text in pieces, the words searched for marked. */
    public List<Piece> marked(int verse, Result result) {
        String text = texts.get(verse);
        int[] t = tokens[verse];
        List<Piece> pieces = new ArrayList<>();
        int at = 0;
        for (int i = 0; i < t.length; i++) {
            int id = t[i];
            // Small words are not marked (they are everywhere), unless they had to be found
            boolean hit = result.terms().stream().anyMatch(term -> !term.optional && term.scores.containsKey(id));
            if (!hit) {
                continue;
            }
            if (starts[verse][i] > at) {
                pieces.add(new Piece(text.substring(at, starts[verse][i]), false));
            }
            pieces.add(new Piece(text.substring(starts[verse][i], ends[verse][i]), true));
            at = ends[verse][i];
        }
        if (at < text.length()) {
            pieces.add(new Piece(text.substring(at), false));
        }
        return pieces;
    }

    /** A word typed: the Bible's words it stands for, each with how well it matches. */
    private Term term(String typed, boolean optional, boolean last) {
        String word = normalize(typed);
        Map<Integer, Double> scores = new LinkedHashMap<>();
        Integer exact = ids.get(word);
        if (exact != null) {
            scores.put(exact, EXACT);
        }
        // Other forms of the word ("loved": love, loves, loving), but not for very short words ("is" is not "i")
        if (word.length() > 2) {
            for (int id : byStem.getOrDefault(stem(word), List.of())) {
                scores.putIfAbsent(id, FORM);
            }
        }
        Kind kind = exact != null ? Kind.EXACT : scores.isEmpty() ? Kind.NONE : Kind.FORMS;
        // Not a word of the Bible as typed: perhaps an unfinished word (while typing: "wor" is world more often than wore)
        if (exact == null && last && !optional && word.length() >= 3) {
            int before = scores.size();
            for (int id = 0; id < vocab.length; id++) {
                if (vocab[id].startsWith(word)) {
                    scores.putIfAbsent(id, START);
                }
            }
            if (scores.size() > before) {
                kind = Kind.START;
            }
        }
        if (scores.isEmpty() && !optional && word.length() >= 3) {
            // ... or a misspelt one: the words spelt most like it, and their other forms
            int max = word.length() <= 3 ? 1 : word.length() <= 7 ? 2 : 3;
            int best = max + 1;
            List<Integer> closest = new ArrayList<>();
            for (int id = 0; id < vocab.length; id++) {
                String w = vocab[id];
                if (Math.abs(w.length() - word.length()) > Math.min(best, max)) {
                    continue;
                }
                int d = distance(word, w, Math.min(best, max));
                if (d < best) {
                    best = d;
                    closest.clear();
                }
                if (d == best && d <= max) {
                    closest.add(id);
                }
            }
            // Letters left out are the commonest slip: if some of the closest words have every letter typed, in order
            // ("watr" in water, "lovd" in loved), keep only those (not war or LORD)
            List<Integer> fuller = closest.stream().filter(id -> hasInOrder(vocab[id], word)).toList();
            if (!fuller.isEmpty()) {
                closest = fuller;
            }
            // A word of four letters or fewer may be one letter out; longer ones two or three
            if (!closest.isEmpty() && (best == 1 || word.length() > 4)) {
                double s = best == 1 ? SPELLING_1 : SPELLING_2;
                for (int id : closest) {
                    scores.put(id, s);
                    for (int form : byStem.getOrDefault(stems[id], List.of())) {
                        scores.putIfAbsent(form, s * 0.95);
                    }
                }
                kind = Kind.SPELLING;
            }
        }
        List<String> words = scores.keySet().stream().sorted(Comparator.comparingInt((Integer id) -> -uses[id])
                .thenComparing(id -> vocab[id])).map(id -> display[id]).toList();
        return new Term(typed, kind, optional, scores, words);
    }

    /** The verses that have one of the term's words, in order. */
    private int[] versesWith(Term t) {
        if (t.scores.size() == 1) {
            return postings[t.scores.keySet().iterator().next()];
        }
        boolean[] has = new boolean[texts.size()];
        int count = 0;
        for (int id : t.scores.keySet()) {
            for (int v : postings[id]) {
                if (!has[v]) {
                    has[v] = true;
                    count++;
                }
            }
        }
        int[] out = new int[count];
        int k = 0;
        for (int v = 0; v < has.length; v++) {
            if (has[v]) {
                out[k++] = v;
            }
        }
        return out;
    }

    private static int[] intersect(int[] a, int[] b) {
        int[] out = new int[Math.min(a.length, b.length)];
        int i = 0, j = 0, k = 0;
        while (i < a.length && j < b.length) {
            if (a[i] < b[j]) i++;
            else if (a[i] > b[j]) j++;
            else { out[k++] = a[i]; i++; j++; }
        }
        return Arrays.copyOf(out, k);
    }

    /** Where in the verse the words of a phrase stand together, in order (-1 if nowhere). */
    private int phraseAt(int verse, List<Integer> phrase, List<Term> terms) {
        int[] t = tokens[verse];
        outer:
        for (int p = 0; p + phrase.size() <= t.length; p++) {
            for (int i = 0; i < phrase.size(); i++) {
                if (!terms.get(phrase.get(i)).scores.containsKey(t[p + i])) {
                    continue outer;
                }
            }
            return p;
        }
        return -1;
    }

    /**
     * How good a match the verse is: the words found (the better spelt the better), more if they stand together in
     * the order typed, or at least close together; a shorter verse a little more.
     */
    private double score(int verse, List<Term> terms) {
        int[] t = tokens[verse];
        double sum = 0;
        for (int i = 0; i < terms.size(); i++) {
            Term term = terms.get(i);
            double best = 0;
            for (int id : t) {
                Double s = term.scores.get(id);
                if (s != null && s > best) {
                    best = s;
                }
            }
            sum += term.optional ? best * 0.25 : best;
        }
        // Every word typed in a row, in order (small words too)
        if (terms.size() > 1) {
            List<Integer> all = new ArrayList<>();
            for (int i = 0; i < terms.size(); i++) {
                all.add(i);
            }
            if (phraseAt(verse, all, terms) >= 0) {
                sum += 2.0;
            } else {
                // The shortest stretch of the verse that holds every needed word
                List<Term> needed = terms.stream().filter(x -> !x.optional && !x.scores.isEmpty()).toList();
                if (needed.size() > 1) {
                    int span = Integer.MAX_VALUE;
                    int[] last = new int[needed.size()];
                    Arrays.fill(last, -1);
                    for (int p = 0; p < t.length; p++) {
                        for (int i = 0; i < needed.size(); i++) {
                            if (needed.get(i).scores.containsKey(t[p])) {
                                last[i] = p;
                            }
                        }
                        int min = Arrays.stream(last).min().orElse(-1);
                        if (min >= 0) {
                            span = Math.min(span, p - min + 1);
                        }
                    }
                    if (span != Integer.MAX_VALUE) {
                        sum += 1.0 / (1 + span - needed.size());
                    }
                }
            }
        }
        return sum - t.length * 0.002;
    }

    // ---------------------------------------------------------------- words

    /** A word as searched: lower case, without apostrophes ("God's" is "gods"). */
    static String normalize(String word) {
        return word.toLowerCase(Locale.ROOT).replace("'", "").replace("’", "");
    }

    /**
     * A rough stem, so that the forms of a word meet: "loved", "loves", "loving" and "love" are all "lov";
     * "cities" and "city" are "city"; "sinned" and "sin" are "sin".
     */
    static String stem(String word) {
        String w = word;
        if (w.length() > 4 && w.endsWith("ies")) {
            w = w.substring(0, w.length() - 3) + "y";
        } else if (w.length() > 4 && w.endsWith("ied")) {
            w = w.substring(0, w.length() - 3) + "y";
        } else if (w.endsWith("sses")) {
            w = w.substring(0, w.length() - 2);
        } else if (w.length() > 4 && w.matches(".*(ss|x|z|ch|sh)es")) {
            w = w.substring(0, w.length() - 2);
        } else if (w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("us") && !w.endsWith("is")) {
            w = w.substring(0, w.length() - 1);
        } else if (w.length() > 5 && w.endsWith("ing")) {
            w = undouble(w.substring(0, w.length() - 3));
        } else if (w.length() > 4 && w.endsWith("eth")) {
            w = undouble(w.substring(0, w.length() - 3));
        } else if (w.length() > 4 && w.endsWith("ed") && !w.endsWith("eed")) {
            w = undouble(w.substring(0, w.length() - 2));
        }
        if (w.length() > 3 && w.endsWith("e") && !w.endsWith("ee")) {
            w = w.substring(0, w.length() - 1);
        }
        return w;
    }

    /** Whether every letter of {@code part} is in {@code word}, in the same order ("watr" in "water"). */
    static boolean hasInOrder(String word, String part) {
        int i = 0;
        for (int j = 0; j < word.length() && i < part.length(); j++) {
            if (word.charAt(j) == part.charAt(i)) {
                i++;
            }
        }
        return i == part.length();
    }

    /** "sinn" is "sin", "runn" is "run"; but "fall", "pass" and "buzz" keep their double letter. */
    private static String undouble(String w) {
        int n = w.length();
        if (n > 2 && w.charAt(n - 1) == w.charAt(n - 2) && "bdgmnprt".indexOf(w.charAt(n - 1)) >= 0) {
            return w.substring(0, n - 1);
        }
        return w;
    }

    /**
     * How many letters must change to turn one word into the other (a letter added, dropped, changed, or two side by
     * side swapped: "beleive" is one from "believe"). Stops counting past {@code max}.
     */
    static int distance(String a, String b, int max) {
        int n = a.length(), m = b.length();
        if (Math.abs(n - m) > max) {
            return max + 1;
        }
        int[] prev2 = new int[m + 1], prev = new int[m + 1], cur = new int[m + 1];
        for (int j = 0; j <= m; j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= n; i++) {
            cur[0] = i;
            int rowMin = cur[0];
            for (int j = 1; j <= m; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                int d = Math.min(Math.min(prev[j] + 1, cur[j - 1] + 1), prev[j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    d = Math.min(d, prev2[j - 2] + 1);
                }
                cur[j] = d;
                rowMin = Math.min(rowMin, d);
            }
            if (rowMin > max) {
                return max + 1;
            }
            int[] tmp = prev2;
            prev2 = prev;
            prev = cur;
            cur = tmp;
        }
        return Math.min(prev[m], max + 1);
    }
}
