package com.biblestudy.web;

import com.biblestudy.model.Book;
import com.biblestudy.model.Books;
import com.biblestudy.model.GrammarCode;
import com.biblestudy.repo.BibleRepository;
import com.biblestudy.repo.WordForms;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The forms of a word on its Strong's page (the user's pick "Interlinear" of seven on /test-showcase, 2027-01-01):
 * a verse word by word at the top ({@link Strip}), the list of forms at the side ({@link Group}), what is picked
 * there, and the occurrences with their lines ({@link Entry}). Everything in plain words.
 */
public final class FormsView {

    /** A row of the list at the side. {@code lang} is set where the name is a written form ("he", "grc"). */
    public record Row(String name, String lang, String note, String count, String url, boolean on) {
    }

    public record Group(String title, String note, List<Row> rows) {
    }

    /** One grammar of the picked spelling: its code, its name, what it means, how often, and the link that picks it. */
    public record Way(String code, String phrase, String means, String count, String url, boolean on) {
    }

    /** A number of a word on the strip ("H9001"), with its page. */
    public record Num(String text, String url, boolean on) {
    }

    /** A word on the strip; {@code url} (null without a number) is its own form; {@code here} a link on this page. */
    public record StripWord(List<Num> nums, String original, String translit, String gloss, String kind, String url,
                            boolean hit, boolean on, boolean here) {
    }

    public record Strip(String label, String url, List<StripWord> words) {
    }

    /** A line of an occurrence: the words before the word, the word and the words after it. */
    public record Line(String before, String hit, String after) {
    }

    /** One occurrence: its verse, the form's code and grammar in plain words, the lines; {@code formUrl}: its form. */
    public record Entry(String label, String url, String code, String plain, Line original, Line words, String html,
                        String formUrl) {
    }

    private static final Map<String, String> TIMES = new LinkedHashMap<>();
    static {
        TIMES.put("past", "Past");
        TIMES.put("perfect", "Done, and still so");
        TIMES.put("present", "Present");
        TIMES.put("future", "Future");
        TIMES.put("command", "Command");
        TIMES.put("wish", "May, might or let");
        TIMES.put("participle", "-ing word");
        TIMES.put("infinitive", "To …");
    }
    private static final Map<String, String> CASES = Map.of("Nominative", "the subject", "Genitive", "of …",
            "Dative", "to, for, with or in …", "Accusative", "the object", "Vocative", "spoken to");
    private static final Map<String, String> NUMBERS = Map.of("Singular", "one", "Plural", "more than one", "Dual", "two");
    private static final Map<String, String> STATES = Map.of("Absolute", "stands on its own",
            "Construct", "“… of” something", "Determined", "“the …”");

    private final WordForms.Word word;
    private final StrongsLink link;
    private final List<WordForms.Form> picked;
    private final String kindName;

    /** The word with what the address picks; something the word doesn't have picks every form. */
    FormsView(WordForms.Word word, StrongsLink asked) {
        this.word = word;
        List<WordForms.Form> forms = asked.form() == null ? List.of()
                : word.forms().stream().filter(f -> f.spelling().equals(asked.form())).toList();
        if (!forms.isEmpty()) {
            List<WordForms.Form> one = forms.size() < 2 ? List.of()
                    : forms.stream().filter(f -> f.code().equals(asked.grammar())).toList();
            link = asked.withForm(asked.form(), one.isEmpty() ? null : asked.grammar());
            picked = one.isEmpty() ? forms : one;
            kindName = null;
            return;
        }
        String kind = asked.kind();
        int colon = kind == null ? -1 : kind.indexOf(':');
        List<WordForms.Form> of = colon < 0 ? List.of() : word.forms().stream()
                .filter(f -> kind.substring(colon + 1).equals(value(f, kind.substring(0, colon)))).toList();
        link = of.isEmpty() ? asked.everyForm() : asked.withKind(kind);
        picked = of.isEmpty() ? word.forms() : of;
        kindName = of.isEmpty() ? null : name(kind.substring(0, colon), kind.substring(colon + 1));
    }

