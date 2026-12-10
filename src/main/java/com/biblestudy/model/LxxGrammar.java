package com.biblestudy.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads the grammar codes of the Rahlfs LXX (CATSS style, e.g. "V.AAI3S", "N.DSF", "RA.NSM", "C+RP.GS")
 * and turns each into a plain-English phrase and, where there is one, the equivalent code used for the
 * Greek New Testament (e.g. "V-AAI-3S"), so the same explanations can be shown.
 * A code joined with "+" is two words written as one (crasis), e.g. κἀγώ = "and" + "I".
 */
public final class LxxGrammar {

    private LxxGrammar() {
    }

    /**
     * One part of a code: the LXX code, its phrase, the New Testament code (null if there is none), and the
     * parsing in the New Testament's style ("Function=Verb; Tense=Aorist; ..."), used when there is no NT code.
     */
    public record Part(String code, String phrase, String robinson, String parsing) {
    }

    public static List<Part> parse(String code, String lemma) {
        List<Part> parts = new ArrayList<>();
        if (code == null || code.isBlank()) {
            return parts;
        }
        for (String piece : code.trim().split("\\+")) {
            if (!piece.isBlank()) {
                parts.add(part(piece.trim(), lemma));
            }
        }
        return parts;
    }

    private static Part part(String code, String lemma) {
        int dot = code.indexOf('.');
        String function = (dot < 0 ? code : code.substring(0, dot)).replaceAll("[^A-Z]", "");
        String rest = dot < 0 ? "" : code.substring(dot + 1).replaceAll("[^A-Z0-9]", "");
        return function.equals("V") ? verb(code, rest) : other(code, function, rest, lemma);
    }

    // ---------------------------------------------------------------- verbs

    private static Part verb(String code, String rest) {
        String tense = rest.length() > 0 ? tense(rest.charAt(0)) : null;
        String voice = rest.length() > 1 ? voice(rest.charAt(1)) : null;
        char moodCode = rest.length() > 2 ? rest.charAt(2) : ' ';
        String mood = mood(moodCode);
        List<String> words = new ArrayList<>(List.of("Verb"));
        addIfPresent(words, tense, voice, mood);

        String tail = rest.length() > 3 ? rest.substring(3) : "";
        String robinsonTail;
        if (moodCode == 'P') {
            Nominal n = nominal(tail);
            addIfPresent(words, n.caseName, n.number, n.gender);
            robinsonTail = n.code();
        } else {
            String person = tail.length() > 0 && Character.isDigit(tail.charAt(0)) ? tail.substring(0, 1) : "";
            String number = tail.length() > person.length() ? number(tail.charAt(person.length())) : null;
            if (!person.isEmpty()) {
                words.add(person + ordinal(person)); // "3rd", as in the New Testament codes
            }
            addIfPresent(words, number);
            robinsonTail = tail;
        }

        List<String> parsing = new ArrayList<>(List.of("Function=Verb"));
        addItems(parsing, "Tense", tense, "Voice", voice,
                moodCode == 'P' || moodCode == 'N' ? "Form" : "Mood", mood);
        if (moodCode == 'P') {
            Nominal n = nominal(tail);
            addItems(parsing, "Case", n.caseName, "Number", n.number, "Gender", n.gender);
        } else {
            String person = tail.length() > 0 && Character.isDigit(tail.charAt(0)) ? tail.substring(0, 1) : "";
            addItems(parsing, "Person", person.isEmpty() ? null : person + ordinal(person),
                    "Number", tail.length() > person.length() ? number(tail.charAt(person.length())) : null);
        }

        String robinson = null;
        if (rest.length() >= 3 && tense != null && voice != null && mood != null) {
            String tvm = "" + robinsonTense(rest.charAt(0)) + rest.charAt(1) + (moodCode == 'D' ? 'M' : moodCode);
            robinson = "V-" + tvm + (moodCode == 'N' || robinsonTail.isEmpty() ? "" : "-" + robinsonTail);
        }
        return new Part(code, String.join(" ", words), robinson, String.join("; ", parsing));
    }

    private static String tense(char c) {
        return switch (c) {
            case 'P' -> "Present";
            case 'I' -> "Imperfect";
            case 'F' -> "Future";
            case 'A' -> "Aorist";
            case 'X' -> "Perfect";
            case 'Y' -> "Pluperfect";
            default -> null;
        };
    }

    private static char robinsonTense(char c) {
        return switch (c) {
            case 'X' -> 'R';
            case 'Y' -> 'L';
            default -> c;
        };
    }

    private static String voice(char c) {
        return switch (c) {
            case 'A' -> "Active";
            case 'M' -> "Middle";
            case 'P' -> "Passive";
            default -> null;
        };
    }

    private static String mood(char c) {
        return switch (c) {
            case 'I' -> "Indicative";
            case 'S' -> "Subjunctive";
            case 'O' -> "Optative";
            case 'D' -> "Imperative";
            case 'N' -> "Infinitive";
            case 'P' -> "Participle";
            default -> null;
        };
    }

    private static String ordinal(String n) {
        return switch (n) {
            case "1" -> "st";
            case "2" -> "nd";
            case "3" -> "rd";
            default -> "th";
        };
    }

    // ---------------------------------------------------------------- everything else

