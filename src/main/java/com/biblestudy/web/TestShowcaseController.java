package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.repo.BibleRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * The test showcase (/test-showcase), a page for trying out options side by side before one goes into the app.
 *
 * <p>Round of 2026-12-11: fifteen features of note-taking apps (Bear, Obsidian, Notion, Apple Notes, OneNote, Logos,
 * Olive Tree, Readwise), each shown working on "Your notes" for John 3:16, for the user to pick which go into the
 * verse page's notes. Empty between rounds; earlier rounds are in git history.
 */
@Controller
public class TestShowcaseController {

    private final BibleRepository repo;

    public TestShowcaseController(BibleRepository repo) {
        this.repo = repo;
    }

    /** One feature, as its section describes it. */
    public record Feature(int num, String name, String seenIn, String about, String pros, String cons) {
    }

    static final List<Feature> FEATURES = List.of(
            new Feature(1, "Formatting", "Bear, Obsidian, Apple Notes",
                    "Bold, italics, lists and quotes, from small buttons over the note or the usual keys (Ctrl+B, Ctrl+I).",
                    "notes are easier to skim later", "a toolbar over the lined paper; the plain look is part of its charm"),
            new Feature(2, "Checklists", "Apple Notes, Notion",
                    "Lines with a box to tick: things to look up or read next. A ticked line is struck through.",
                    "turns a study into steps you can finish", "more for tasks than for thoughts"),
            new Feature(3, "Tags", "Bear, Logos, Olive Tree",
                    "Words like #love or #promises on a note. Click one to see every verse you gave the same tag.",
                    "gathers a topic from all over the Bible", "only as good as your habit of tagging"),
            new Feature(4, "Verse links", "Obsidian, Roam, Logos",
                    "Write \"Numbers 21:9\" and it becomes a link. Under the note, the other notes that mention this verse.",
                    "connects verses the way cross-references do, but your own",
                    "needs the reference written out in full"),
            new Feature(5, "Strong's links", "Logos",
                    "Write a Strong's number such as G25 and it becomes a link; pointing at it shows the word and its meaning.",
                    "ties your thoughts to the original word", "only for people who use the numbers"),
            new Feature(6, "Highlights", "Olive Tree, Logos, YouVersion",
                    "Select words in the English verse, then pick a highlighter. Each colour has a name, so it still "
                            + "reads without colour.",
                    "marks the words that matter right in the text", "colours to keep consistent across verses"),
            new Feature(7, "Callouts", "Obsidian, Notion",
                    "Set a paragraph apart as a Question, an Insight or a Prayer, with its name over it and a bar down its side.",
                    "questions and prayers are easy to find again", "a little more to choose while writing"),
            new Feature(8, "Quote the word", "Logos, Readwise",
                    "A button on \"On this word\" adds the word, its sound, its meaning and its grammar to your notes.",
                    "no copying the Greek or Hebrew by hand", "the note can fill with quotes instead of thoughts"),
            new Feature(9, "Study templates", "OneNote, Obsidian",
                    "Start an empty note from a pattern: Observe / Interpret / Apply, the SOAP method, or Who / What / "
                            + "Why questions.",
                    "a good start for a structured study", "an empty page can feel freer"),
            new Feature(10, "Version history", "OneNote, Notion, Google Docs",
                    "Earlier versions of the note, by day. Read one, and bring it back if you deleted something you wanted.",
                    "nothing is ever lost by accident", "kept versions take a little space in OneDrive"),
            new Feature(11, "Focus mode", "Bear, iA Writer",
                    "One button hides the interlinear and the word's note, so the verse and your notes fill the screen.",
                    "room to write at length", "one more thing to switch back"),
            new Feature(12, "Search your notes", "Obsidian, Notion, Apple Notes",
                    "Type a word to find it in all your notes, with the verse and the line it is in.",
                    "find that thought you had months ago", "needs a My Notes page or a search box"),
            new Feature(13, "Note marks", "Logos, Olive Tree",
                    "On a chapter, a small pen by each verse you wrote on; pointing at it shows the note's first line.",
                    "see where you have studied at a glance", "a few marks in a clean list"),
            new Feature(14, "Daily journal", "Obsidian, Day One",
                    "A note for each day, with the verses you read that day listed at the top.",
                    "a diary of your study over time", "a second kind of note beside the verse notes"),
            new Feature(15, "Look back", "Readwise, Day One",
                    "The home page shows one of your older notes (\"3 months ago\") to read again.",
                    "old insights come back to you", "only useful once you have many notes"));

    @GetMapping("/test-showcase")
    public String showcase(Model model) {
        Book john = Books.find("Jhn").orElseThrow();
        model.addAttribute("features", FEATURES);
        model.addAttribute("verses", repo.chapter(john, 3).stream()
                .filter(v -> v.verse() >= 14 && v.verse() <= 18).toList());
        model.addAttribute("verse16", repo.verseText(john, 3, 16).orElse(""));
        model.addAttribute("today", LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)));
        return "test-showcase";
    }

    /** The page's old address. */
    @GetMapping("/colours")
    public String oldAddress() {
        return "redirect:/test-showcase";
    }
}
