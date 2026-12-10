package com.biblestudy.model;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * How each Old Testament book is named in the LXX sources: the Rahlfs LXX ({@code rahlfs}), the CATSS
 * Hebrew-Greek parallel text ({@code catss}) and Brenton's English translation ({@code brenton}).
 * In the LXX, Ezra and Nehemiah are one book (2 Esdras); Nehemiah 1-13 is 2 Esdras 11-23
 * ({@code chapterOffset} 10). Joshua, Judges and Daniel follow the Vaticanus / Theodotion text that Brenton
 * translated.
 */
public final class LxxBooks {

    private LxxBooks() {
    }

    public record LxxBook(String code, String catss, String rahlfs, String brenton, int chapterOffset) {
    }

    private static final List<LxxBook> ALL = List.of(
            new LxxBook("Gen", "Gen", "Gen", "GEN", 0),
            new LxxBook("Exo", "Exod", "Exod", "EXO", 0),
            new LxxBook("Lev", "Lev", "Lev", "LEV", 0),
            new LxxBook("Num", "Num", "Num", "NUM", 0),
            new LxxBook("Deu", "Deut", "Deut", "DEU", 0),
            new LxxBook("Jos", "JoshB", "JoshB", "JOS", 0),
            new LxxBook("Jdg", "JudgB", "JudgB", "JDG", 0),
            new LxxBook("Rut", "Ruth", "Ruth", "RUT", 0),
            new LxxBook("1Sa", "1Sam/K", "1Sam/K", "1SA", 0),
            new LxxBook("2Sa", "2Sam/K", "2Sam/K", "2SA", 0),
            new LxxBook("1Ki", "1/3Kgs", "1/3Kgs", "1KI", 0),
            new LxxBook("2Ki", "2/4Kgs", "2/4Kgs", "2KI", 0),
            new LxxBook("1Ch", "1Chr", "1Chr", "1CH", 0),
            new LxxBook("2Ch", "2Chr", "2Chr", "2CH", 0),
            new LxxBook("Ezr", "Ezr", "2Esdr", "EZR", 0),
            new LxxBook("Neh", "Neh", "2Esdr", "EZR", 10),
            new LxxBook("Est", "Esth", "Esth", "ESG", 0),
            new LxxBook("Job", "Job", "Job", "JOB", 0),
            new LxxBook("Psa", "Ps", "Ps", "PSA", 0),
            new LxxBook("Pro", "Prov", "Prov", "PRO", 0),
            new LxxBook("Ecc", "Qoh", "Qoh", "ECC", 0),
            new LxxBook("Sng", "Song", "Cant", "SOL", 0),
            new LxxBook("Isa", "Isa", "Isa", "ISA", 0),
            new LxxBook("Jer", "Jer", "Jer", "JER", 0),
            new LxxBook("Lam", "Lam", "Lam", "LAM", 0),
            new LxxBook("Ezk", "Ezek", "Ezek", "EZE", 0),
            new LxxBook("Dan", "DanTh", "DanTh", "DNG", 0),
            new LxxBook("Hos", "Hos", "Hos", "HOS", 0),
            new LxxBook("Jol", "Joel", "Joel", "JOE", 0),
            new LxxBook("Amo", "Amos", "Amos", "AMO", 0),
            new LxxBook("Oba", "Obad", "Obad", "OBA", 0),
            new LxxBook("Jon", "Jonah", "Jonah", "JON", 0),
            new LxxBook("Mic", "Mic", "Mic", "MIC", 0),
            new LxxBook("Nam", "Nah", "Nah", "NAH", 0),
            new LxxBook("Hab", "Hab", "Hab", "HAB", 0),
            new LxxBook("Zep", "Zeph", "Zeph", "ZEP", 0),
            new LxxBook("Hag", "Hag", "Hag", "HAG", 0),
            new LxxBook("Zec", "Zech", "Zech", "ZEC", 0),
            new LxxBook("Mal", "Mal", "Mal", "MAL", 0));

    private static final Map<String, LxxBook> BY_CODE = new HashMap<>();
    private static final Map<String, LxxBook> BY_CATSS = new HashMap<>();

    static {
        for (LxxBook b : ALL) {
            BY_CODE.put(b.code(), b);
            BY_CATSS.put(b.catss(), b);
        }
        BY_CATSS.put("Ezra", BY_CODE.get("Ezr"));
        BY_CATSS.put("Cant", BY_CODE.get("Sng"));
    }

    public static List<LxxBook> all() {
        return ALL;
    }

    /** By the app's book code, e.g. "Psa". */
    public static Optional<LxxBook> forBook(Book book) {
        return Optional.ofNullable(BY_CODE.get(book.code()));
    }

    /** By the book name in a CATSS verse header, e.g. "1/3Kgs". */
    public static Optional<LxxBook> byCatss(String name) {
        return Optional.ofNullable(BY_CATSS.get(name));
    }
}