    private static Part other(String code, String function, String rest, String lemma) {
        Nominal n = nominal(rest);
        String name = switch (function) {
            case "N" -> "Noun";
            case "A" -> "Adjective";
            case "M" -> "Numeral";
            case "RA" -> "Article";
            case "RP" -> "Personal Pronoun";
            case "RD" -> "Demonstrative Pronoun";
            case "RR" -> "Relative Pronoun";
            case "RX" -> "Relative Pronoun";
            case "RI" -> "Interrogative/Indefinite Pronoun";
            case "C" -> "Conjunction";
            case "P" -> "Preposition";
            case "D" -> "Adverb";
            case "X" -> "Particle";
            case "I" -> "Interjection";
            default -> function;
        };
        List<String> words = new ArrayList<>(List.of(name));
        addIfPresent(words, n.caseName, n.number, n.gender, n.degree);
        List<String> parsing = new ArrayList<>(List.of("Function=" + switch (function) {
            case "RA" -> "Definite article";
            case "RP" -> "Personal pronoun";
            case "RD" -> "Demonstrative pronoun";
            case "RR", "RX" -> "Relative pronoun";
            case "RI" -> "Interrogative/Indefinite pronoun";
            default -> name;
        }));
        addItems(parsing, "Case", n.caseName, "Number", n.number, "Gender", n.gender, "Extra", n.degree);

        String robinson = switch (function) {
            case "C" -> "CONJ";
            case "P" -> "PREP";
            case "D" -> "ADV";
            case "X" -> "PRT";
            case "I" -> "INJ";
            case "N" -> n.code().isEmpty() ? "N-PRI" : "N-" + n.code();
            case "M" -> n.code().isEmpty() ? "A-NUI" : "A-" + n.code();
            case "A" -> n.code().isEmpty() ? null : "A-" + n.code() + (n.degreeCode == 0 ? "" : "-" + n.degreeCode);
            case "RA" -> n.code().isEmpty() ? null : "T-" + n.code();
            case "RD" -> n.code().isEmpty() ? null : "D-" + n.code();
            case "RR", "RX" -> n.code().isEmpty() ? null : "R-" + n.code();
            case "RI" -> n.code().isEmpty() ? null : "I-" + n.code();
            case "RP" -> personalPronoun(n, lemma);
            default -> null;
        };
        return new Part(code, String.join(" ", words), robinson, String.join("; ", parsing));
    }

    /** ἐγώ / ἡμεῖς are "P-1GS" style, σύ / ὑμεῖς "P-2GS", αὐτός (3rd person) "P-GSM". */
    private static String personalPronoun(Nominal n, String lemma) {
        if (n.code().isEmpty()) {
            return null;
        }
        String l = lemma == null ? "" : lemma.trim();
        if (l.equals("ἐγώ")) {
            return "P-1" + n.caseCode + n.numberCode;
        }
        if (l.equals("σύ")) {
            return "P-2" + n.caseCode + n.numberCode;
        }
        return "P-" + n.code();
    }

    // ---------------------------------------------------------------- case, number, gender

    /** Case, number, gender and degree read in that order; a missing one is skipped (e.g. "SF" has no case). */
    private record Nominal(char caseCode, char numberCode, char genderCode, char degreeCode,
                           String caseName, String number, String gender, String degree) {
        String code() {
            StringBuilder s = new StringBuilder();
            for (char c : new char[]{caseCode, numberCode, genderCode}) {
                if (c != 0) {
                    s.append(c);
                }
            }
            return s.toString();
        }
    }

    private static Nominal nominal(String s) {
        char[] slots = new char[4];
        String[] allowed = {"NGDAV", "SPD", "MFN", "CS"};
        int slot = 0;
        for (char c : s.toCharArray()) {
            while (slot < 4 && allowed[slot].indexOf(c) < 0) {
                slot++;
            }
            if (slot == 4) {
                break;
            }
            slots[slot++] = c;
        }
        return new Nominal(slots[0], slots[1], slots[2], slots[3],
                caseName(slots[0]), number(slots[1]), gender(slots[2]), degree(slots[3]));
    }

    private static String caseName(char c) {
        return switch (c) {
            case 'N' -> "Nominative";
            case 'G' -> "Genitive";
            case 'D' -> "Dative";
            case 'A' -> "Accusative";
            case 'V' -> "Vocative";
            default -> null;
        };
    }

    private static String number(char c) {
        return switch (c) {
            case 'S' -> "Singular";
            case 'P' -> "Plural";
            case 'D' -> "Dual";
            default -> null;
        };
    }

    private static String gender(char c) {
        return switch (c) {
            case 'M' -> "Masculine";
            case 'F' -> "Feminine";
            case 'N' -> "Neuter";
            default -> null;
        };
    }

    private static String degree(char c) {
        return switch (c) {
            case 'C' -> "Comparative";
            case 'S' -> "Superlative";
            default -> null;
        };
    }

    /** Adds "Key=Value" for each key and value given in pairs, skipping a missing value. */
    private static void addItems(List<String> items, String... keysAndValues) {
        for (int i = 0; i + 1 < keysAndValues.length; i += 2) {
            if (keysAndValues[i + 1] != null) {
                items.add(keysAndValues[i] + "=" + keysAndValues[i + 1]);
            }
        }
    }

    private static void addIfPresent(List<String> words, String... values) {
        for (String v : values) {
            if (v != null) {
                words.add(v);
            }
        }
    }
}
