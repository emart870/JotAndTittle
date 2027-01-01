package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.model.BookGroups;
import com.biblestudy.model.BookTitles;
import com.biblestudy.model.ChapterSummary;
import com.biblestudy.model.WordCounts;
import com.biblestudy.repo.BibleRepository;
import com.biblestudy.repo.NotesStore;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Home page, search box, book and chapter lists, and the interlinear verse page. */
@Controller
public class BibleController {

    /** How many words the "Most used words" chart shows on a book page and on a chapter page. */
    static final int BOOK_WORDS = 20;

    private final BibleRepository repo;
    private final NotesStore notes;
    private final NoteViews noteViews;
    private final CrossRefViews crossRefs;

    public BibleController(BibleRepository repo, NotesStore notes, NoteViews noteViews, CrossRefViews crossRefs) {
        this.repo = repo;
        this.notes = notes;
        this.noteViews = noteViews;
        this.crossRefs = crossRefs;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("oldTestament", BookGroups.oldTestament());
        model.addAttribute("newTestament", BookGroups.newTestament());
        model.addAttribute("titles", BookTitles.byCode());   // each book's name in Hebrew or Greek, on its tile
        return "index";
    }

    /**
     * The search box (the user's rules, 2026-12-11):
     * <ul>
     *   <li>one Strong's number, G or H with the number right after it ("G26", "H430"): its page;</li>
     *   <li>several Strong's numbers ("G26 G4102"): the word search, for the verses that have them all (0 verses apart);</li>
     *   <li>anything in quotes ("“living water”"): the English search, for the verses with those words;</li>
     *   <li>anything else: a book, chapter or verse, forgiving spelling and spaces ("Jhon3" is John 3).</li>
     * </ul>
     */
    @GetMapping("/search")
    public String search(@RequestParam(name = "q", defaultValue = "") String q, Model model) {
        String text = q.strip();
        if (text.isEmpty()) {
            return "redirect:/";
        }
        Optional<String> strongs = BibleRepository.normalizeStrongs(text);
        if (strongs.isPresent()) {
            return "redirect:/strongs/" + BibleRepository.displayStrongs(strongs.get());
        }
        WordSearchController.Query several = WordSearchController.parse(text);
        if (!several.strongs().isEmpty() && several.invalid().isEmpty()) {
            if (several.strongs().size() == 1) {   // the same number twice
                return "redirect:/strongs/" + BibleRepository.displayStrongs(several.strongs().get(0));
            }
            return "redirect:/word-search?q=" + String.join("+",
                    several.strongs().stream().map(BibleRepository::displayStrongs).toList()) + "&range=0";
        }
        if (text.matches(".*[\"“”].*")) {
            return "redirect:/english-search?q=" + URLEncoder.encode(text, StandardCharsets.UTF_8);
        }
        Optional<Books.Reference> ref = Books.parseLooseReference(text);
        if (ref.isPresent()) {
            Books.Reference r = ref.get();
            Book b = r.book();
            if (r.chapter() == null) {
                return "redirect:/book/" + b.code();
            }
            int chapters = repo.chapterCount(b);
            if (chapters == 1 && r.verse() == null && r.chapter() > 1) {
                // A book of one chapter: "Jude 5" is verse 5
                r = new Books.Reference(b, 1, r.chapter());
            }
            if (r.chapter() < 1 || r.chapter() > chapters) {
                return notFound(model, text, b.name() + (chapters == 1 ? " has only 1 chapter." : " has " + chapters + " chapters."));
            }
            if (r.verse() == null) {
                return "redirect:/chapter/" + b.code() + "/" + r.chapter();
            }
            if (!repo.verseExists(b, r.chapter(), r.verse())) {
                return notFound(model, text, b.name() + " " + r.chapter() + " has no verse " + r.verse() + ".");
            }
            return "redirect:/verse/" + b.code() + "/" + r.chapter() + "/" + r.verse();
        }
        return notFound(model, text, "Couldn't find a book called “" + text + "”.");
    }

    /** The home page with what went wrong, and a link to look for the words in the verses instead. */
    private String notFound(Model model, String text, String error) {
        model.addAttribute("error", error);
        model.addAttribute("phrase", "“" + text + "”");
        model.addAttribute("phraseUrl", "/english-search?q=" + URLEncoder.encode("\"" + text + "\"", StandardCharsets.UTF_8));
        return home(model);
    }

