package com.biblestudy.model;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The most used Hebrew (and Aramaic) or Greek words of a book, for the "Most used words" chart. Every form of a word
 * counts as that word: a dictionary word is one Strong's number, shown in its dictionary form with its English.
 *
 * <p>Small words that carry no meaning of their own are left out: by their grammar (the article, conjunctions,
 * prepositions, pronouns, particles, adverbs), and by {@link #SMALL_WORDS} for those the grammar calls a noun, a
 * verb or an adjective ("all", "to be", "to say", "before" …).
 *
 * <p>The same word can have two Strong's numbers: one for Hebrew and one for Aramaic ("king" and "Daniel" in Daniel),
 * or two for one name (God's name, H3068 and H3069, which differ only in their vowel points). When both the letters
 * and the English are the same, they are one word here.
 */
public final class WordCounts {

    /**
     * Some uses of a dictionary word in a book: its plain Strong's number (H0430), the grammar code they share, the
     * dictionary form, its English in the lexicon ("woman: wife"), how many there are and where the first one is.
     */
    public record Use(String strongs, String grammar, String lemma, String gloss, int count, int first) {
    }

    /** One word in its dictionary form, in English, and how many times it appears. */
    public record WordCount(String word, boolean hebrew, String english, int count) {
    }

    /** Small words that the grammar calls a noun, a verb or an adjective. */
    static final Set<String> SMALL_WORDS = Set.of(
            // all, whole; one; much, many; none; there is, there is not; other; each; own; alone
            "H3605", "H3606", "G3956", "G0537", "G3650", "H0259", "H2298", "G1520", "H7227", "H3966", "G4183",
            "G3762", "G3367", "H3426", "H0383", "H0369", "H0312", "G0243", "G2087", "G1538", "G2398", "H0905",
            "G3441",
            // to be, to become; to have; can, must, to be about to; to say (as "said" says nothing about a book)
            "H1961", "H1934", "G1510", "G1511", "G1096", "G5225", "G2192", "H3201", "H3202", "G1410", "G1163",
            "G3195", "H0559", "H0560", "G3004", "G2036", "G2046", "G4483", "G5346",
            // Hebrew nouns that do the work of a preposition or an adverb: before (mostly "face of"), after, between,
            // without, beside, outside, in the middle of, opposite, below, above, around, for the sake of, beyond,
            // still, near, under
            "H6440", "H2962", "H5048", "H5227", "H6903", "H6925", "H0310", "H0996", "H1097", "H1107", "H0681",
            "H2351", "H1459", "H7130", "H8432", "G3319", "H4136", "H4295", "H4605", "H5439", "H5668", "H5675",
            "H5676", "H5750", "H7138", "H8478");

    /** Adverbs are small words, except "immediately": Mark's favourite word says how he tells the story. */
    private static final Set<String> KEPT_ADVERBS = Set.of("G2112", "G2117");

    /**
     * English for the words whose heading in the lexicon is not the plain, usual meaning (the heading of פֶּה, mouth,
     * is "lip"; of πιστεύω "to trust (in)"). Only words that come up in a book's chart need one.
     */
    private static final Map<String, String> ENGLISH = Map.ofEntries(
            Map.entry("G0373", "to refresh"), Map.entry("G0391", "conduct"), Map.entry("G0410", "blameless"),
            Map.entry("G0444", "man, person"), Map.entry("G0714", "to be enough"), Map.entry("G0749", "high priest"),
            Map.entry("G0757", "to begin"), Map.entry("G0763", "ungodliness"), Map.entry("G0782", "to greet"),
            Map.entry("G0863", "to leave, forgive"), Map.entry("G1014", "to want"),
            Map.entry("G1080", "to have a child"), Map.entry("G1342", "righteous"), Map.entry("G1453", "to raise"),
            Map.entry("G1492", "to see"), Map.entry("G1577", "church"), Map.entry("G1588", "chosen"),
            Map.entry("G1905", "to ask"), Map.entry("G1992", "letter"), Map.entry("G2097", "to bring good news"),
            Map.entry("G2137", "to prosper"), Map.entry("G2150", "godliness"),
            Map.entry("G2233", "to consider, lead"), Map.entry("G2309", "to want"), Map.entry("G2342", "beast"),
            Map.entry("G2908", "better"), Map.entry("G2962", "Lord"), Map.entry("G3306", "to remain"),
            Map.entry("G3598", "way, road"), Map.entry("G3853", "to command"),
            Map.entry("G3870", "to encourage"), Map.entry("G3874", "comfort"), Map.entry("G4052", "to abound"),
            Map.entry("G4100", "to believe"), Map.entry("G4108", "deceiver"), Map.entry("G4160", "to do, make"),
            Map.entry("G4198", "to go"), Map.entry("G4374", "to offer"), Map.entry("G5293", "to submit"),
            Map.entry("G5342", "to carry, bring"), Map.entry("G5384", "friend"), Map.entry("G5426", "to think"),
            Map.entry("H0127", "ground"), Map.entry("H0426", "God"), Map.entry("H0433", "God"),
            Map.entry("H0582", "man"), Map.entry("H0639", "anger"), Map.entry("H0759", "fortress"),
            Map.entry("H0776", "land, earth"), Map.entry("H0898", "to be unfaithful"),
            Map.entry("H1892", "vanity, futility"), Map.entry("H1984", "to praise"),
            Map.entry("H2181", "to play the prostitute"), Map.entry("H2617", "loving kindness"),
            Map.entry("H2734", "to be angry"), Map.entry("H2896", "good"), Map.entry("H2904", "to throw"),
            Map.entry("H2930", "to make unclean"), Map.entry("H3069", "LORD"), Map.entry("H3205", "to have a child"),
            Map.entry("H3318", "to go out"), Map.entry("H4397", "messenger, angel"), Map.entry("H4405", "word"),
            Map.entry("H4438", "kingdom"), Map.entry("H4639", "work"), Map.entry("H5002", "declaration"),
            Map.entry("H5066", "to come near"), Map.entry("H5771", "wrongdoing"), Map.entry("H5782", "to wake"),
            Map.entry("H5927", "to go up"), Map.entry("H6213", "to do, make"), Map.entry("H6310", "mouth"),
            Map.entry("H6485", "to count, visit"), Map.entry("H6635", "army, hosts"), Map.entry("H6966", "to set up"),
            Map.entry("H7307", "spirit, wind"), Map.entry("H7451", "evil"), Map.entry("H7704", "field"),
            Map.entry("H7760", "to put"), Map.entry("H8451", "law, teaching"));

    private WordCounts() {
    }

    /** The {@code limit} most used words, most used first (ties in the order they first appear in the book). */
    public static List<WordCount> top(List<Use> uses, int limit) {
        Map<String, Word> byNumber = new LinkedHashMap<>();
        for (Use use : uses) {
            if (!SMALL_WORDS.contains(use.strongs())) {
                byNumber.computeIfAbsent(use.strongs(), Word::new).add(use);
            }
        }
        Map<String, Word> words = new LinkedHashMap<>();
        for (Word word : byNumber.values()) {
            // by most of its uses: a noun is now and then used as another part of speech
            if (word.meaningful * 2 >= word.count) {
                words.merge(letters(word.lemma()) + " " + word.english(), word, Word::with);
            }
        }
        List<Word> list = new ArrayList<>(words.values());
        list.sort(Comparator.comparingInt((Word w) -> w.count).reversed().thenComparingInt(w -> w.first));
        return list.stream().limit(limit)
                .map(w -> new WordCount(w.lemma(), w.strongs.startsWith("H"), w.english(), w.count)).toList();
    }

    /** The uses of one Strong's number, added up. */
    private static final class Word {
        final String strongs;
        final Map<Meaning, Integer> meanings = new HashMap<>();
        int count;
        int meaningful;
        int first = Integer.MAX_VALUE;

        Word(String strongs) {
            this.strongs = strongs;
        }

        void add(Use use) {
            count += use.count();
            meaningful += hasMeaning(use.strongs(), use.grammar()) ? use.count() : 0;
            first = Math.min(first, use.first());
            // "woman" and "woman: wife" are one meaning, so the heading counts and not the sense after it
            meanings.merge(new Meaning(firstForm(use.lemma()), WordCounts.english(use.strongs(), use.gloss())),
                    use.count(), Integer::sum);
        }

        /** This word and its twin (the same letters and English) as one, under the more used one's name. */
        Word with(Word twin) {
            Word main = count >= twin.count ? this : twin;
            Word other = main == this ? twin : this;
            main.count += other.count;
            main.first = Math.min(main.first, other.first);
            return main;
        }

        /** Its most used dictionary form and English: a number can have several (רַע bad, רָעָה distress). */
        Meaning main() {
            return meanings.entrySet().stream()
                    .max(Map.Entry.<Meaning, Integer>comparingByValue()
                            .thenComparing(e -> e.getKey().lemma() + e.getKey().english(), Comparator.reverseOrder()))
                    .orElseThrow().getKey();
        }

        String lemma() {
            return main().lemma();
        }

        String english() {
            return main().english();
        }
    }

    private record Meaning(String lemma, String english) {
    }

    /**
     * Whether a grammar code is a noun's, a verb's or an adjective's. A Hebrew code (after H or A, the language) has a
     * part for each piece of the word: in HR/Ncfsa, "in the beginning", the noun is the word and "in" is its prefix.
     */
    static boolean hasMeaning(String strongs, String grammar) {
        if (grammar == null || grammar.isEmpty()) return false;
        if (strongs.startsWith("H")) {
            for (String part : grammar.substring(1).split("/")) {
                if (!part.isEmpty() && "NVA".indexOf(part.charAt(0)) >= 0) return true;
            }
            return false;
        }
        String part = grammar.split("-")[0];
        return part.equals("N") || part.equals("V") || part.equals("A") || KEPT_ADVERBS.contains(strongs);
    }

    /**
     * Short, plain English for a word, from its lexicon heading: without the sense after a colon ("woman: wife"), what
     * is in brackets ("to come (in)"), other meanings after a slash ("to come/go") and an article ("a people").
     */
    static String english(String strongs, String gloss) {
        String plain = ENGLISH.get(strongs);
        if (plain != null) return plain;
        if (gloss == null) return "";
        String s = gloss.replaceAll("\\([^)]*\\)", " ").split(":")[0].split("/")[0].strip()
                .replaceAll("\\s+", " ").replaceFirst("^an? ", "");
        return s.startsWith("be ") ? "to " + s : s;
    }

    /** The first of a word's dictionary forms ("יְרוּשָׁלִַ֫ם, יְרוּשְׁלֵם"). */
    private static String firstForm(String lemma) {
        return lemma == null ? "" : lemma.split(",")[0].strip();
    }

    /** A word's letters, without accents or vowel points. */
    private static String letters(String word) {
        return Normalizer.normalize(word, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }
}
