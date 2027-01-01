package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.repo.BibleRepository;
import com.biblestudy.repo.WordForms;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A Strong's number: its lexicon entry, the forms the word is written in, and every place in the Bible where it
 * appears, in any form or only the picked one ({@link FormsView}).
 */
@Controller
public class StrongsController {

    static final int PAGE_SIZE = 100;

    private final BibleRepository repo;
    private final WordForms wordForms;

    public StrongsController(BibleRepository repo, WordForms wordForms) {
        this.repo = repo;
        this.wordForms = wordForms;
    }

    /**
     * A Strong's number. For a Greek number, {@code ?text=lxx} lists its verses in the LXX (Greek Old Testament)
     * instead of the New Testament; that is the default for a word the New Testament doesn't use. {@code form},
     * {@code grammar} and {@code kind} pick some of its forms ({@link StrongsLink}); {@code at} ("Jhn.3.16.5", John
     * 3:16, word 5) is the occurrence shown word by word at the top.
     */
    @GetMapping("/strongs/{number}")
    public String strongs(@PathVariable String number,
                          @RequestParam(name = "book", required = false) String bookCode,
                          @RequestParam(name = "page", defaultValue = "1") int page,
                          @RequestParam(name = "text", defaultValue = "") String text,
                          @RequestParam(name = "chapter", required = false) Integer chapterParam,
                          @RequestParam(name = "form", required = false) String form,
                          @RequestParam(name = "grammar", required = false) String grammar,
                          @RequestParam(name = "kind", required = false) String kind,
                          @RequestParam(name = "at", required = false) String at,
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
        String display = BibleRepository.displayStrongs(strongs);

        // the forms: which ones are picked, and where they occur (none for a word the text doesn't use)
        WordForms.Word word = wordForms.word(strongs, lxx ? "lxx" : null).orElse(null);
        Integer place = word == null ? null : wordForms.at(word, at).orElse(null);
        if (StrongsLink.HERE.equals(form)) {
            form = place == null ? null : word.forms().get(word.occ().get(place)[0]).spelling();
        }
        FormsView forms = word == null ? null : new FormsView(word, new StrongsLink(display, lxx, form, grammar, kind));
        StrongsLink link = forms == null ? StrongsLink.all(display, lxx) : forms.link();
        List<Integer> places = forms == null ? List.of() : forms.places(book, chapter);
        int shown = places.size();
        int pages = Math.max(1, (shown + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.min(Math.max(page, 1), pages);
        int offset = (page - 1) * PAGE_SIZE;

        model.addAttribute("strongs", strongs);
        model.addAttribute("display", display);
        model.addAttribute("hebrew", !greek);
        model.addAttribute("main", lexicon.isEmpty() ? null : lexicon.get(0));
        model.addAttribute("otherSenses", lexicon.size() > 1 ? lexicon.subList(1, lexicon.size()) : List.of());
        model.addAttribute("lxx", lxx);
        model.addAttribute("textValue", lxx ? "lxx" : null);
        model.addAttribute("ntTotal", ntTotal);
        List<BibleRepository.BookCount> byBook = forms == null ? List.of() : forms.byBook();
        model.addAttribute("total", byBook.stream().mapToInt(BibleRepository.BookCount::count).sum());
        String language = lxx || greek ? "Greek" : "Hebrew";
        List<ChartBar> bookBars = ChartBar.books(byBook, repo.wordsPerBook(lxx), book, link, language);
        List<Spectrum.Section> spectrum = Spectrum.of(bookBars, !greek || lxx);
        model.addAttribute("spectrum", spectrum);
        model.addAttribute("bookCount", bookBars.size());
        model.addAttribute("testamentBooks", Spectrum.books(spectrum));
        if (book != null) {
            List<BibleRepository.ChapterCount> byChapter =
                    forms == null ? List.of() : forms.byChapter(book);
            List<ChartBar> chapterBars = ChartBar.chapters(byChapter, repo.wordsPerChapter(lxx, book), book,
                    chapter, link, language);
            model.addAttribute("chapterBars", chapterBars);
            model.addAttribute("chapterRows", Spectrum.rows(chapterBars, Spectrum.ROW_CHAPTERS));
            model.addAttribute("usedChapters", chapterBars.stream().filter(c -> c.count() > 0).count());
            // The chapter chart takes the colour of the book's section in the book chart
            model.addAttribute("bookColour", spectrum.stream()
                    .filter(s -> s.books().stream().anyMatch(b -> b.code().equals(book.code())))
                    .map(Spectrum.Section::colour).findFirst().orElse("--acc"));
        }
        model.addAttribute("filterBook", book);
        model.addAttribute("filterChapter", chapter);
        model.addAttribute("forms", forms);
        model.addAttribute("wholeUrl", link.url()); // every book again, of the same forms
        model.addAttribute("bookUrl", book == null ? null : link.url(book, null));
        model.addAttribute("shown", shown);
        if (forms != null) {
            WordForms.Verse strip = shown == 0 ? null : forms.stripVerse(wordForms, place, book);
            model.addAttribute("strip", strip == null ? null : forms.strip(strip, wordForms.verseWords(word, strip.i())));
            model.addAttribute("entries", forms.entries(wordForms.verses(strongs, word.text(),
                    places.subList(offset, Math.min(offset + PAGE_SIZE, shown)))));
        }
        model.addAttribute("previousUrl", page > 1 ? link.url(book, chapter, page - 1, at) : null);
        model.addAttribute("nextUrl", page < pages ? link.url(book, chapter, page + 1, at) : null);
        model.addAttribute("page", page);
        model.addAttribute("pages", pages);
        model.addAttribute("shownFrom", String.format(Locale.US, "%,d", offset + 1));
        model.addAttribute("shownTo", String.format(Locale.US, "%,d", Math.min(offset + PAGE_SIZE, shown)));
        model.addAttribute("lxxTotal", lxxTotal);
        model.addAttribute("apocryphaTotal", lxxAll - lxxTotal);
        List<BibleRepository.Translation> translations = greek ? repo.lxxSources(strongs) : repo.lxxTranslations(strongs);
        model.addAttribute("lxxTranslations", translations);
        model.addAttribute("lxxMax", Math.max(1, translations.stream().mapToInt(BibleRepository.Translation::count).max().orElse(1)));
        List<BibleRepository.MoreLexicon> more = repo.moreLexicons(strongs);
        String entry = more.stream().filter(x -> x.title().startsWith("Strong's"))
                .map(BibleRepository.MoreLexicon::html).findFirst().orElse(null);
        model.addAttribute("phonetic", phonetic(entry));
        model.addAttribute("strongsEntry", withoutHead(entry));
        model.addAttribute("dictionaries", dictionaries(greek, !lexicon.isEmpty(), more));
        return "strongs";
    }

    /**
     * One tab of the dictionaries: {@code kind} "html" (a dictionary's entry), "main" (the first lexicon's entry,
     * with its other entries) or "lxx" (how the LXX translates a Hebrew word).
     */
    public record Dictionary(String name, String title, String kind, String html) {
    }

    /**
     * The dictionaries in the user's order (2026-12-11): Greek Abbott-Smith, Thayer's, then "From the Hebrew" (the
     * Hebrew words it translates in the LXX); Hebrew Brown-Driver-Briggs, then "LXX Usage" in place of the short
     * STEP entry. Strong's is not among them: it is the "Strong's Entry" at
     * the top of the page.
     */
    static List<Dictionary> dictionaries(boolean greek, boolean hasMain, List<BibleRepository.MoreLexicon> more) {
        List<Dictionary> out = new ArrayList<>();
        List<BibleRepository.MoreLexicon> rest = new ArrayList<>(more);
        rest.removeIf(x -> x.title().startsWith("Strong's")); // shown at the top of the page, as "Strong's Entry"
        if (greek) {
            if (hasMain) out.add(new Dictionary("Abbott-Smith", "Abbott-Smith's Manual Greek Lexicon", "main", null));
            take(rest, "Thayer's", "Thayer's", out);
        } else {
            take(rest, "Brown-Driver-Briggs", "Brown-Driver-Briggs", out);
        }
        rest.forEach(x -> out.add(new Dictionary(x.title(), x.title(), "html", x.html())));
        out.add(greek ? new Dictionary("From the Hebrew", "The Hebrew words it translates in the LXX", "lxx", null)
                : new Dictionary("LXX Usage", "How the LXX translates it", "lxx", null));
        return out;
    }

    private static final java.util.regex.Pattern HEAD = java.util.regex.Pattern.compile("<p class=\"def-head\">(.*?)</p>");
    private static final java.util.regex.Pattern PRON =
            java.util.regex.Pattern.compile("<span class=\"pron\"[^>]*>\\(?\\s*([^<]*?)\\s*\\)?</span>");
    private static final java.util.regex.Pattern POS = java.util.regex.Pattern.compile("<span class=\"pos\">[^<]*</span>");

    /** How Strong's says the word ("ag-ah'-pay"), from its entry's first line; null if it has none. */
    static String phonetic(String entry) {
        if (entry == null) return null;
        java.util.regex.Matcher head = HEAD.matcher(entry);
        if (!head.find()) return null;
        java.util.regex.Matcher pron = PRON.matcher(head.group(1));
        return pron.find() && !pron.group(1).isBlank() ? pron.group(1) : null;
    }

    /**
     * Strong's entry without its first line's word, transliteration and pronunciation (the top of the page shows
     * them); a Hebrew entry keeps its part of speech ("noun, masculine") on that line.
     */
    static String withoutHead(String entry) {
        if (entry == null) return null;
        java.util.regex.Matcher head = HEAD.matcher(entry);
        if (!head.find()) return entry;
        java.util.regex.Matcher pos = POS.matcher(head.group(1));
        String keep = pos.find() ? "<p class=\"def-head\">" + pos.group() + "</p>" : "";
        return entry.substring(0, head.start()) + keep + entry.substring(head.end());
    }

    private static void take(List<BibleRepository.MoreLexicon> rest, String prefix, String name, List<Dictionary> out) {
        rest.stream().filter(x -> x.title().startsWith(prefix)).findFirst().ifPresent(x -> {
            out.add(new Dictionary(name, x.title(), "html", x.html()));
            rest.remove(x);
        });
    }
}