    /** What is picked, as an address (the links of the charts and the pages keep it). */
    StrongsLink link() {
        return link;
    }

    public boolean isEveryForm() {
        return link.form() == null && link.kind() == null;
    }

    /** The word as the title of the verses writes it: the picked spelling, or the dictionary form. */
    public String getWritten() {
        return link.form() != null ? link.form() : word.lemma();
    }

    /** The kinds that say a time: neither language's forms are tenses as English has them. */
    private static final Set<String> USUALLY = Set.of("time:past", "time:perfect", "time:present", "time:future");

    /** "Past (usually)", "Command" or "Dative" with a kind picked. */
    public String getKind() {
        return kindName == null ? null : kindName + (USUALLY.contains(link.kind()) ? " (usually)" : "");
    }

    /** What the picked kind is, in a few words ("Dative: to, for, with or in …."), and in how many ways it is written. */
    public String getKindNote() {
        if (kindName == null) {
            return null;
        }
        String title = link.kind().substring(0, link.kind().indexOf(':'));
        String note = note(title, link.kind().substring(title.length() + 1), picked);
        long ways = picked.stream().map(WordForms.Form::spelling).distinct().count();
        return (note == null ? "" : kindName + ": " + note + (note.endsWith("…") ? " " : ". "))
                + "Written in " + (ways == 1 ? "one way." : number((int) ways) + " ways.");
    }

    public String getLanguage() {
        return hebrew() ? "Hebrew" : "Greek";
    }

    public String getLang() {
        return word.lang();
    }

    public String getEveryUrl() {
        return link.everyForm().url();
    }

    public String getTotal() {
        return number(word.total());
    }

    /** How many ways the word is written. */
    public int getSpellings() {
        return spellings().size();
    }

    private boolean hebrew() {
        return word.lang().equals("he");
    }

    /** The grammars of the picked spelling: one, or the choice between several. */
    public List<Way> getWays() {
        if (link.form() == null) {
            return List.of();
        }
        List<WordForms.Form> forms = spellings().get(link.form());
        return forms.stream().map(f -> new Way(f.code(), f.phrase(), f.means(), number(f.count()),
                link.withForm(f.spelling(), f.code()).url(), f.code().equals(link.grammar()))).toList();
    }

    /** All grammars of the picked spelling together. */
    public Way getAllWays() {
        List<WordForms.Form> forms = spellings().get(link.form());
        return new Way(null, null, null, number(sum(forms)), link.withForm(link.form(), null).url(), link.grammar() == null);
    }

    // ---------------------------------------------------------------- the list at the side

    private Map<String, List<WordForms.Form>> spellings() {
        return word.forms().stream().collect(Collectors.groupingBy(WordForms.Form::spelling, LinkedHashMap::new, Collectors.toList()))
                .entrySet().stream().sorted(Comparator.comparingInt(e -> -sum(e.getValue())))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
    }

