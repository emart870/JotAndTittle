package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.model.ChapterSummary;
import com.biblestudy.model.WordCounts;
import com.biblestudy.model.WordCounts.WordCount;
import com.biblestudy.repo.BibleRepository;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The test showcase (/test-showcase), a page for trying out options side by side before one goes into the app.
 *
 * <p>Now: seven ways to draw the "Most used words" chart, picked in the margin and kept in the address ({@code #1}
 * to {@code #7}). The chart sits where it does in the app, beside a book's chapters or a chapter's verses;
 * {@code ?on=Gen} shows a book page, {@code ?on=Jhn.3} a chapter page. All numbers are real.
 *
 * <p>Earlier rounds were cleared from the page; their code is in git history.
 */
@Controller
public class TestShowcaseController {

    /** What the charts can be tried on: three books and three chapters. */
    static final List<String> SAMPLES = List.of("Gen", "Rut", "Psa", "Jhn.3", "Gen.1", "Psa.23");

    /** One place to try the charts on, as the margin lists it. */
    public record Sample(String key, String label) {
    }

    /** Option 7's row: a word, its count and how many squares it gets. */
    public record UnitRow(String word, int count, int squares) {
    }

    private final BibleRepository repo;

    public TestShowcaseController(BibleRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/test-showcase")
    public String showcase(@RequestParam(defaultValue = "Gen") String on, Model model) {
        String key = SAMPLES.contains(on) ? on : "Gen";
        String[] parts = key.split("\\.");
        Book b = Books.find(parts[0]).orElseThrow();
        List<String> texts;
        if (parts.length == 2) {
            int chapter = Integer.parseInt(parts[1]);
            List<BibleRepository.VerseText> verses = repo.chapter(b, chapter);
            texts = verses.stream().map(BibleRepository.VerseText::text).toList();
            model.addAttribute("chapter", chapter);
            model.addAttribute("verses", verses);
            model.addAttribute("words", WordCounts.top(texts, BibleController.CHAPTER_WORDS));
        } else {
            List<ChapterSummary> chapters = repo.chapterSummaries(b);
            texts = repo.bookText(b);
            model.addAttribute("chapterCount", chapters.size());
            model.addAttribute("groups", ChapterSummary.inTens(chapters));
            model.addAttribute("words", WordCounts.top(texts, BibleController.BOOK_WORDS));
        }
        @SuppressWarnings("unchecked")
        List<WordCount> words = (List<WordCount>) model.getAttribute("words");
        int max = words.isEmpty() ? 1 : words.get(0).count();
        model.addAttribute("key", key);
        model.addAttribute("book", b);
        model.addAttribute("scope", parts.length == 2 ? "chapter" : "book");
        model.addAttribute("place", parts.length == 2 ? b.name() + " " + parts[1] : b.name());
        model.addAttribute("max", max);
        model.addAttribute("totalWords", WordCounts.totalWords(texts));
        int unit = unit(max);
        model.addAttribute("unit", unit);
        model.addAttribute("unitRows", words.stream()
                .map(w -> new UnitRow(w.word(), w.count(), Math.max(1, (int) Math.round((double) w.count() / unit))))
                .toList());
        model.addAttribute("samples", SAMPLES.stream().map(s -> {
            String[] p = s.split("\\.");
            String name = Books.find(p[0]).orElseThrow().name();
            return new Sample(s, p.length == 2 ? (name.equals("Psalms") ? "Psalm" : name) + " " + p[1] : name);
        }).toList());
        return "test-showcase";
    }

    /** Option 7's square: how many uses one square stands for, so the longest row has at most 12 squares. */
    static int unit(int max) {
        for (int u : new int[] {1, 2, 5, 10, 20, 25, 50, 100}) {
            if (Math.round((double) max / u) <= 12) return u;
        }
        return 200;
    }

    /** The page's old address. */
    @GetMapping("/colours")
    public String oldAddress() {
        return "redirect:/test-showcase";
    }
}
