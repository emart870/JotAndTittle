package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.model.BookGroups;
import com.biblestudy.repo.BibleRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

/** Home page, search box, book and chapter lists, and the interlinear verse page. */
@Controller
public class BibleController {

    private final BibleRepository repo;

    public BibleController(BibleRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("oldTestament", BookGroups.oldTestament());
        model.addAttribute("newTestament", BookGroups.newTestament());
        return "index";
    }

    /**
     * The search box: a reference ("John 3:16", "Gen 1", "Ruth") or a Strong's number ("G26", "H430"). Several
     * Strong's numbers ("G100 G200") go to the word search, which finds the verses that have them all.
     */
    @GetMapping("/search")
    public String search(@RequestParam(name = "q", defaultValue = "") String q, Model model) {
        Optional<String> strongs = BibleRepository.normalizeStrongs(q);
        if (strongs.isPresent()) {
            return "redirect:/strongs/" + BibleRepository.displayStrongs(strongs.get());
        }
        WordSearchController.Query several = WordSearchController.parse(q);
        if (several.strongs().size() > 1 && several.invalid().isEmpty()) {
            return "redirect:/word-search?q=" + String.join("+",
                    several.strongs().stream().map(BibleRepository::displayStrongs).toList());
        }
        Optional<Books.Reference> ref = Books.parseReference(q);
        if (ref.isPresent()) {
            Books.Reference r = ref.get();
            if (r.chapter() == null) {
                return "redirect:/book/" + r.book().code();
            }
            if (r.verse() == null) {
                return "redirect:/chapter/" + r.book().code() + "/" + r.chapter();
            }
            return "redirect:/verse/" + r.book().code() + "/" + r.chapter() + "/" + r.verse();
        }
        model.addAttribute("error", "Couldn't find \"" + q + "\". Try something like John 3:16, Gen 1, or G26.");
        return home(model);
    }

    @GetMapping("/book/{book}")
    public String book(@PathVariable String book, Model model) {
        Book b = findBook(book);
        model.addAttribute("book", b);
        model.addAttribute("chapters", java.util.stream.IntStream.rangeClosed(1, repo.chapterCount(b)).boxed().toList());
        return "book";
    }

    @GetMapping("/chapter/{book}/{chapter}")
    public String chapter(@PathVariable String book, @PathVariable int chapter, Model model) {
        Book b = findBook(book);
        List<BibleRepository.VerseText> verses = repo.chapter(b, chapter);
        if (verses.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, b.name() + " has no chapter " + chapter);
        }
        int chapters = repo.chapterCount(b);
        model.addAttribute("book", b);
        model.addAttribute("chapter", chapter);
        model.addAttribute("verses", verses);
        model.addAttribute("prevChapter", chapter > 1 ? chapter - 1 : null);
        model.addAttribute("nextChapter", chapter < chapters ? chapter + 1 : null);
        return "chapter";
    }

    /**
     * The interlinear verse page. Old Testament verses show the Hebrew by default; {@code ?text=lxx} shows the
     * Greek Old Testament (LXX) instead.
     */
    @GetMapping("/verse/{book}/{chapter}/{verse}")
    public String verse(@PathVariable String book, @PathVariable int chapter, @PathVariable int verse,
                        @RequestParam(name = "text", defaultValue = "") String text, Model model) {
        Book b = findBook(book);
        if (!repo.verseExists(b, chapter, verse)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    b.name() + " " + chapter + ":" + verse + " was not found");
        }
        boolean lxx = b.isOldTestament() && text.equalsIgnoreCase("lxx");
        model.addAttribute("book", b);
        model.addAttribute("chapter", chapter);
        model.addAttribute("verse", verse);
        model.addAttribute("ref", new BibleRepository.VerseRef(b, chapter, verse));
        model.addAttribute("english", repo.verseText(b, chapter, verse).orElse(null));
        model.addAttribute("lxx", lxx);
        model.addAttribute("textParam", lxx ? "?text=lxx" : "");
        if (lxx) {
            List<BibleRepository.LxxVerse> lxxVerses = repo.lxxVerses(b, chapter, verse);
            model.addAttribute("lxxVerses", lxxVerses);
        } else {
            model.addAttribute("words", repo.words(b, chapter, verse));
        }
        model.addAttribute("prev", repo.previousVerse(b, chapter, verse).orElse(null));
        model.addAttribute("next", repo.nextVerse(b, chapter, verse).orElse(null));
        return "verse";
    }

    private static Book findBook(String text) {
        return Books.find(text).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown book: " + text));
    }
}
