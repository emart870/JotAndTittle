package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.model.PassageFinder;
import com.biblestudy.repo.BibleRepository;
import com.biblestudy.repo.WordSearchRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The word search (/word-search): verses where several Strong's numbers appear together, or passages where they
 * appear within a few verses of each other. Greek numbers search the New Testament and the LXX (Greek Old
 * Testament); Hebrew numbers search the Hebrew Old Testament. Reached from the menu in the header, from the main
 * search box when it gets more than one Strong's number, and from the words ticked on a verse page.
 */
@Controller
public class WordSearchController {

    /** The most words in one search. */
    static final int MAX_TERMS = 8;
    /** The widest range, in verses. */
    static final int MAX_RANGE = 20;
    static final int PAGE_SIZE = 50;

    private final WordSearchRepository search;

    public WordSearchController(WordSearchRepository search) {
        this.search = search;
    }

    /** What was typed: the Strong's numbers in it (stored form, each once, in order) and anything that isn't one. */
    public record Query(List<String> strongs, List<String> invalid) {
    }

    /** Reads "G100 G200", "g100, g200", "H430 and H3068"... */
    public static Query parse(String text) {
        List<String> strongs = new ArrayList<>();
        List<String> invalid = new ArrayList<>();
        for (String token : text == null ? new String[0] : text.trim().split("[\\s,;+&/]+")) {
            if (token.isEmpty() || token.equalsIgnoreCase("and")) {
                continue;
            }
            Optional<String> s = BibleRepository.normalizeStrongs(token);
            if (s.isEmpty()) {
                invalid.add(token);
            } else if (!strongs.contains(s.get())) {
                strongs.add(s.get());
            }
        }
        return new Query(strongs, invalid);
    }

    /** "5", " 5 ", "" (0), "-3" (0), "99" (the widest range). */
    static int parseRange(String text) {
        try {
            return Math.max(0, Math.min(MAX_RANGE, Integer.parseInt(text.trim())));
        } catch (NumberFormatException | NullPointerException e) {
            return 0;
        }
    }

    @GetMapping("/word-search")
    public String wordSearch(@RequestParam(name = "q", defaultValue = "") String q,
                             @RequestParam(name = "range", defaultValue = "0") String rangeText,
                             @RequestParam(name = "text", defaultValue = "") String text,
                             @RequestParam(name = "page", defaultValue = "1") int page,
                             @RequestParam(name = "book", required = false) String bookCode,
                             Model model) {
        int range = parseRange(rangeText);
        Query parsed = parse(q);
        model.addAttribute("q", q.trim());
        model.addAttribute("range", range);
        model.addAttribute("maxRange", MAX_RANGE);
        if (q.isBlank()) {
            return "word-search";
        }
        if (!parsed.invalid().isEmpty()) {
            model.addAttribute("error", "“" + String.join("”, “", parsed.invalid())
                    + (parsed.invalid().size() == 1 ? "” isn't a Strong's number." : "” aren't Strong's numbers.")
                    + " Use numbers like G26 (Greek) or H430 (Hebrew).");
            return "word-search";
        }
        List<String> strongs = parsed.strongs();
        if (strongs.isEmpty()) {
            model.addAttribute("error", "Enter Strong's numbers like G26 (Greek) or H430 (Hebrew).");
            return "word-search";
        }
        boolean hebrew = strongs.get(0).startsWith("H");
        if (strongs.stream().anyMatch(s -> s.startsWith("H") != hebrew)) {
            model.addAttribute("error", "Search Greek numbers (G) or Hebrew numbers (H), not both: Hebrew words are"
                    + " in the Old Testament and Greek words in the New Testament and the LXX, so they never share a verse.");
            return "word-search";
        }
        if (strongs.size() > MAX_TERMS) {
            model.addAttribute("error", "Search up to " + MAX_TERMS + " words at a time.");
            return "word-search";
        }

        // Greek: the New Testament and the LXX, each with its own count; open the one asked for, or the one with results.
        WordSearchRepository.Found nt = search.find(strongs, false, range);
        WordSearchRepository.Found lxxFound = hebrew ? null : search.find(strongs, true, range);
        boolean lxx = !hebrew && (text.equalsIgnoreCase("lxx")
                || (!text.equalsIgnoreCase("nt") && nt.passages().isEmpty() && !lxxFound.passages().isEmpty()));
        WordSearchRepository.Found found = lxx ? lxxFound : nt;

        List<WordSearchRepository.Term> terms = new ArrayList<>();
        for (int i = 0; i < strongs.size(); i++) {
            terms.add(search.term(strongs.get(i), i));
        }
        // The chart of matches per book; clicking a book lists only its matches.
        String query = String.join(" ", terms.stream().map(WordSearchRepository.Term::display).toList());
        String textValue = hebrew ? null : lxx ? "lxx" : "nt";
        Book asked = bookCode == null || bookCode.isBlank() ? null : Books.find(bookCode).orElse(null);
        List<WordSearchRepository.BookMatches> byBook = search.byBook(found.passages(), lxx);
        // A book with no matches (an old link, or the other text's tab) shows all books.
        Book book = asked != null && byBook.stream().anyMatch(b -> b.book().id() == asked.id()) ? asked : null;
        model.addAttribute("bookBars", ChartBar.matches(byBook, book,
                b -> url(query, range, textValue, b)));
        model.addAttribute("filterBook", book);
        model.addAttribute("allBooksUrl", url(query, range, textValue, null));

        List<PassageFinder.Passage> all = book == null ? found.passages() : search.inBook(found.passages(), lxx, book);
        int pages = Math.max(1, (all.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.min(Math.max(page, 1), pages);
        List<PassageFinder.Passage> shown = all.subList((page - 1) * PAGE_SIZE, Math.min(all.size(), page * PAGE_SIZE));

        model.addAttribute("terms", terms);
        model.addAttribute("verseCounts", found.verseCounts());
        model.addAttribute("hebrew", hebrew);
        model.addAttribute("lxx", lxx);
        model.addAttribute("ntCount", nt.passages().size());
        model.addAttribute("lxxCount", lxxFound == null ? 0 : lxxFound.passages().size());
        model.addAttribute("total", found.passages().size());
        model.addAttribute("shownTotal", all.size());
        model.addAttribute("passages", search.show(shown, strongs, lxx));
        model.addAttribute("page", page);
        model.addAttribute("pages", pages);
        model.addAttribute("query", query);
        model.addAttribute("textValue", textValue);
        return "word-search";
    }

    /** The word search for these words, in one book or (null) all. */
    static String url(String query, int range, String text, Book book) {
        return "/word-search?q=" + query.replace(' ', '+') + "&range=" + range + (text == null ? "" : "&text=" + text)
                + (book == null ? "" : "&book=" + book.code()) + "#concordance";
    }
}
