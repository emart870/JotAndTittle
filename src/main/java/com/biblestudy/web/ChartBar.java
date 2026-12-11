package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.BookGroups;
import com.biblestudy.repo.BibleRepository;
import com.biblestudy.repo.WordSearchRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One bar of the occurrence charts on a Strong's page (a book, or a chapter of the chosen book), or of the word
 * search's chart of matches per book. Books come in the home page's order (the Hebrew Bible's, for the Old Testament).
 *
 * <p>Each bar can show two measures, switched on the page: how many times the word occurs ({@code count}), and
 * what share that is of all the words there ({@code percent}, e.g. 7 of Matthew's 18,346 Greek words is 0.04%).
 * The widths are given for both, as a percentage of the longest bar.
 *
 * @param label      "Matthew" or "5"
 * @param url        where clicking the bar goes (null for a chapter where the word doesn't occur)
 * @param active     the book or chapter now selected
 * @param countWidth bar length for the count, 0-100
 * @param pctWidth   bar length for the share of words, 0-100
 * @param showLabel  whether to print the label (every bar has room for one)
 * @param tip        the hover text, with both measures
 */
public record ChartBar(String label, String url, boolean active, int count, int words, String countText,
                       String pctText, double countWidth, double pctWidth, boolean showLabel, String tip) {

    /** One bar per book where the word occurs. */
    static List<ChartBar> books(List<BibleRepository.BookCount> counts, Map<Integer, Integer> words, Book selected,
                                String display, boolean lxx, String language) {
        int maxCount = counts.stream().mapToInt(BibleRepository.BookCount::count).max().orElse(1);
        double maxPct = counts.stream().mapToDouble(c -> percent(c.count(), words.get(c.book().id()))).max().orElse(1);
        List<ChartBar> out = new ArrayList<>();
        for (BibleRepository.BookCount c : BookGroups.inHomeOrder(counts, BibleRepository.BookCount::book)) {
            boolean active = selected != null && selected.id() == c.book().id();
            int total = words.getOrDefault(c.book().id(), 0);
            double pct = percent(c.count(), total);
            String tip = c.book().name() + ": " + times(c.count()) + " · " + formatPercent(pct) + " of its "
                    + String.format(Locale.US, "%,d", total) + " " + language + " words · "
                    + (active ? "click to show all books" : "click to see it chapter by chapter");
            out.add(new ChartBar(c.book().name(), active ? url(display, null, null, lxx) : url(display, c.book(), null, lxx),
                    active, c.count(), total, String.valueOf(c.count()), formatPercent(pct),
                    100.0 * c.count() / maxCount, maxPct > 0 ? 100.0 * pct / maxPct : 0, true, tip));
        }
        return out;
    }

    /**
     * The word search's chart: one bar per book with matches, showing the match count only (no percentage).
     * {@code url} gives the link that lists only that book's matches (and with null, all books again).
     */
    static List<ChartBar> matches(List<WordSearchRepository.BookMatches> counts, Book selected,
                                  java.util.function.Function<Book, String> url) {
        int maxCount = counts.stream().mapToInt(WordSearchRepository.BookMatches::matches).max().orElse(1);
        List<ChartBar> out = new ArrayList<>();
        for (WordSearchRepository.BookMatches c : BookGroups.inHomeOrder(counts, WordSearchRepository.BookMatches::book)) {
            boolean active = selected != null && selected.id() == c.book().id();
            String tip = c.book().name() + ": " + (c.matches() == 1 ? "1 match" : String.format(Locale.US, "%,d matches", c.matches()))
                    + " · " + (active ? "click to show all books" : "click to list only its matches");
            out.add(new ChartBar(c.book().name(), url.apply(active ? null : c.book()), active, c.matches(), 0,
                    String.valueOf(c.matches()), "", 100.0 * c.matches() / maxCount, 0, true, tip));
        }
        return out;
    }

    /** One column per chapter of the book, including chapters where the word doesn't occur. */
    static List<ChartBar> chapters(List<BibleRepository.ChapterCount> counts, Map<Integer, Integer> words, Book book,
                                   Integer selected, String display, boolean lxx, String language) {
        Map<Integer, Integer> byChapter = new HashMap<>();
        counts.forEach(c -> byChapter.put(c.chapter(), c.count()));
        int last = 0;
        for (int ch : words.keySet()) {
            last = Math.max(last, ch);
        }
        for (int ch : byChapter.keySet()) {
            last = Math.max(last, ch);
        }
        int maxCount = counts.stream().mapToInt(BibleRepository.ChapterCount::count).max().orElse(1);
        double maxPct = 0;
        for (BibleRepository.ChapterCount c : counts) {
            maxPct = Math.max(maxPct, percent(c.count(), words.get(c.chapter())));
        }
        List<ChartBar> out = new ArrayList<>();
        for (int ch = 1; ch <= last; ch++) {
            int count = byChapter.getOrDefault(ch, 0);
            int total = words.getOrDefault(ch, 0);
            double pct = percent(count, total);
            boolean active = selected != null && selected == ch;
            String tip = book.name() + " " + ch + ": " + times(count)
                    + (total > 0 ? " · " + formatPercent(pct) + " of its " + String.format(Locale.US, "%,d", total)
                    + " " + language + " words" : "")
                    + (count == 0 ? "" : active ? " · click to show the whole book" : " · click to list them");
            String url = count == 0 ? null : active ? url(display, book, null, lxx) : url(display, book, ch, lxx);
            out.add(new ChartBar(String.valueOf(ch), url, active, count, total, String.valueOf(count),
                    formatPercent(pct), 100.0 * count / maxCount, maxPct > 0 ? 100.0 * pct / maxPct : 0,
                    true, tip));
        }
        return out;
    }

    private static String url(String display, Book book, Integer chapter, boolean lxx) {
        StringBuilder u = new StringBuilder("/strongs/").append(display);
        String sep = "?";
        if (book != null) {
            u.append(sep).append("book=").append(book.code());
            sep = "&";
        }
        if (chapter != null) {
            u.append(sep).append("chapter=").append(chapter);
            sep = "&";
        }
        if (lxx) {
            u.append(sep).append("text=lxx");
        }
        return u.toString();
    }

    static double percent(int count, Integer words) {
        return words == null || words == 0 ? 0 : 100.0 * count / words;
    }

    /** 12% / 1.5% / 0.04% / under 0.01%. */
    static String formatPercent(double pct) {
        if (pct == 0) {
            return "0%";
        }
        if (pct >= 10) {
            return String.format(Locale.US, "%.0f%%", pct);
        }
        if (pct >= 1) {
            return String.format(Locale.US, "%.1f%%", pct);
        }
        if (pct >= 0.01) {
            return String.format(Locale.US, "%.2f%%", pct);
        }
        return "<0.01%";
    }

    private static String times(int n) {
        return n == 1 ? "1 time" : String.format(Locale.US, "%,d times", n);
    }
}
