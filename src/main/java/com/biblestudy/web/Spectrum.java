package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.BookGroups;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The Strong's page's chart (the user's pick "Spectrum", 2026-12-11): every book of the Testament as a column, in
 * the home page's order and grouped by its sections, each section in its home-page colour. Books where the word
 * never occurs keep their place (a dot), so the chart shows where the word is not used as well.
 */
public final class Spectrum {

    /**
     * One book's column. {@code url} is null where the word never occurs; {@code height} is 0-100 (of the tallest);
     * {@code tip} is the hover box ("Isaiah: 1", the user's wording) and {@code label} what a screen reader says
     * ("Isaiah: 1 occurrence").
     */
    public record Column(String name, String code, int count, String url, double height, boolean active,
                         String tip, String label) {
    }

    /** The room the chart leaves between sections, between columns, and for a section of one book (its name). */
    static final int SECTION_GAP = 14, COLUMN_GAP = 2, ONE_BOOK = 76;

    /**
     * The chart's widths, so every column is the same width (the user's request): {@code --cols} is the number of
     * columns that share the row, {@code --fixed} the pixels that don't (the gaps, and the sections of one book,
     * which are as wide as their name; their column sits in the middle). The CSS works out each column's width.
     */
    public static String widths(List<Section> sections) {
        int cols = 0, fixed = (sections.size() - 1) * SECTION_GAP + 1;
        for (Section s : sections) {
            int n = s.books().size();
            if (n == 1) {
                fixed += ONE_BOOK;
            } else {
                cols += n;
                fixed += (n - 1) * COLUMN_GAP;
            }
        }
        return "--cols:" + Math.max(1, cols) + ";--fixed:" + fixed + "px";
    }

    /** The most chapters in one row of the chapter chart; a longer book takes several rows. */
    static final int ROW_CHAPTERS = 50;

    /** The items in as few rows of at most {@code max} as will do, the rows as even as they can be. */
    public static <T> List<List<T>> rows(List<T> items, int max) {
        int rows = Math.max(1, (items.size() + max - 1) / max);
        int size = (items.size() + rows - 1) / rows;
        List<List<T>> out = new ArrayList<>();
        for (int i = 0; i < items.size(); i += size) {
            out.add(items.subList(i, Math.min(items.size(), i + size)));
        }
        return out;
    }

    /** The chapter chart's widths: one section of {@code chapters} equal columns, 1 px apart in a long book. */
    public static String chapterWidths(int chapters) {
        int gap = chapters > 40 ? 1 : COLUMN_GAP;
        return "--cols:" + Math.max(1, chapters) + ";--fixed:" + ((chapters - 1) * gap + 1) + "px";
    }

    /** A section of the home page ("The Law", "Pauline Epistles"), with the grammar colour the home page gives it. */
    public record Section(String title, String colour, List<Column> books) {
    }

    private Spectrum() {
    }

    /** The columns of the Old Testament (Hebrew and LXX) or the New Testament, from the book chart's bars. */
    static List<Section> of(List<ChartBar> bars, boolean oldTestament) {
        Map<String, ChartBar> byName = new LinkedHashMap<>();
        bars.forEach(b -> byName.put(b.label(), b));
        int max = Math.max(1, bars.stream().mapToInt(ChartBar::count).max().orElse(1));
        // The same colours as the home page's sections (style.css, .canon-ot / .canon-nt .division:nth-child)
        String[] colours = oldTestament
                ? new String[] {"--g-person", "--g-case", "--g-voice"}
                : new String[] {"--g-pos", "--g-tense", "--g-mood", "--g-gender", "--g-number"};
        List<BookGroups.Division> divisions = oldTestament ? BookGroups.oldTestament() : BookGroups.newTestament();
        List<Section> out = new ArrayList<>();
        for (int i = 0; i < divisions.size(); i++) {
            BookGroups.Division d = divisions.get(i);
            List<Column> books = new ArrayList<>();
            for (BookGroups.Group g : d.groups()) {
                for (BookGroups.Entry e : g.entries()) {
                    for (Book b : e.books()) {
                        ChartBar bar = byName.get(b.name());
                        int count = bar == null ? 0 : bar.count();
                        String tip = b.name() + ": " + String.format(Locale.US, "%,d", count);
                        String label = b.name() + ": " + (count == 0 ? "not used"
                                : count == 1 ? "1 occurrence" : String.format(Locale.US, "%,d occurrences", count));
                        books.add(new Column(b.name(), b.code(), count, bar == null ? null : bar.url(),
                                count == 0 ? 0 : Math.max(2, 100.0 * count / max), bar != null && bar.active(),
                                tip, label));
                    }
                }
            }
            out.add(new Section(d.title(), colours[i % colours.length], books));
        }
        return out;
    }

    /** How many books the Testament has (27, or 39). */
    static int books(List<Section> sections) {
        return sections.stream().mapToInt(s -> s.books().size()).sum();
    }
}
