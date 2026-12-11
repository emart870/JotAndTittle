package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.BookGroups;
import com.biblestudy.model.Books;
import com.biblestudy.repo.BibleRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The test showcase (/test-showcase), a page for trying out options side by side before one goes into the app.
 *
 * <p>Now: five ways to set out the names of the books on the home page, so that a name's length no longer decides
 * where it sits (even columns; numbered books together; a contents list; tiles; key tiles). Same groups as the home
 * page ({@link BookGroups}), in the app's own style; the option is picked in the margin and kept in the address
 * ({@code #a} to {@code #e}). Nothing here changes the rest of the app.
 *
 * <p>Earlier rounds were cleared from the page; their code is in git history.
 */
@Controller
public class TestShowcaseController {

    /** Short names in book order (SBL style), without the number of a numbered book ("Sam" for 1 Samuel). */
    private static final List<String> SHORT = List.of(
            "Gen", "Exod", "Lev", "Num", "Deut", "Josh", "Judg", "Ruth", "Sam", "Sam", "Kgs", "Kgs", "Chr", "Chr",
            "Ezra", "Neh", "Esth", "Job", "Ps", "Prov", "Eccl", "Song", "Isa", "Jer", "Lam", "Ezek", "Dan", "Hos",
            "Joel", "Amos", "Obad", "Jonah", "Mic", "Nah", "Hab", "Zeph", "Hag", "Zech", "Mal",
            "Matt", "Mark", "Luke", "John", "Acts", "Rom", "Cor", "Cor", "Gal", "Eph", "Phil", "Col", "Thess",
            "Thess", "Tim", "Tim", "Titus", "Phlm", "Heb", "Jas", "Pet", "Pet", "John", "John", "John", "Jude", "Rev");

    private final BibleRepository repo;

    public TestShowcaseController(BibleRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/test-showcase")
    public String showcase(Model model) {
        Map<String, Integer> chapters = new HashMap<>();
        Map<String, String> shortNames = new HashMap<>();
        for (Book b : Books.all()) {
            chapters.put(b.code(), repo.chapterCount(b));
            shortNames.put(b.code(), SHORT.get(b.id() - 1));
        }
        model.addAttribute("oldTestament", BookGroups.oldTestament());
        model.addAttribute("newTestament", BookGroups.newTestament());
        model.addAttribute("chapters", chapters);
        model.addAttribute("shortNames", shortNames);
        return "test-showcase";
    }

    /** The page's old address. */
    @GetMapping("/colours")
    public String oldAddress() {
        return "redirect:/test-showcase";
    }
}
