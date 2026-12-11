package com.biblestudy.web;

import com.biblestudy.model.BookGroups;
import com.biblestudy.model.BookTitles;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The test showcase (/test-showcase), a page for trying out options side by side before one goes into the app.
 *
 * <p>Now: five ways to set out the Three and the Twelve (the Latter Prophets) on the home page, picked in the margin
 * and kept in the address ({@code #1} to {@code #5}). The page shows the home page's Old Testament with its own
 * markup (index.html's fragments) and styles, plus this page's additions, so nothing here changes the rest of the
 * app.
 *
 * <p>Earlier rounds were cleared from the page; their code is in git history.
 */
@Controller
public class TestShowcaseController {

    @GetMapping("/test-showcase")
    public String showcase(Model model) {
        model.addAttribute("oldTestament", BookGroups.oldTestament());
        model.addAttribute("titles", BookTitles.byCode());
        return "test-showcase";
    }

    /** The page's old address. */
    @GetMapping("/colours")
    public String oldAddress() {
        return "redirect:/test-showcase";
    }
}