    /** The forms to pick from: all, the kinds of form (only where there are at least two), and every spelling. */
    public List<Group> getGroups() {
        List<Group> out = new ArrayList<>();
        out.add(new Group(null, null, List.of(new Row("All forms", null, null, number(word.total()), getEveryUrl(), isEveryForm()))));
        boolean verb = word.forms().stream().anyMatch(f -> f.time() != null);
        for (String title : verb ? List.of("time", "Stem") : List.of("Case", "Number", "State")) {
            Map<String, List<WordForms.Form>> by = new LinkedHashMap<>();
            word.forms().forEach(f -> by.computeIfAbsent(Objects.toString(value(f, title), ""), k -> new ArrayList<>()).add(f));
            if (by.size() < 2) {
                continue;
            }
            List<String> times = List.copyOf(TIMES.keySet());
            List<Row> rows = by.entrySet().stream()
                    .sorted(Comparator.comparingInt(e -> !title.equals("time") ? -sum(e.getValue())
                            : times.contains(e.getKey()) ? times.indexOf(e.getKey()) : 99))
                    .filter(e -> !e.getKey().isEmpty())
                    .map(e -> new Row(name(title, e.getKey()), null, note(title, e.getKey(), e.getValue()), number(sum(e.getValue())),
                            link.withKind(title + ":" + e.getKey()).url(), (title + ":" + e.getKey()).equals(link.kind())))
                    .toList();
            out.add(new Group(title.equals("time") ? "By when it happens" : "By " + title.toLowerCase(Locale.ROOT),
                    title.equals("time") ? "Usually: a verb’s form in " + getLanguage() + " tells more than the time." : null, rows));
        }
        Map<String, List<WordForms.Form>> spellings = spellings();
        out.add(new Group(spellings.size() == 1 ? "How it is written" : "The " + number(spellings.size()) + " ways it is written",
                spellings.size() == 1 ? "This word is always written the same way." : null,
                spellings.entrySet().stream().map(e -> new Row(e.getKey(), word.lang(),
                        Objects.toString(e.getValue().get(0).translit(), "") + (e.getValue().size() > 1 ? " · " + e.getValue().size() + " grammars" : ""),
                        number(sum(e.getValue())), link.withForm(e.getKey(), null).url(), e.getKey().equals(link.form()))).toList()));
        return out;
    }

    private static String value(WordForms.Form f, String title) {
        return title.equals("time") ? f.time() : fact(f, title);
    }

    private static String fact(WordForms.Form f, String title) {
        return f.facts().stream().filter(x -> x.title().equals(title)).map(WordForms.Fact::value).findFirst().orElse(null);
    }

    private static String name(String title, String value) {
        return title.equals("time") ? TIMES.getOrDefault(value, value) : value;
    }

    private static final Pattern STEM = Pattern.compile("\\(([^,)/]+)");

    /** "the object" for an accusative, "simple" for the Qal; null where there is nothing to add. */
    private static String note(String title, String value, List<WordForms.Form> forms) {
        return switch (title) {
            case "Case" -> CASES.get(value);
            case "Number" -> NUMBERS.get(value);
            case "State" -> STATES.get(value);
            case "Stem" -> forms.get(0).facts().stream().filter(x -> x.title().equals("Stem")).findFirst()
                    .map(x -> STEM.matcher(x.words())).filter(Matcher::find).map(m -> m.group(1).toLowerCase(Locale.ROOT)).orElse(null);
            default -> null;
        };
    }

    // ---------------------------------------------------------------- the occurrences

    /** The places in {@link WordForms.Word#occ} of the picked forms, in one book or chapter if given. */
    List<Integer> places(Book book, Integer chapter) {
        Set<Integer> ids = picked.stream().map(WordForms.Form::id).collect(Collectors.toSet());
        return IntStream.range(0, word.occ().size()).filter(i -> {
            int[] o = word.occ().get(i);
            return ids.contains(o[0]) && (book == null || word.books().get(o[1]).code().equals(book.code()))
                    && (chapter == null || o[2] == chapter);
        }).boxed().toList();
    }

    List<BibleRepository.BookCount> byBook() {
        return count(places(null, null), o -> word.books().get(o[1]).code()).entrySet().stream()
                .map(e -> new BibleRepository.BookCount(Books.find(e.getKey()).orElseThrow(), e.getValue())).toList();
    }

    List<BibleRepository.ChapterCount> byChapter(Book book) {
        return count(places(book, null), o -> o[2]).entrySet().stream()
                .map(e -> new BibleRepository.ChapterCount(e.getKey(), e.getValue())).toList();
    }

    private <K> Map<K, Integer> count(List<Integer> places, Function<int[], K> by) {
        Map<K, Integer> out = new LinkedHashMap<>();
        places.forEach(i -> out.merge(by.apply(word.occ().get(i)), 1, Integer::sum));
        return out;
    }

