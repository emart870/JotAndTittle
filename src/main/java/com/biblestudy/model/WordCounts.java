package com.biblestudy.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The most used words in some English text (a chapter or a book), for the "Most used words" chart. Small words
 * that carry no meaning of their own ("and", "the", "of", "he", "said" …) are left out.
 *
 * <p>Words are counted without regard to capitals ("Light" and "light" are one word, shown as written most often),
 * except words written all in capitals: the BSB writes "LORD" for God's name (YHWH) and "Lord" for "master"
 * (Adonai), so those stay apart. A possessive counts as its word ("God's" is "God").
 */
public final class WordCounts {

    /** One word and how many times it appears. */
    public record WordCount(String word, int count) {
    }

    /** Small words left out of the counts. */
    static final Set<String> SMALL_WORDS = Set.of(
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

    /** A word; hyphens keep a word whole ("mother-in-law" is one word, not "mother", "in" and "law"). */
    private static final Pattern WORD = Pattern.compile("[A-Za-z]+(?:['’-][A-Za-z]+)*");

    private WordCounts() {
    }

    /** How many words these texts have in all, small words included (for "per 1,000 words"). */
    public static int totalWords(List<String> texts) {
        int n = 0;
        for (String text : texts) {
            Matcher m = WORD.matcher(text);
            while (m.find()) n++;
        }
        return n;
    }

    /** The {@code limit} most used words in these texts, most used first (ties in alphabetical order). */
    public static List<WordCount> top(List<String> texts, int limit) {
        Map<String, Integer> counts = new HashMap<>();
        Map<String, Map<String, Integer>> forms = new HashMap<>();   // how each word is written, and how often
        for (String text : texts) {
            Matcher m = WORD.matcher(text);
            while (m.find()) {
                String word = m.group().replaceFirst("['’]s$", "");
                String lower = word.toLowerCase(Locale.ROOT);
                if (SMALL_WORDS.contains(lower)) continue;
                boolean capitals = word.length() > 1 && word.equals(word.toUpperCase(Locale.ROOT));
                String key = capitals ? word : lower;
                counts.merge(key, 1, Integer::sum);
                forms.computeIfAbsent(key, k -> new HashMap<>()).merge(word, 1, Integer::sum);
            }
        }
        List<WordCount> list = new ArrayList<>();
        counts.forEach((key, n) -> list.add(new WordCount(
                forms.get(key).entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey(), n)));
        list.sort(Comparator.comparingInt(WordCount::count).reversed()
                .thenComparing(w -> w.word().toLowerCase(Locale.ROOT)));
        return list.size() > limit ? List.copyOf(list.subList(0, limit)) : list;
    }
}
