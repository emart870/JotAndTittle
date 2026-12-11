package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.repo.BibleRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * The test showcase (/test-showcase), a page for trying out options side by side before one goes into the app.
 *
 * <p>Round of 2026-12-11, on the real verse page (verse.html's {@code page} fragment, filled by
 * {@link BibleController#verse}): seven ways to put the previous and next verse at the window's left and right edges
 * ({@code a}), and seven ways to switch between the Hebrew and the LXX ({@code t}), tried on a verse given by
 * {@code b}, {@code c}, {@code v} and {@code text}. Empty between rounds; earlier rounds are in git history.
 */
@Controller
public class TestShowcaseController {

    /** A verse to try on. */
    public record Sample(String book, int chapter, int verse, String name) {
    }

    static final List<Sample> SAMPLES = List.of(
            new Sample("Gen", 1, 3, "Genesis 1:3"),
            new Sample("Psa", 119, 105, "Psalm 119:105"),
            new Sample("Isa", 53, 5, "Isaiah 53:5"),
            new Sample("Jhn", 3, 16, "John 3:16"),
            new Sample("1Th", 5, 16, "1 Thessalonians 5:16"));

    /** One option, as the bar lists it and the note describes it. */
    public record Option(int num, String name, String about, String pros, String cons) {
    }

    static final List<Option> ARROWS = List.of(
            new Option(1, "Edge chevrons",
                    "A tall, thin chevron at the middle of each edge of the window; pointing at it brightens it and "
                            + "shows where it goes (\"3:15\").",
                    "quiet; the classic picture of \"back\" and \"on\"", "a small target until you find it"),
            new Option(2, "Edge strips",
                    "The whole height of each edge is the link: a faint chevron in the middle, and pointing anywhere "
                            + "on the strip tints it and shows the verse, written up the strip.",
                    "a huge target: just move to the edge and click", "the strip can be clicked by accident near the edge"),
            new Option(3, "Round buttons",
                    "A round button with an arrow at the middle of each edge, the verse under it, always shown.",
                    "plain and obvious, like a photo viewer",
                    "two buttons always on screen; the page moves in a little (60 px edge)"),
            new Option(4, "Bookmark tabs",
                    "A tab sticking out from each edge like a bookmark, with the arrow and the verse written along it.",
                    "fits the book theme; says where it goes", "the page moves in a little to make room (56 px edge)"),
            new Option(5, "Page corners",
                    "The bottom corners of the window fold over like a page about to turn, with an arrow and the verse "
                            + "in each.",
                    "playful and bookish; clear of the text", "at the bottom, away from where you read"),
            new Option(6, "Peek",
                    "An arrow and the verse at each edge; pointing at it slides out a card with the first words of "
                            + "that verse, so you know where you will land.",
                    "you see what comes before and after", "the card covers part of the page while it shows"),
            new Option(7, "Long arrows",
                    "A long, thin arrow at each edge with the verse above it in small capitals, like \"previous\" and "
                            + "\"next\" in a printed book.",
                    "elegant; easy to read", "the page moves in to make room (72 px edge)"));

    static final List<Option> TOGGLES = List.of(
            new Option(1, "Title tabs",
                    "The line over the interlinear becomes the switch: \"Hebrew\" and \"Greek (LXX)\" side by side, "
                            + "the chosen one bright with the accent mark, as on the Strong's page.",
                    "the same switch as the Strong's page; right where the text is",
                    "it moves down the page with the interlinear"),
            new Option(2, "Two boxes",
                    "In the margin under 3:16, two boxes side by side, the chosen one filled, like the chart switches.",
                    "plain; always in the same place", "boxes, where the page uses lines"),
            new Option(3, "Switch",
                    "A \"Greek (LXX)\" switch at the end of the line over the interlinear, like Color Coding: on "
                            + "shows the LXX, off the Hebrew.",
                    "matches the other switches", "a switch hides that \"off\" means the Hebrew"),
            new Option(4, "Letters",
                    "Two big first letters in the margin, Hebrew א and Greek Α, each with its name under it; the "
                            + "chosen one bright.",
                    "striking; you see the two alphabets", "the letters mean little to someone who doesn't read them"),
            new Option(5, "Sliding pill",
                    "A pill in the margin with \"Hebrew\" and \"Greek\"; an accent band slides under the chosen one.",
                    "clear and modern", "a filled shape on a page of hairlines"),
            new Option(6, "First-word cards",
                    "Two small cards in the margin, each showing this verse's first word in that text (בְּרֵאשִׁית "
                            + "and Ἐν), named under it; the chosen one bright.",
                    "shows what you would switch to", "taller than the others"),
            new Option(7, "Sentence",
                    "A line under the English: \"Reading the Hebrew · Read the Greek (LXX) instead →\".",
                    "says it in plain words", "easy to miss among the text"));

    private final BibleController bible;
    private final BibleRepository repo;

    public TestShowcaseController(BibleController bible, BibleRepository repo) {
        this.bible = bible;
        this.repo = repo;
    }

    @GetMapping("/test-showcase")
    public String showcase(@RequestParam(name = "b", defaultValue = "Gen") String b,
                           @RequestParam(name = "c", defaultValue = "1") int c,
                           @RequestParam(name = "v", defaultValue = "3") int v,
                           @RequestParam(name = "text", defaultValue = "") String text,
                           @RequestParam(name = "a", defaultValue = "1") int a,
                           @RequestParam(name = "t", defaultValue = "1") int t, Model model) {
        bible.verse(b, c, v, text, model);
        Book book = (Book) model.getAttribute("book");
        int ao = a < 1 || a > ARROWS.size() ? 1 : a, to = t < 1 || t > TOGGLES.size() ? 1 : t;
        BibleRepository.VerseRef prev = (BibleRepository.VerseRef) model.getAttribute("prev");
        BibleRepository.VerseRef next = (BibleRepository.VerseRef) model.getAttribute("next");
        model.addAttribute("prevText", prev == null ? null : opening(repo.verseText(prev.book(), prev.chapter(), prev.verse()).orElse("")));
        model.addAttribute("nextText", next == null ? null : opening(repo.verseText(next.book(), next.chapter(), next.verse()).orElse("")));
        if (book.isOldTestament()) {
            List<BibleRepository.Word> hebrew = repo.words(book, c, v);
            List<BibleRepository.LxxVerse> greek = repo.lxxVerses(book, c, v);
            model.addAttribute("hebrewFirst", hebrew.isEmpty() ? "" : hebrew.get(0).original());
            model.addAttribute("greekFirst", greek.isEmpty() || greek.get(0).words().isEmpty() ? "" : greek.get(0).words().get(0).original());
        }
        model.addAttribute("a", ao);
        model.addAttribute("t", to);
        model.addAttribute("arrow", ARROWS.get(ao - 1));
        model.addAttribute("toggle", TOGGLES.get(to - 1));
        model.addAttribute("arrows", ARROWS);
        model.addAttribute("toggles", TOGGLES);
        model.addAttribute("samples", SAMPLES);
        model.addAttribute("lxxParam", Boolean.TRUE.equals(model.getAttribute("lxx")) ? "lxx" : "");
        return "test-showcase";
    }

    /** The first eight words of a verse, with "…" when there is more. */
    static String opening(String text) {
        String[] words = text.strip().split("\\s+");
        return words.length <= 8 ? text.strip() : String.join(" ", List.of(words).subList(0, 8)).replaceAll("[,;:.]$", "") + "…";
    }

    /** The page's old address. */
    @GetMapping("/colours")
    public String oldAddress() {
        return "redirect:/test-showcase";
    }
}
