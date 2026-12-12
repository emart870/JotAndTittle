package com.biblestudy.web;

import com.biblestudy.model.EnglishSearch;
import com.biblestudy.repo.BibleRepository.VerseRef;
import com.biblestudy.repo.EnglishSearchRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * The English search: {@code /english-search?q=living+water&order=bible&page=2}. Finds the verses of the BSB with
 * every word typed, forgiving spelling mistakes and other forms of a word (see {@link EnglishSearch}).
 */
@Controller
public class EnglishSearchController {

    /** Verses on a page. */
    static final int PAGE_SIZE = 50;

    private final EnglishSearchRepository repo;

    public EnglishSearchController(EnglishSearchRepository repo) {
        this.repo = repo;
    }

    /** A verse found, its text in pieces (the words searched for marked). */
    public record Found(VerseRef ref, List<EnglishSearch.Piece> pieces) {
    }

    @GetMapping("/english-search")
    public String search(@RequestParam(name = "q", defaultValue = "") String q,
                         @RequestParam(name = "order", defaultValue = "") String order,
                         @RequestParam(name = "page", defaultValue = "1") String pageParam, Model model) {
        boolean bibleOrder = order.equals("bible");
        EnglishSearch search = repo.search();
        EnglishSearch.Result result = search.search(q, bibleOrder);
        int total = result.verses().size();
        int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        int page = Math.min(pages, parsePage(pageParam));
        List<Found> found = result.verses().subList(Math.min(total, (page - 1) * PAGE_SIZE), Math.min(total, page * PAGE_SIZE))
                .stream().map(v -> new Found(repo.ref(v), search.marked(v, result))).toList();
        model.addAttribute("q", result.query());
        model.addAttribute("result", result);
        // The words worth listing: those that had to be found (small words are not needed)
        model.addAttribute("terms", result.terms().stream().filter(t -> !t.optional()).toList());
        model.addAttribute("total", total);
        model.addAttribute("found", found);
        model.addAttribute("bibleOrder", bibleOrder);
        model.addAttribute("orderValue", bibleOrder ? "bible" : null);
        model.addAttribute("page", page);
        model.addAttribute("pages", pages);
        model.addAttribute("shownFrom", total == 0 ? 0 : (page - 1) * PAGE_SIZE + 1);
        model.addAttribute("shownTo", Math.min(total, page * PAGE_SIZE));
        return "english-search";
    }

    static int parsePage(String text) {
        try {
            return Math.max(1, Integer.parseInt(text.strip()));
        } catch (NumberFormatException e) {
            return 1;
        }
    }
}
