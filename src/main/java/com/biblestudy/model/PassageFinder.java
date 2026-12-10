package com.biblestudy.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Finds the passages where several words all appear close together: the heart of the word search.
 *
 * <p>Verses are numbered in reading order (0, 1, 2, ...), so "within 5 verses" is a difference of at most 5,
 * even across a chapter break. A passage never runs from one book into the next. With a range of 0 every
 * passage is a single verse that has all the words.
 *
 * <p>Each passage is as short as it can be: from the first verse to the last, it holds every word, and no shorter
 * stretch inside it does. Passages that share verses are joined when the joined passage still fits the range.
 */
public final class PassageFinder {

    private PassageFinder() {
    }

    /** A passage: its first and last verse, by reading-order number. */
    public record Passage(int start, int end) {
    }

    /**
     * @param terms   for each word, the reading-order numbers of the verses it appears in (any order, repeats allowed)
     * @param bookOf  the book of each verse, by reading-order number
     * @param range   how many verses apart the words may be (0: in the same verse)
     */
    public static List<Passage> find(List<int[]> terms, int[] bookOf, int range) {
        int k = terms.size();
        if (k == 0 || k > 31) {
            return List.of();
        }
        // Every verse that has any of the words, in order, with which words it has (one bit per word).
        int total = 0;
        for (int[] t : terms) {
            total += t.length;
        }
        long[] events = new long[total];
        int n = 0;
        for (int i = 0; i < k; i++) {
            for (int verse : terms.get(i)) {
                events[n++] = ((long) verse << 5) | i;
            }
        }
        Arrays.sort(events);
        int[] verses = new int[total];
        int[] masks = new int[total];
        int m = 0;
        for (long e : events) {
            int verse = (int) (e >>> 5);
            int bit = 1 << (int) (e & 31);
            if (m > 0 && verses[m - 1] == verse) {
                masks[m - 1] |= bit;
            } else {
                verses[m] = verse;
                masks[m++] = bit;
            }
        }

        // Slide a window along those verses: for each last verse, the latest first verse that still has every word.
        List<Passage> windows = new ArrayList<>();
        int[] count = new int[k];
        int have = 0;
        int left = 0;
        int lastStart = -1;
        for (int right = 0; right < m; right++) {
            for (int i = 0; i < k; i++) {
                if ((masks[right] & (1 << i)) != 0 && count[i]++ == 0) {
                    have++;
                }
            }
            if (have < k) {
                continue;
            }
            while (canDrop(masks[left], count, k)) {
                for (int i = 0; i < k; i++) {
                    if ((masks[left] & (1 << i)) != 0) {
                        count[i]--;
                    }
                }
                left++;
            }
            int start = verses[left];
            int end = verses[right];
            // A window with the same first verse as the one before only adds verses to it: not the shortest.
            if (start != lastStart && end - start <= range && bookOf[start] == bookOf[end]) {
                windows.add(new Passage(start, end));
            }
            lastStart = start;
        }

        // Join windows that share verses, as long as the joined passage still fits the range.
        List<Passage> out = new ArrayList<>();
        for (Passage w : windows) {
            if (!out.isEmpty()) {
                Passage last = out.get(out.size() - 1);
                int end = Math.max(last.end(), w.end());
                if (w.start() <= last.end() && end - last.start() <= range) {
                    out.set(out.size() - 1, new Passage(last.start(), end));
                    continue;
                }
            }
            out.add(w);
        }
        return out;
    }

    /** True if every word in the verse also appears later in the window, so the verse can be left out. */
    private static boolean canDrop(int mask, int[] count, int k) {
        for (int i = 0; i < k; i++) {
            if ((mask & (1 << i)) != 0 && count[i] < 2) {
                return false;
            }
        }
        return true;
    }
}
