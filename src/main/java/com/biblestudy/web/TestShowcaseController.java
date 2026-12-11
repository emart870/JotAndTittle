package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The test showcase (/test-showcase), a page for trying out options side by side before one goes into the app.
 *
 * <p>Now (round 2): five more ways to show a book's chapters (the book page), built on the user's two favourites of
 * round 1 (the contents list and the rows of ten) and on the research in CLAUDE.md. Picked in the margin and kept in
 * the address ({@code #1} to {@code #5}); {@code ?book=Psa} picks the book. Each chapter comes with its number of
 * verses and its opening words, both from the database. Option 5's reading progress is made up.
 *
 * <p>Earlier rounds were cleared from the page; their code is in git history.
 */
@Controller
public class TestShowcaseController {

    /** The books to try the layouts on: a short one, two middling ones and the longest. */
    static final List<String> SAMPLE_BOOKS = List.of("Rut", "Jhn", "Gen", "Psa");

    /** One chapter: its number, how many verses it has, and its first few words. */
    public record Chapter(int number, int verses, String opening) {
    }

    /** A run of up to ten chapters (1–10, 11–20 …). */
    public record Ten(int first, int last, List<Chapter> chapters) {
        public String label() {
            return first == last ? String.valueOf(first) : first + "–" + last;
        }
    }

    private final JdbcTemplate jdbc;

    public TestShowcaseController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/test-showcase")
    public String showcase(@RequestParam(defaultValue = "Gen") String book, Model model) {
        Book b = Books.find(book).filter(x -> SAMPLE_BOOKS.contains(x.code()))
                .orElse(Books.find("Gen").orElseThrow());
        List<Chapter> chapters = jdbc.query("""
                SELECT chapter, COUNT(*),
                       (SELECT text FROM verses f WHERE f.book_id = v.book_id AND f.chapter = v.chapter
                        ORDER BY verse LIMIT 1)
                FROM verses v WHERE book_id = ? GROUP BY chapter ORDER BY chapter""",
                (rs, i) -> new Chapter(rs.getInt(1), rs.getInt(2), opening(rs.getString(3))), b.id());
        List<Ten> tens = IntStream.iterate(0, i -> i < chapters.size(), i -> i + 10)
                .mapToObj(i -> {
                    List<Chapter> part = chapters.subList(i, Math.min(i + 10, chapters.size()));
                    return new Ten(part.get(0).number(), part.get(part.size() - 1).number(), part);
                }).toList();
        model.addAttribute("book", b);
        model.addAttribute("chapters", chapters);
        model.addAttribute("tens", tens);
        // Option 5's made-up progress: about the first quarter read, so "continue" is the chapter after
        model.addAttribute("continueAt", Math.max(1, Math.min(chapters.size(), chapters.size() / 4 + 1)));
        model.addAttribute("samples", SAMPLE_BOOKS.stream().map(c -> Books.find(c).orElseThrow()).toList());
        return "test-showcase";
    }

    /** The first ten words of a verse, with "…" when there is more. */
    static String opening(String text) {
        String[] words = text.strip().split("\\s+");
        if (words.length <= 10) return text.strip();
        return String.join(" ", List.of(words).subList(0, 10)).replaceAll("[,;:.]$", "") + "…";
    }

    /** The page's old address. */
    @GetMapping("/colours")
    public String oldAddress() {
        return "redirect:/test-showcase";
    }
}
