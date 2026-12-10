package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.repo.BibleRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

/**
 * The test showcase (/test-showcase), a page for trying out options side by side before one goes into the app.
 * Now: designs for picking the word search's range ("within 3 verses"), and designs for the tick boxes on the
 * reading line of a verse page.
 *
 * <p>Earlier rounds (the interlinear layouts, the grammar colour sets) were cleared from the page at the user's
 * request; their code is kept: the layouts in layouts.html, the colour sets in {@link ColourPalettes}.
 */
@Controller
public class TestShowcaseController {

    /** How many words of John 3:16 the tick box designs show ("Οὕτως γὰρ ἠγάπησεν ὁ θεὸς τὸν κόσμον ὥστε τὸν"). */
    private static final int JOHN_WORDS = 9;

    private final BibleRepository repo;

    public TestShowcaseController(BibleRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/test-showcase")
    public String showcase(Model model) {
        Book john = Books.find("John").orElseThrow();
        Book genesis = Books.find("Genesis").orElseThrow();
        List<BibleRepository.Word> john316 = repo.words(john, 3, 16);
        model.addAttribute("john", john);
        model.addAttribute("genesis", genesis);
        model.addAttribute("johnWords", john316.subList(0, Math.min(JOHN_WORDS, john316.size())));
        model.addAttribute("genesisWords", repo.words(genesis, 1, 1));
        model.addAttribute("maxRange", WordSearchController.MAX_RANGE);
        return "test-showcase";
    }

    /** The page's old address. */
    @GetMapping("/colours")
    public String oldAddress() {
        return "redirect:/test-showcase";
    }
}
