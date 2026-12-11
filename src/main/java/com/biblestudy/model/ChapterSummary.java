package com.biblestudy.model;

import java.util.ArrayList;
import java.util.List;

/**
 * One chapter on a book page: its number, how many verses it has, and how it begins (its first ten words).
 *
 * @param opening the first ten words of its first verse, with "…" when there is more
 */
public record ChapterSummary(int number, int verses, String opening) {

    /** A summary from the chapter's first verse. */
    public static ChapterSummary of(int number, int verses, String firstVerse) {
        return new ChapterSummary(number, verses, opening(firstVerse));
    }

    /** The first ten words of a verse, with "…" when there is more (a comma or full stop before it dropped). */
    static String opening(String text) {
        String[] words = text.strip().split("\\s+");
        if (words.length <= 10) return text.strip();
        return String.join(" ", List.of(words).subList(0, 10)).replaceAll("[,;:.]$", "") + "…";
    }

    /** A run of up to ten chapters (1–10, 11–20 …), as the book page groups them. */
    public record Group(int first, int last, List<ChapterSummary> chapters) {

        public String label() {
            return first == last ? String.valueOf(first) : first + "–" + last;
        }
    }

    /** The chapters in groups of ten. */
    public static List<Group> inTens(List<ChapterSummary> chapters) {
        List<Group> groups = new ArrayList<>();
        for (int i = 0; i < chapters.size(); i += 10) {
            List<ChapterSummary> part = List.copyOf(chapters.subList(i, Math.min(i + 10, chapters.size())));
            groups.add(new Group(part.get(0).number(), part.get(part.size() - 1).number(), part));
        }
        return groups;
    }
}