    /** The verses as the list shows them; a long one only the words around the word. */
    List<Entry> entries(List<WordForms.Verse> verses) {
        return verses.stream().map(v -> {
            WordForms.Form f = word.forms().get(word.occ().get(v.i())[0]);
            List<WordForms.VerseWord> w = v.words();
            int hit = IntStream.range(0, w.size()).filter(i -> w.get(i).hit()).findFirst().orElse(0);
            boolean whole = w.size() < 13;
            int from = whole ? 0 : Math.max(0, hit - 5), to = whole ? w.size() : Math.min(w.size(), hit + 7);
            return new Entry(v.label(), v.url(), f.code(), plain(f),
                    line(w, from, hit, to, WordForms.VerseWord::original),
                    line(w, from, hit, to, x -> gloss(x.gloss(), x.hit())), v.html(),
                    link.form() == null ? link.withForm(f.spelling(), null).url() : null);
        }).toList();
    }

    static Line line(List<WordForms.VerseWord> words, int from, int hit, int to, Function<WordForms.VerseWord, String> text) {
        return new Line((from > 0 ? "…\u00a0" : "") + join(words.subList(from, hit), text, true), text.apply(words.get(hit)),
                (joined(text.apply(words.get(hit))) ? "" : " ") + join(words.subList(hit + 1, to), text, false) + (to < words.size() ? "\u00a0…" : ""));
    }

    private static String join(List<WordForms.VerseWord> words, Function<WordForms.VerseWord, String> text, boolean spaceAfter) {
        StringBuilder out = new StringBuilder();
        for (WordForms.VerseWord w : words) {
            String t = text.apply(w);
            if (!t.isEmpty()) {
                out.append(t).append(joined(t) ? "" : " ");
            }
        }
        return spaceAfter ? out.toString() : out.toString().stripTrailing();
    }

    /** A Hebrew word with a hyphen (maqaf) at its end touches the next one. */
    private static boolean joined(String word) {
        return word.endsWith("־");
    }

    /**
     * A word's English in the word-for-word line. The LXX has each word's dictionary meanings ("and; even"): the
     * first is enough. A word with no English of its own ({@code <the>}, {@code <obj.>}) is left out, unless it is
     * the word the page is about.
     */
    String gloss(String gloss, boolean hit) {
        String g = gloss == null ? "" : word.text().equals("lxx") ? gloss.split(";", 2)[0].trim() : gloss;
        return (hit ? g.replaceAll("[<>]", "") : g.replaceAll("<[^>]*>", "")).replaceAll("\\s+", " ").trim();
    }

