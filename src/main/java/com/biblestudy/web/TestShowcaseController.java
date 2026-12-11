package com.biblestudy.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * The test showcase (/test-showcase), a page for trying out options side by side before one goes into the app.
 *
 * <p>Round of 2026-12-11: seven ways to show that the Strong's page's chapter chart comes from the book column that
 * was picked (the user's idea, an upside-down funnel from the column to the chart, and six others), with a sample
 * word and book's real data ({@code s}, an index into {@link #SAMPLES}); {@code o} picks the option. The shapes
 * that join the two charts are drawn by a small script from where the picked column is. Empty between rounds;
 * earlier rounds are in git history.
 */
@Controller
public class TestShowcaseController {

    /** A word and a book to try on: a column near the left, the middle, the right, alone in its section, a long book. */
    public record Sample(String number, String book, String name) {
    }

    static final List<Sample> SAMPLES = List.of(
            new Sample("G26", "Jhn", "G26 · John"),
            new Sample("G26", "1Co", "G26 · 1 Corinthians"),
            new Sample("G3056", "Act", "G3056 · Acts"),
            new Sample("G26", "Rev", "G26 · Revelation"),
            new Sample("H2617", "Gen", "H2617 · Genesis"),
            new Sample("H430", "Psa", "H430 · Psalms"));

    /** One option, as the margin lists it and the note above it describes it. */
    public record Option(int num, String name, String about, String pros, String cons) {
    }

    static final List<Option> OPTIONS = List.of(
            new Option(1, "Funnel",
                    "Your idea: an upside-down funnel, in the book's colour, from the foot of the picked column down "
                            + "to the chapter chart, its wide end enclosing the chart.",
                    "unmistakable: the chart pours out of that one column",
                    "a large shape on a page of hairlines; crosses the section names under the column"),
            new Option(2, "Zoom lines",
                    "Two thin lines from the picked column's edges to the chapter chart's corners, which has a hairline "
                            + "frame, like an enlarged detail on a map.",
                    "the same idea as the funnel, drawn lightly", "thin lines are easy to miss"),
            new Option(3, "Folder tab",
                    "The picked column and the chapter chart share one tinted shape, like a folder's tab and its folder.",
                    "a familiar picture of \"this belongs to that\"", "a tinted panel, where the page uses lines"),
            new Option(4, "Pointer",
                    "The chapter chart has a line in the book's colour along its top, with a small triangle pointing up "
                            + "at the picked column, like a speech bubble.",
                    "small and clear; a common pattern", "the pointer is far from the column when there is room between"),
            new Option(5, "Connector",
                    "A thin line in the book's colour runs from the foot of the picked column, down and across, to a "
                            + "dot at the start of the chapter chart's heading.",
                    "links the column to the heading that names it", "a line that bends can look like a diagram"),
            new Option(6, "Markers",
                    "No shape between them: a small triangle under the picked column, and the same column, small, at "
                            + "the start of the chapter chart's heading (\"Jhn 7\" in its colour).",
                    "light; matches the column to the heading by shape, colour and name",
                    "you join the two in your head"),
            new Option(7, "Path in the heading",
                    "The chapter chart's heading says where it comes from: \"New Testament › The Gospels › John\", the "
                            + "first part a link back to every book.",
                    "says it in words; doubles as a way back", "no picture of the link"));

    private final StrongsController strongs;

    public TestShowcaseController(StrongsController strongs) {
        this.strongs = strongs;
    }

    @GetMapping("/test-showcase")
    public String showcase(@RequestParam(name = "s", defaultValue = "0") int s,
                           @RequestParam(name = "o", defaultValue = "1") int o, Model model) {
        int opt = o < 1 || o > OPTIONS.size() ? 1 : o;
        int si = s < 0 || s >= SAMPLES.size() ? 0 : s;
        Sample sample = SAMPLES.get(si);
        strongs.fill(sample.number(), sample.book(), 1, "", null, model);

        @SuppressWarnings("unchecked")
        List<Spectrum.Section> spectrum = (List<Spectrum.Section>) model.getAttribute("spectrum");
        Spectrum.Section section = spectrum.stream().filter(x -> x.books().stream().anyMatch(Spectrum.Column::active))
                .findFirst().orElseThrow();
        Spectrum.Column column = section.books().stream().filter(Spectrum.Column::active).findFirst().orElseThrow();
        model.addAttribute("section", section.title());
        model.addAttribute("column", column);
        model.addAttribute("si", si);
        model.addAttribute("o", opt);
        model.addAttribute("option", OPTIONS.get(opt - 1));
        model.addAttribute("options", OPTIONS);
        model.addAttribute("samples", SAMPLES);
        return "test-showcase";
    }

    /** The page's old address. */
    @GetMapping("/colours")
    public String oldAddress() {
        return "redirect:/test-showcase";
    }
}
