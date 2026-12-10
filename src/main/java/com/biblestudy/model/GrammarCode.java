package com.biblestudy.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A Hebrew or Greek grammar (morphology) code explained in plain English.
 *
 * @param code        the code as it appears in the text, e.g. "V-AAI-3S" or "HVqp3ms"
 * @param parsing     the formal breakdown, e.g. "Function=Verb; Tense=Aorist; Voice=Active; ..."
 * @param phrase      a short readable label, e.g. "Verb Aorist Active Indicative 3rd Singular"
 * @param meaning     STEPBible's description of the form (HTML), shown only when the code has no parsing
 * @param example     an English example with the relevant word in bold (HTML), or null
 */
public record GrammarCode(String code, String parsing, String phrase, String meaning, String example) {

    /**
     * One piece of the grammar as read from the parsing: key "Stem", value "Qal", the notes that came with it
     * ("hence Action=Simple; Voice=Active"), the English shown ("Qal (Simple, Active)"), its title ("Stem") and
     * its colour slot ("voice"). The same slot colours the piece in the Grammar column and the words that explain
     * it in the "What it means" column.
     */
    public record Fact(String key, String value, Map<String, String> notes, String words, String title, String slot) {
        /** "Gender: Feminine", the tooltip on the words that explain this piece. */
        public String label() {
            return title + ": " + words;
        }
    }

    /** One line of the Grammar column: "Tense" / "Aorist", coloured by its slot. The title and slot are null for a code with no parsing. */
    public record Part(String title, String words, String slot) {
    }

    /** A piece of the meaning: plain text (slot null), or words explaining one fact, in that fact's colour. */
    public record Segment(String text, String slot, String label) {
    }

    /** Hebrew and Aramaic codes start H or A and are two letters ("HC") or have small letters ("HVqp3ms"). */
    public boolean hebrew() {
        return code != null && code.length() >= 2 && (code.charAt(0) == 'H' || code.charAt(0) == 'A')
                && (code.length() == 2 || !code.equals(code.toUpperCase(Locale.ROOT)));
    }

    /** The parsing taken apart, in order; repeated pieces and empty ones ("Indeclinable=") are left out. */
    public List<Fact> facts() {
        List<Fact> out = new ArrayList<>();
        if (parsing == null || parsing.isBlank()) {
            return out;
        }
        boolean hebrew = hebrew();
        boolean verb = false;
        Set<String> seen = new LinkedHashSet<>();
        for (String item : topLevel(parsing)) {
            int eq = item.indexOf('=');
            if (eq < 0) {
                continue;
            }
            String key = item.substring(0, eq).trim();
            String raw = item.substring(eq + 1).trim();
            if (raw.isEmpty() || !seen.add(key + "=" + raw)) {
                continue; // e.g. "Indeclinable=" in N-PRI, or "Extra=Negative" given twice in PRT-N
            }
            String value = raw;
            Map<String, String> notes = new LinkedHashMap<>();
            int open = raw.indexOf("(hence ");
            if (open >= 0 && raw.endsWith(")")) {
                value = raw.substring(0, open).trim();
                for (String note : raw.substring(open + 7, raw.length() - 1).split(";")) {
                    int e = note.indexOf('=');
                    if (e > 0) {
                        notes.put(note.substring(0, e).trim(), note.substring(e + 1).trim());
                    }
                }
            }
            if (key.equals("Function")) {
                verb = value.equals("Verb");
            }
            String words = notes.isEmpty() ? value : value + " (" + String.join(", ", notes.values()) + ")";
            String title = title(key, hebrew, verb);
            out.add(new Fact(key, value, Map.copyOf(notes), words, title, slot(title)));
        }
        return out;
    }

    /**
     * The grammar taken apart, one line per piece, in the order of the parsing. Greek V-AAI-3S is Part of Speech:
     * Verb; Tense: Aorist; Voice: Active; Mood: Indicative; Person: 3rd; Number: Singular. Hebrew HVqp3ms is Part
     * of Speech: Verb; Stem: Qal (Simple, Active); Form: Perfect (Past/present, Indicative); Person: Third; Gender:
     * Masculine; Number: Singular.
     */
    public List<Part> parts() {
        List<Part> out = facts().stream().map(f -> new Part(f.title(), f.words(), f.slot())).toList();
        return out.isEmpty() ? List.of(new Part(null, phrase, null)) : out;
    }

    /** What the form means, with the words for each piece of the grammar marked in that piece's colour. */
    public List<Segment> explained() {
        return GrammarMeaning.explain(this);
    }

    private static final Set<String> TITLES = Set.of("Tense", "Voice", "Mood", "Person", "Case", "Number", "Gender",
            "Stem", "State");

    private static String title(String key, boolean hebrew, boolean verb) {
        if (key.equals("Function")) {
            return "Part of Speech";
        }
        if (key.equals("Form")) {
            // Greek: participle and infinitive stand where the mood does (V-PAP-NSM). Hebrew: a verb's form is
            // perfect, imperfect and so on; for other words it is the kind (common or proper noun, object marker...)
            return !hebrew ? "Mood" : verb ? "Form" : "Type";
        }
        return TITLES.contains(key) ? key : "Extra";
    }

    /**
     * The colour of a title. Titles that mean the same kind of thing share one: a Greek verb's tense and a Hebrew
     * verb's form (perfect, imperfect) say when or how the action happens; Greek voice and the Hebrew stem say who
     * does it and how; Greek case and Hebrew state say how the word joins the sentence. A Hebrew "Type" never meets
     * a "Mood" (one is Hebrew, the other Greek), so the two share a colour.
     */
    private static String slot(String title) {
        return switch (title) {
            case "Part of Speech" -> "pos";
            case "Tense", "Form" -> "tense";
            case "Voice", "Stem" -> "voice";
            case "Mood" -> "mood";
            case "Type" -> "type";
            case "Person" -> "person";
            case "Case", "State" -> "case";
            case "Number" -> "number";
            case "Gender" -> "gender";
            default -> "extra";
        };
    }

    /** The parsing's items, split at semicolons that aren't inside brackets ("Stem=Qal (hence Action=Simple; Voice=Active)"). */
    private static List<String> topLevel(String parsing) {
        List<String> out = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i < parsing.length(); i++) {
            char c = parsing.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth = Math.max(0, depth - 1);
            } else if (c == ';' && depth == 0) {
                out.add(parsing.substring(start, i));
                start = i + 1;
            }
        }
        out.add(parsing.substring(start));
        return out;
    }
}
