package com.biblestudy.repo;

import com.biblestudy.model.GrammarCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Writes reports/grammar-combinations.md: every grammar description the "Grammar, word by word" table can show,
 * with how often each occurs, for the Hebrew Old Testament, the Greek New Testament and the LXX.
 * Uses the same code as the verse page, over every word in data/bible.db. Not part of the normal build:
 *
 * <pre>.\mvnw.cmd test -Dtest=GrammarReport -DgrammarReport=true</pre>
 */
@EnabledIfSystemProperty(named = "grammarReport", matches = "true")
class GrammarReport {

    @Test
    void write() throws IOException {
        DriverManagerDataSource ds = new DriverManagerDataSource("jdbc:sqlite:data/bible.db");
        JdbcTemplate jdbc = new JdbcTemplate(ds);
        BibleRepository repo = new BibleRepository(jdbc, null);

        Map<String, Integer> hebrew = new TreeMap<>();
        Map<String, Integer> greek = new TreeMap<>();
        Map<String, Integer> lxx = new TreeMap<>();
        Map<String, String> hebrewCodes = new TreeMap<>();
        Map<String, String> greekCodes = new TreeMap<>();
        Map<String, String> lxxCodes = new TreeMap<>();

        jdbc.query("SELECT book_id, grammar, COUNT(*) FROM words GROUP BY book_id <= 39, grammar", rs -> {
            boolean ot = rs.getInt(1) <= 39;
            for (GrammarCode g : repo.grammarParts(rs.getString(2))) {
                (ot ? hebrew : greek).merge(g.phrase(), rs.getInt(3), Integer::sum);
                // Example code: a Hebrew one (H...) rather than an Aramaic one (A...) when there is one.
                (ot ? hebrewCodes : greekCodes).merge(g.phrase(), g.code(),
                        (old, now) -> old.startsWith("A") && now.startsWith("H") ? now : old);
            }
        });
        // Only the LXX books the app shows (the Hebrew Bible's books), not the Apocrypha.
        jdbc.query("""
                SELECT grammar, lemma, COUNT(*) FROM lxx_words w
                WHERE EXISTS (SELECT 1 FROM lxx_verse_ref r WHERE r.lxx_book = w.book)
                GROUP BY grammar, lemma""", rs -> {
            for (GrammarCode g : repo.lxxGrammarParts(rs.getString(1), rs.getString(2))) {
                lxx.merge(g.phrase(), rs.getInt(3), Integer::sum);
                lxxCodes.putIfAbsent(g.phrase(), g.code());
            }
        });

        StringBuilder md = new StringBuilder("""
                # Grammar descriptions in the "Grammar, word by word" table

                Every distinct description the Grammar column can show, with how many times it occurs. Each
                different combination counts separately: "Noun Singular Feminine" and "Noun Singular Masculine" are
                two lines. A Hebrew word with prefixes (such as "and" or "the") shows one description per part, and
                each part is counted here. The code is one example of the source code behind the description.

                Generated from the app's database by `GrammarReport` (`.\\mvnw.cmd test -Dtest=GrammarReport -DgrammarReport=true`).

                | Text | Different descriptions | Word parts counted |
                |---|---:|---:|
                """);
        summary(md, "Hebrew Old Testament", hebrew);
        summary(md, "Greek New Testament", greek);
        summary(md, "LXX (Greek Old Testament)", lxx);

        section(md, "Hebrew Old Testament", hebrew, hebrewCodes);
        section(md, "Greek New Testament", greek, greekCodes);
        section(md, "LXX (Greek Old Testament)", lxx, lxxCodes);

        Path out = Path.of("reports", "grammar-combinations.md");
        Files.createDirectories(out.getParent());
        Files.writeString(out, md, StandardCharsets.UTF_8);
        System.out.println("Wrote " + out.toAbsolutePath());
    }

    private static void summary(StringBuilder md, String title, Map<String, Integer> counts) {
        md.append("| ").append(title).append(" | ").append(String.format("%,d", counts.size())).append(" | ")
                .append(String.format("%,d", counts.values().stream().mapToInt(Integer::intValue).sum())).append(" |\n");
    }

    /** One table per word class (the first word of the description), most common class first. */
    private static void section(StringBuilder md, String title, Map<String, Integer> counts, Map<String, String> codes) {
        Map<String, List<Map.Entry<String, Integer>>> byClass = new LinkedHashMap<>();
        counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(e -> byClass.computeIfAbsent(wordClass(e.getKey()), k -> new ArrayList<>()).add(e));
        List<String> classes = new ArrayList<>(byClass.keySet());
        classes.sort(Comparator.comparingInt((String c) -> -byClass.get(c).stream().mapToInt(Map.Entry::getValue).sum()));

        md.append("\n## ").append(title).append("\n\n");
        md.append(String.format("%,d different descriptions in %d word classes.%n%n", counts.size(), classes.size()));
        md.append("| Word class | Descriptions | Occurrences |\n|---|---:|---:|\n");
        for (String c : classes) {
            md.append("| ").append(c).append(" | ").append(byClass.get(c).size()).append(" | ")
                    .append(String.format("%,d", byClass.get(c).stream().mapToInt(Map.Entry::getValue).sum())).append(" |\n");
        }
        for (String c : classes) {
            md.append("\n### ").append(title).append(": ").append(c)
                    .append(" (").append(byClass.get(c).size()).append(")\n\n");
            md.append("| Description | Times | Example code |\n|---|---:|---|\n");
            for (Map.Entry<String, Integer> e : byClass.get(c)) {
                md.append("| ").append(e.getKey().replace("|", "\\|")).append(" | ")
                        .append(String.format("%,d", e.getValue())).append(" | `").append(codes.get(e.getKey())).append("` |\n");
            }
        }
    }

    private static String wordClass(String phrase) {
        String first = phrase.trim().split("[\\s(:,]+")[0];
        return first.isEmpty() ? "(none)" : first;
    }
}
