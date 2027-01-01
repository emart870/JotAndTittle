package com.biblestudy.web;

import com.biblestudy.model.CrossRef;
import com.biblestudy.model.VerseWords;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;
import java.util.Optional;

/**
 * The test showcase (/test-showcase), a page for trying out options side by side before one goes into the app.
 *
 * <p>Round of 2026-12-30: five ways to point a cross-reference at one word of a verse. The page keeps what is tried out
 * in itself; the only thing it asks here is to look a typed verse up ({@link #verse}), which reads and never saves.
 * Take both out when the round ends; earlier rounds are in git history.
 */
@Controller
public class TestShowcaseController {

    /**
     * A verse looked up for the page: its reference as kept and as shown, its (first) verse, whether it is one
     * "verse", a "range" or a "chapter", its last verse, its English cut into words, and what was typed after it
     * ("love" in "rom 5 8 love"). Or, when it isn't one, only {@code error}: what is wrong ("" while it is unfinished).
     */
    public record Found(String error, String ref, String label, String url, String book, String place, int chapter,
                        int verse, int last, String kind, List<VerseWords.Token> words, String rest) {
        static Found wrong(String error) {
            return new Found(error, null, null, null, null, null, 0, 0, 0, null, List.of(), "");
        }
    }

    private final CrossRefViews views;

    public TestShowcaseController(CrossRefViews views) {
        this.views = views;
    }

    @GetMapping("/test-showcase")
    public String showcase() {
        return "test-showcase";
    }

    /**
     * Reads a verse as typed ("rom 5 8"), as the cross-references field does; with {@code words}, words typed after it
     * are given back in {@code rest}. Always answers 200, since it is asked while the verse is still being typed.
     */
    @GetMapping("/test-showcase/verse")
    @ResponseBody
    public Found verse(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "false") boolean words) {
        String text = q.trim(), rest = "";
        Optional<CrossRef.Target> target = CrossRef.typed(text);
        // cut the words after the verse off, one by one, but nothing with a number in it
        while (target.isEmpty() && words) {
            int cut = text.lastIndexOf(' ');
            if (cut < 0 || text.substring(cut).matches(".*\\d.*")) {
                break;
            }
            rest = (text.substring(cut + 1) + " " + rest).trim();
            text = text.substring(0, cut).trim();
            target = CrossRef.typed(text);
        }
        if (target.isEmpty()) {
            return Found.wrong("");
        }
        CrossRef.Target t = target.get();
        Optional<String> english = views.text(t);
        if (english.isEmpty()) {
            return Found.wrong(t.label() + " isn’t in the Bible.");
        }
        return new Found(null, t.code(), t.label(), t.url(), t.book().code(), t.book().name() + " " + t.chapter(), t.chapter(),
                t.first(), t.last(), t.whole() ? "chapter" : t.end() != null ? "range" : "verse",
                VerseWords.split(english.get()), rest);
    }

    /** The page's old address. */
    @GetMapping("/colours")
    public String oldAddress() {
        return "redirect:/test-showcase";
    }
}
