package com.biblestudy.model;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A note as the reader typed it, read for showing. Notes are kept as plain text; a few marks format them:
 * {@code **bold**}, {@code *italics*}, a line starting with "• " (or "- ") is a list item and one starting with "> "
 * a quote. Three kinds of words become links: tags ({@code #love}), verse references ("Numbers 21:9",
 * "1 John 4:9-10", "Ps 23:1") and Strong's numbers ({@code G25}, {@code H430}).
 */
public final class NoteText {

    public enum LineKind { TEXT, LIST, QUOTE }

    public enum SpanKind { TEXT, TAG, VERSE, STRONGS }

    /** A verse a note refers to; {@code toVerse} is the end of a range ("4:9-11"), or {@code verse} itself. */
    public record VerseLink(Book book, int chapter, int verse, int toVerse) {
        public boolean covers(Book b, int c, int v) {
            return book.equals(b) && chapter == c && v >= verse && v <= toVerse;
        }
    }

    /**
     * A piece of a line. {@code text} is what is shown (without the formatting marks); {@code tag} is a tag's name in
     * lower case, {@code strongs} a Strong's number in the stored form ("G0025").
     */
    public record Span(SpanKind kind, String text, boolean bold, boolean italic, String tag, VerseLink verse,
                       String strongs) {
    }

    /**
     * One line of the note. {@code level} counts the tabs (or four spaces) in front of a list item or quote;
     * {@code start} and {@code end} are where the line is in the note's text.
     */
    public record Line(LineKind kind, int level, int start, int end, List<Span> spans) {
        /** The line as plain text, without the formatting marks ("• " in front of a list item). */
        public String plain() {
            StringBuilder s = new StringBuilder(kind == LineKind.LIST ? "• " : "");
            spans.forEach(p -> s.append(p.text()));
            return s.toString();
        }

        public boolean blank() {
            return spans.stream().allMatch(p -> p.text().isBlank());
        }
    }

    private static final Pattern BLOCK = Pattern.compile("^([\\t ]*)(?:([•\\-*])[\\t ]|(>)[\\t ]?)(.*)$");
    private static final Pattern EMPHASIS = Pattern.compile(
            "\\*\\*(?=\\S)(.+?)(?<=\\S)\\*\\*|\\*(?=[^\\s*])(.+?)(?<=[^\\s*])\\*(?!\\*)");
    private static final Pattern LINK = Pattern.compile(
            "(?<![\\p{L}\\p{N}_&#])#(?<tag>\\p{L}[\\p{L}\\p{N}_-]*)"
            + "|(?<![\\p{L}\\p{N}])(?<sn>[GH])(?<num>\\d{1,4})(?![\\p{L}\\p{N}])"
            + "|(?<![\\p{L}\\p{N}])(?<book>(?:[1-3] ?)?\\p{Lu}\\p{Ll}+(?: of \\p{Lu}\\p{Ll}+)?)\\.? ?"
            + "(?<ch>\\d{1,3}):(?<v>\\d{1,3})(?: ?[-–] ?(?<to>\\d{1,3}))?(?![\\p{N}:])");

    private NoteText() {
    }

    /** The note's lines, each split into plain, bold and italic text and links. */
    public static List<Line> parse(String text) {
        List<Line> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return lines;
        }
        String t = text.replace("\r\n", "\n").replace('\r', '\n');
        int at = 0;
        for (String raw : t.split("\n", -1)) {
            int start = at;
            at += raw.length() + 1;
            Matcher m = BLOCK.matcher(raw);
            if (m.matches()) {
                List<Span> spans = new ArrayList<>();
                inline(m.group(4), false, false, spans);
                lines.add(new Line(m.group(3) != null ? LineKind.QUOTE : LineKind.LIST, level(m.group(1)), start,
                        start + raw.length(), spans));
            } else {
                List<Span> spans = new ArrayList<>();
                inline(raw, false, false, spans);
                lines.add(new Line(LineKind.TEXT, 0, start, start + raw.length(), spans));
            }
        }
        return lines;
    }

    /** The note's tags, in lower case and in the order they first appear. */
    public static Set<String> tags(String text) {
        Set<String> tags = new LinkedHashSet<>();
        for (Line l : parse(text)) {
            l.spans().stream().filter(s -> s.kind() == SpanKind.TAG).forEach(s -> tags.add(s.tag()));
        }
        return tags;
    }

    /** The verses the note refers to. */
    public static List<VerseLink> verses(String text) {
        List<VerseLink> verses = new ArrayList<>();
        for (Line l : parse(text)) {
            l.spans().stream().filter(s -> s.kind() == SpanKind.VERSE).forEach(s -> verses.add(s.verse()));
        }
        return verses;
    }

    private static int level(String indent) {
        int tabs = 0, spaces = 0;
        for (char c : indent.toCharArray()) {
            if (c == '\t') {
                tabs++;
            } else {
                spaces++;
            }
        }
        return tabs + spaces / 4;
    }

    /** Bold and italic parts (one may hold the other), then the links in each. */
    private static void inline(String s, boolean bold, boolean italic, List<Span> out) {
        Matcher m = EMPHASIS.matcher(s);
        int at = 0;
        while (m.find()) {
            links(s.substring(at, m.start()), bold, italic, out);
            if (m.group(1) != null) {
                inline(m.group(1), true, italic, out);
            } else {
                inline(m.group(2), bold, true, out);
            }
            at = m.end();
        }
        links(s.substring(at), bold, italic, out);
    }

    private static void links(String s, boolean bold, boolean italic, List<Span> out) {
        Matcher m = LINK.matcher(s);
        int at = 0, from = 0;
        while (from < s.length() && m.find(from)) {
            if (m.group("tag") != null) {
                text(s.substring(at, m.start()), bold, italic, out);
                String tag = m.group("tag").replaceAll("[-_]+$", "");
                out.add(new Span(SpanKind.TAG, "#" + tag, bold, italic, tag.toLowerCase(Locale.ROOT), null, null));
                at = m.start() + 1 + tag.length();
            } else if (m.group("sn") != null) {
                text(s.substring(at, m.start()), bold, italic, out);
                String strongs = m.group("sn") + String.format("%04d", Integer.parseInt(m.group("num")));
                out.add(new Span(SpanKind.STRONGS, m.group(), bold, italic, null, null, strongs));
                at = m.end();
            } else {
                Optional<Book> book = book(m.group("book"));
                if (book.isEmpty()) {
                    // Not a book ("Verse 3:16"): leave the word as it is and look again after it
                    from = m.end("book");
                    continue;
                }
                text(s.substring(at, m.start()), bold, italic, out);
                int chapter = Integer.parseInt(m.group("ch")), verse = Integer.parseInt(m.group("v"));
                int to = m.group("to") == null ? verse : Math.max(verse, Integer.parseInt(m.group("to")));
                out.add(new Span(SpanKind.VERSE, m.group(), bold, italic, null,
                        new VerseLink(book.get(), chapter, verse, to), null));
                at = m.end();
            }
            from = at;
        }
        text(s.substring(at), bold, italic, out);
    }

    /** A book's name or abbreviation as written in a reference ("1 John", "Ps", "Song of Solomon"). */
    private static Optional<Book> book(String name) {
        if (name.length() < 2 || name.matches("[1-3] ?.")) {
            return Optional.empty();
        }
        return Books.find(name);
    }

    private static void text(String s, boolean bold, boolean italic, List<Span> out) {
        if (!s.isEmpty()) {
            out.add(new Span(SpanKind.TEXT, s, bold, italic, null, null, null));
        }
    }
}
