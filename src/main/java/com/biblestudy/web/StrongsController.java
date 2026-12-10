package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.repo.BibleRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** A Strong's number: its lexicon entry and every verse in the Bible where the word appears. */
@Controller
public class StrongsController {

    static final int PAGE_SIZE = 100;

    private final BibleRepository repo;

    public StrongsController(BibleRepository repo) {
        this.repo = repo;
    }

    /**
     * A Strong's number. For a Greek number, {@code ?text=lxx} lists its verses in the LXX (Greek Old Testament)
     * instead of the New Testament; that is the default for a word the New Testament doesn't use.
     */
    @GetMapping("/strongs/{number}")
    public String strongs(@PathVariable String number,
                          @RequestParam(name = "book", required = false) String bookCode,
                          @RequestParam(name = "page", defaultValue = "1") int page,
                          @RequestParam(name = "text", defaultValue = "") String text,
                          @RequestParam(name = "chapter", required = false) Integer chapterParam,
                          Model model) {
        String strongs = BibleRepository.normalizeStrongs(number).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Not a Strong's number: " + number));
        Book book = bookCode == null || bookCode.isBlank() ? null : Books.find(bookCode).orElse(null);
        boolean greek = strongs.startsWith("G");

        List<BibleRepository.LexiconEntry> lexicon = repo.lexicon(strongs);
        int ntTotal = repo.occurrenceCount(strongs);
        int lxxTotal = greek ? repo.lxxOccurrenceCount(strongs) : 0;
        int lxxAll = greek ? repo.lxxCount(strongs) : 0;
        if (lexicon.isEmpty() && ntTotal == 0 && lxxAll == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    BibleRepository.displayStrongs(strongs) + " is not in the lexicon");
        }
        boolean lxx = greek && lxxTotal > 0 && (text.equalsIgnoreCase("lxx") || ntTotal == 0);

        Integer chapter = book == null || chapterParam == null || chapterParam < 1 ? null : chapterParam;
        int verses = lxx ? repo.lxxVerseCount(strongs, book, chapter) : repo.verseCount(strongs, book, chapter);
        int pages = Math.max(1, (verses + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.min(Math.max(page, 1), pages);
        int offset = (page - 1) * PAGE_SIZE;

        model.addAttribute("strongs", strongs);
        model.addAttribute("display", BibleRepository.displayStrongs(strongs));
        model.addAttribute("hebrew", !greek);
        model.addAttribute("main", lexicon.isEmpty() ? null : lexicon.get(0));
        model.addAttribute("otherSenses", lexicon.size() > 1 ? lexicon.subList(1, lexicon.size()) : List.of());
        model.addAttribute("moreLexicons", repo.moreLexicons(strongs));
        model.addAttribute("lxx", lxx);
        model.addAttribute("textValue", lxx ? "lxx" : null);
        model.addAttribute("ntTotal", ntTotal);
        model.addAttribute("total", lxx ? lxxTotal : ntTotal);
        String display = BibleRepository.displayStrongs(strongs);
        String language = lxx || greek ? "Greek" : "Hebrew";
        List<BibleRepository.BookCount> byBook = lxx ? repo.lxxCountsByBook(strongs) : repo.countsByBook(strongs);
        model.addAttribute("bookBars", ChartBar.books(byBook, repo.wordsPerBook(lxx), book, display, lxx, language));
        if (book != null) {
            List<BibleRepository.ChapterCount> byChapter =
                    lxx ? repo.lxxCountsByChapter(strongs, book) : repo.countsByChapter(strongs, book);
            model.addAttribute("chapterBars", ChartBar.chapters(byChapter, repo.wordsPerChapter(lxx, book), book,
                    chapter, display, lxx, language));
        }
        model.addAttribute("filterBook", book);
        model.addAttribute("filterChapter", chapter);
        model.addAttribute("verseCount", verses);
        model.addAttribute("occurrences", lxx
                ? repo.lxxOccurrences(strongs, book, chapter, PAGE_SIZE, offset)
                : repo.occurrences(strongs, book, chapter, PAGE_SIZE, offset));
        model.addAttribute("page", page);
        model.addAttribute("pages", pages);
        model.addAttribute("lxxTotal", lxxTotal);
        model.addAttribute("apocryphaTotal", lxxAll - lxxTotal);
        model.addAttribute("lxxTranslations", greek ? repo.lxxSources(strongs) : repo.lxxTranslations(strongs));
        return "strongs";
    }
}
