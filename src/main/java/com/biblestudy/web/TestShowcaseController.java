package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.repo.BibleRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The test showcase (/test-showcase), a page for trying out options side by side before one goes into the app.
 *
 * <p>Now: the "Vellum" design (chosen from five redesigns) with the reader's own notes as its right-hand column
 * (chosen from five ideas), in two layouts to compare: centred, and moved to the left. Built from the real data of
 * John 3:16 (Greek), or Genesis 1:1 (Hebrew) with {@code ?verse=gen}. The page is self-contained (its own markup and
 * styles), so it changes nothing else in the app.
 *
 * <p>Earlier rounds were cleared from the page; their code is in git history.
 */
@Controller
public class TestShowcaseController {

    private final BibleRepository repo;

    public TestShowcaseController(BibleRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/test-showcase")
    public String showcase(@RequestParam(name = "verse", defaultValue = "") String verse, Model model) {
        boolean hebrew = verse.equalsIgnoreCase("gen");
        Book book = Books.find(hebrew ? "Genesis" : "John").orElseThrow();
        int chapter = hebrew ? 1 : 3;
        int number = hebrew ? 1 : 16;
        List<BibleRepository.Word> words = repo.words(book, chapter, number);

        // How often each word occurs, for the note on the word
        Map<String, Integer> counts = new HashMap<>();
        for (BibleRepository.Word w : words) {
            if (w.main() != null) {
                counts.computeIfAbsent(w.main().display(), k -> repo.occurrenceCount(w.main().strongs()));
            }
        }

        model.addAttribute("hebrew", hebrew);
        model.addAttribute("book", book);
        model.addAttribute("lxx", false);
        model.addAttribute("chapter", chapter);
        model.addAttribute("verse", number);
        model.addAttribute("ref", new BibleRepository.VerseRef(book, chapter, number));
        model.addAttribute("words", words);
        model.addAttribute("counts", counts);
        model.addAttribute("chapterVerses", repo.chapter(book, chapter));
        // The word shown at first: "loved" in John 3:16, "In the beginning" (a word of two pieces) in Genesis 1:1
        model.addAttribute("selected", hebrew ? 0 : 2);
        return "test-showcase";
    }

    /** The page's old address. */
    @GetMapping("/colours")
    public String oldAddress() {
        return "redirect:/test-showcase";
    }
}