    /** "Past · he, she or it"; "The subject · one"; the grammar's own words where there is nothing plainer to say. */
    static String plain(WordForms.Form f) {
        String voice = fact(f, "Voice"), stem = fact(f, "Stem"), person = who(f), form = fact(f, "Form");
        List<String> out = new ArrayList<>();
        out.add(TIMES.get(Objects.toString(f.time(), "")));
        out.add(voice == null || voice.equals("Active") ? null : voice.toLowerCase(Locale.ROOT));
        out.add(stem == null || stem.equals("Qal") ? null : stem + " stem");
        out.add(form != null && form.toLowerCase(Locale.ROOT).contains("passive") ? "passive" : null);
        out.add(person);
        out.add(CASES.get(Objects.toString(fact(f, "Case"), "")));
        out.add(f.time() != null ? null : STATES.get(Objects.toString(fact(f, "State"), "")));
        out.add(person != null ? null : NUMBERS.get(Objects.toString(fact(f, "Number"), "")));
        out.removeIf(Objects::isNull);
        String s = out.isEmpty() ? Objects.toString(f.phrase(), "") : String.join(" · ", out);
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    private static String who(WordForms.Form f) {
        String person = Objects.toString(fact(f, "Person"), ""), gender = Objects.toString(fact(f, "Gender"), "");
        boolean many = "Plural".equals(fact(f, "Number")), hebrew = f.code() != null && f.code().startsWith("H");
        return switch (person) {
            case "1st" -> many ? "we" : "I";
            case "2nd" -> many ? "you (more than one)" : "you (one)";
            case "3rd" -> many ? "they" : hebrew && gender.equals("Masculine") ? "he or it"
                    : hebrew && gender.equals("Feminine") ? "she or it" : "he, she or it";
            default -> null;
        };
    }

    // ---------------------------------------------------------------- the strip

    /**
     * The occurrence the strip shows: the one the address names, if its form is picked, or else one of the picked
     * form (for every form, the most common one) in a verse that fits on a line.
     */
    WordForms.Verse stripVerse(WordForms forms, Integer at, Book book) {
        if (at != null && picked.stream().anyMatch(f -> f.id() == word.occ().get(at)[0])) {
            return forms.verses(word.strongs(), word.text(), List.of(at)).get(0);
        }
        int most = word.forms().get(0).id();
        List<Integer> places = places(book, null);
        List<Integer> common = isEveryForm() ? places.stream().filter(i -> word.occ().get(i)[0] == most).toList() : places;
        List<WordForms.Verse> some = forms.verses(word.strongs(), word.text(), (common.isEmpty() ? places : common).stream().limit(12).toList());
        return some.stream().filter(v -> v.words().size() > 6 && v.words().size() < 13).findFirst()
                .or(() -> some.stream().filter(v -> v.words().size() > 6).findFirst())
                .or(() -> some.stream().findFirst()).orElse(null);
    }

    /** The verse word by word, each with its numbers, as on a verse page. */
    Strip strip(WordForms.Verse v, List<BibleRepository.Word> words) {
        int[] o = word.occ().get(v.i());
        String verse = word.books().get(o[1]).code() + "." + o[2] + "." + o[3] + ".";
        WordForms.Form own = word.forms().get(o[0]);
        List<StripWord> out = new ArrayList<>();
        for (int n = 0; n < words.size(); n++) {
            BibleRepository.Word w = words.get(n);
            boolean hit = n < v.words().size() && v.words().get(n).hit();
            String at = verse + w.position();
            String main = hit ? word.display() : w.main() == null ? null : w.main().display();
            List<Num> nums = new ArrayList<>();
            List<BibleRepository.StrongsTag> tags = new ArrayList<>();
            if (w.pieces().isEmpty()) {
                tags.addAll(w.prefixes());
                if (w.main() != null) {
                    tags.add(w.main());
                }
            } else {
                w.pieces().stream().map(BibleRepository.Piece::tag).filter(Objects::nonNull).forEach(tags::add);
            }
            tags.forEach(t -> nums.add(new Num(t.display(), StrongsLink.all(t.display(), word.text().equals("lxx")).url(null, null, null, at),
                    hit && isEveryForm() && t.display().equals(word.display()))));
            out.add(new StripWord(nums, w.original(), w.translit(), w.gloss() == null ? "" : word.text().equals("lxx") ? gloss(w.gloss(), true) : w.gloss(),
                    hit ? own.code() : kind(w), main == null ? null : hit ? link.withForm(own.spelling(), null).url(null, null, null, at)
                            : new StrongsLink(main, word.text().equals("lxx"), StrongsLink.HERE, null, null).url(null, null, null, at),
                    hit, hit && link.form() != null, main != null && main.equals(word.display())));
        }
        return new Strip(v.label(), v.url(), out);
    }

    /** "Verb", "Noun": the part of speech of a word, or of its main piece. */
    private static String kind(BibleRepository.Word w) {
        GrammarCode g = w.pieces().stream().filter(p -> p.tag() != null && p.tag() == w.main()).map(BibleRepository.Piece::grammar)
                .findFirst().orElse(w.grammarParts().isEmpty() ? null : w.grammarParts().get(0));
        return g == null ? null : g.facts().stream().filter(f -> f.title().equals("Part of Speech")).map(GrammarCode.Fact::value)
                .findFirst().map(s -> s.equals("Definite article") ? "Article" : s).orElse(null);
    }

    private static int sum(List<WordForms.Form> forms) {
        return forms.stream().mapToInt(WordForms.Form::count).sum();
    }

    static String number(int n) {
        return String.format(Locale.US, "%,d", n);
    }
}