    @GetMapping("/book/{book}")
    public String book(@PathVariable String book, Model model) {
        Book b = findBook(book);
        List<ChapterSummary> chapters = repo.chapterSummaries(b);
        model.addAttribute("book", b);
        model.addAttribute("groups", ChapterSummary.inTens(chapters));
        model.addAttribute("topWords", WordCounts.top(repo.bookWords(b), BOOK_WORDS));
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
        // each verse word by word, with your cross-references as lettered footnotes (CrossRefViews)
        model.addAttribute("rows", crossRefs.rows(b, chapter, verses));
        model.addAttribute("nameLen", nameLen(b));
        // The previous and next chapter, in the page's bottom corners; past either end of the book, the chapter of
        // the book before or after it, in the home page's order (as the verse page's corners go)
        model.addAttribute("prev", chapter > 1 ? new ChapterRef(b, chapter - 1)
                : repo.previousVerse(b, chapter, verses.get(0).verse()).map(v -> new ChapterRef(v.book(), v.chapter())).orElse(null));
        model.addAttribute("next", chapter < chapters ? new ChapterRef(b, chapter + 1)
                : repo.nextVerse(b, chapter, verses.get(verses.size() - 1).verse()).map(v -> new ChapterRef(v.book(), v.chapter())).orElse(null));
        return "chapter";
    }

    /** A chapter to go to from a page corner (shown as the full book name over the chapter number). */
    public record ChapterRef(Book book, int chapter) {
        public String url() {
            return "/chapter/" + book.code() + "/" + chapter;
        }

        public String label() {
            return book.name() + " " + chapter;
        }
    }

    /** Letters in the longest word of a book's name: the margin sets a long name smaller, so it fits its column. */
    static int nameLen(Book b) {
        return java.util.Arrays.stream(b.name().split(" ")).mapToInt(String::length).max().orElse(1);
    }

    /**
     * The interlinear verse page. Old Testament verses show the Hebrew by default; {@code ?text=lxx} shows the
     * Greek Old Testament (LXX) instead.
     */
    @GetMapping("/verse/{book}/{chapter}/{verse}")
    public String verse(@PathVariable String book, @PathVariable int chapter, @PathVariable int verse,
                        @RequestParam(name = "text", defaultValue = "") String text, Model model) {
        verseModel(book, chapter, verse, text, model);
        return "verse";
    }

    /** Everything the verse page shows (a /test-showcase round can use it to try another layout of the same page). */
    public void verseModel(String book, int chapter, int verse, String text, Model model) {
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
        model.addAttribute("nameLen", nameLen(b));
        model.addAttribute("english", repo.verseText(b, chapter, verse).orElse(null));
        model.addAttribute("lxx", lxx);
        model.addAttribute("textParam", lxx ? "?text=lxx" : "");
        // How often each word occurs (in the LXX for LXX words), for the note on the selected word
        Map<String, Integer> counts = new HashMap<>();
        if (lxx) {
            List<BibleRepository.LxxVerse> lxxVerses = repo.lxxVerses(b, chapter, verse);
            model.addAttribute("lxxVerses", lxxVerses);
            for (BibleRepository.LxxVerse v : lxxVerses) {
                count(v.words(), counts, true);
            }
        } else {
            List<BibleRepository.Word> words = repo.words(b, chapter, verse);
            model.addAttribute("words", words);
            count(words, counts, false);
            // The verses around it, in English, each on its own line as on the chapter page, with your
            // cross-references lettered as there (user's request, 2026-12-12)
            model.addAttribute("rows", crossRefs.around(b, chapter, verse));
            model.addAttribute("around", verse);
        }
        model.addAttribute("counts", counts);
        // Your notes on the verse, from the notes folder (NotesStore), and where that folder is
        // (with a line break in front: a browser drops the first line break of a text box, so a note's own stays)
        String note = notes.get(b, chapter, verse);
        model.addAttribute("note", "\n" + note);
        // ... and as shown outside the box: formatted, with its links, and the notes it is linked with
        model.addAttribute("noteView", noteViews.view(b, chapter, verse, note));
        model.addAttribute("notesPlace", notes.place());
        model.addAttribute("notesFolder", notes.folder().toString());
        model.addAttribute("prev", repo.previousVerse(b, chapter, verse).orElse(null));
        model.addAttribute("next", repo.nextVerse(b, chapter, verse).orElse(null));
    }

    private void count(List<BibleRepository.Word> words, Map<String, Integer> counts, boolean lxx) {
        for (BibleRepository.Word w : words) {
            if (w.main() != null) {
                counts.computeIfAbsent(w.main().display(), k -> lxx
                        ? repo.lxxOccurrenceCount(w.main().strongs()) : repo.occurrenceCount(w.main().strongs()));
            }
        }
    }

    private static Book findBook(String text) {
        return Books.find(text).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown book: " + text));
    }
}
