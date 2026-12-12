package com.biblestudy.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * How the home page groups the books.
 *
 * <p>The Old Testament follows the order of the Hebrew Bible: the Law (Torah), the Prophets (Former and Latter)
 * and the Writings (Sifrei Emet, "Books of Truth", in the order of its acronym: Iyov, Mishlei, Tehillim; the Megilloth, in the order of the festivals they are read at;
 * Historical Books), with the Latter Prophets as the Three and the Twelve.
 *
 * <p>The New Testament goes Gospels, Acts, the Pauline Epistles (to the saints, then to fellow workers), the General
 * Epistles (Hebrews, "the word of exhortation" of Hebrews 13:22; James, Peter and John, the "pillars" of
 * Galatians 2:9; Jude, the brother of James) and Revelation.
 */
public final class BookGroups {

    /** A column on the home page: "The Law" (Torah). */
    public record Division(String title, String subtitle, List<Group> groups) {
    }

    /** A titled part of a division ("Former Prophets"), or untitled when the division has only one part. */
    public record Group(String title, String note, List<Entry> entries) {
    }

    /** How an entry is laid out. */
    public enum Layout {
        /** One book, in line with the books around it. */
        BOOK,
        /** Books on a line of their own ("1 Corinthians", "2 Corinthians"). */
        LINE,
        /** A labelled set of books in a grid, up to six across ("The Three", "The Twelve"). */
        GRID
    }

    /** A single book, or several books shown together. */
    public record Entry(String label, List<Book> books, Layout layout) {
        public boolean single() {
            return layout == Layout.BOOK;
        }

        public boolean line() {
            return layout == Layout.LINE;
        }

        public boolean grid() {
            return layout == Layout.GRID;
        }
    }

    private static final List<Division> OLD_TESTAMENT = List.of(
            division("The Law", "Torah",
                    group(null, null, "Gen", "Exo", "Lev", "Num", "Deu")),
            division("The Prophets", "Nevi'im",
                    group("Former Prophets", null, "Jos", "Jdg", "1Sa 2Sa", "1Ki 2Ki"),
                    group("Latter Prophets", null, "The Three: Isa Jer Ezk",
                            "The Twelve: Hos Jol Amo Oba Jon Mic Nam Hab Zep Hag Zec Mal")),
            division("The Writings", "Ketuvim",
                    group("Sifrei Emet", "Books Of Truth", "Job", "Pro", "Psa"),
                    group("Megilloth", null, "Sng", "Rut", "Lam", "Ecc", "Est"), // festival order, from Passover to Purim
                    group("Historical Books", null, "Dan", "Ezr", "Neh", "1Ch", "2Ch")));

    private static final List<Division> NEW_TESTAMENT = List.of(
            division("The Gospels", null,
                    group(null, null, "Mat", "Mrk", "Luk", "Jhn")),
            division("History", null,
                    group(null, null, "Act")),
            division("Pauline Epistles", null,
                    group("Epistles To The Saints", null, "Rom", "1Co 2Co", "Gal", "Eph", "Php", "Col", "1Th 2Th"),
                    group("Epistles To Fellow Workers", null, "1Ti 2Ti", "Tit", "Phm")),
            division("General Epistles", null,
                    group("Epistle Of The Exhorter", null, "Heb"),
                    group("Epistles Of The Pillars", null, "Jas", "1Pe 2Pe", "1Jn 2Jn 3Jn"),
                    group("Epistle Of The Brother", null, "Jud")),
            division("Prophecy", null,
                    group(null, null, "Rev")));

    private BookGroups() {
    }

    public static List<Division> oldTestament() {
        return OLD_TESTAMENT;
    }

    public static List<Division> newTestament() {
        return NEW_TESTAMENT;
    }

    /** Every book's place on the home page: the Hebrew Bible's order for the Old Testament (Genesis 0, Ruth 34...). */
    private static final Map<Integer, Integer> HOME_ORDER = homeOrder();

    private static Map<Integer, Integer> homeOrder() {
        Map<Integer, Integer> order = new java.util.HashMap<>();
        for (List<Division> testament : List.of(OLD_TESTAMENT, NEW_TESTAMENT)) {
            for (Division d : testament) {
                for (Group g : d.groups()) {
                    for (Entry e : g.entries()) {
                        for (Book b : e.books()) {
                            order.put(b.id(), order.size());
                        }
                    }
                }
            }
        }
        return Map.copyOf(order);
    }

    /**
     * Sorts books (or things about books) into the order of the home page, so a chart's "Biblical Order" follows
     * the Hebrew Bible for the Old Testament, as the home page does.
     */
    public static <T> List<T> inHomeOrder(List<T> items, Function<T, Book> book) {
        return items.stream().sorted(java.util.Comparator.comparingInt(t -> HOME_ORDER.get(book.apply(t).id()))).toList();
    }

    /**
     * An SQL expression giving each book's place in the home page's order, for {@code ORDER BY}: the verses of a
     * Strong's page in the order of its chart (the Hebrew Bible's for the Old Testament), not the English one.
     * {@code column} holds a book id.
     */
    public static String homeOrderSql(String column) {
        StringBuilder sql = new StringBuilder("CASE ").append(column);
        HOME_ORDER.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(e -> sql.append(" WHEN ").append(e.getKey()).append(" THEN ").append(e.getValue()));
        return sql.append(" END").toString();
    }

    /** Every book in the home page's order (Genesis ... 2 Chronicles, Matthew ... Revelation). */
    private static final List<Integer> HOME_BOOKS = HOME_ORDER.entrySet().stream()
            .sorted(Map.Entry.comparingByValue()).map(Map.Entry::getKey).toList();

    /**
     * The book after this one in the home page's order, so the verse page's "next verse" goes on from 2 Kings to
     * Isaiah and from 2 Chronicles to Matthew; empty after Revelation.
     */
    public static java.util.Optional<Book> bookAfter(Book book) {
        int i = HOME_ORDER.get(book.id()) + 1;
        return i < HOME_BOOKS.size() ? java.util.Optional.of(Books.byId(HOME_BOOKS.get(i))) : java.util.Optional.empty();
    }

    /** The book before this one in the home page's order; empty before Genesis. */
    public static java.util.Optional<Book> bookBefore(Book book) {
        int i = HOME_ORDER.get(book.id()) - 1;
        return i >= 0 ? java.util.Optional.of(Books.byId(HOME_BOOKS.get(i))) : java.util.Optional.empty();
    }

    private static Division division(String title, String subtitle, Group... groups) {
        return new Division(title, subtitle, List.of(groups));
    }

    /**
     * Each item is a book code ("Gen"), books on a line of their own ("1Co 2Co"), or a labelled grid
     * ("The Twelve: Hos Jol ...").
     */
    private static Group group(String title, String note, String... items) {
        Map<String, Book> byCode = Books.all().stream().collect(Collectors.toMap(Book::code, Function.identity()));
        List<Entry> entries = new ArrayList<>();
        for (String item : items) {
            int colon = item.indexOf(':');
            String label = colon < 0 ? null : item.substring(0, colon);
            String codes = colon < 0 ? item : item.substring(colon + 1).trim();
            List<Book> books = Arrays.stream(codes.split(" ")).map(code -> {
                Book b = byCode.get(code);
                if (b == null) {
                    throw new IllegalStateException("Unknown book code " + code);
                }
                return b;
            }).toList();
            Layout layout = label != null ? Layout.GRID : books.size() > 1 ? Layout.LINE : Layout.BOOK;
            entries.add(new Entry(label, books, layout));
        }
        return new Group(title, note, List.copyOf(entries));
    }
}
