package com.biblestudy.model;

import com.biblestudy.model.GrammarCode.Fact;
import com.biblestudy.model.GrammarCode.Segment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Writes what a grammar code means in plain English, built from its pieces so that every piece of the Grammar
 * column has words of its own in the meaning, marked in the same colour. V-AAI-3S reads: "<u>an action</u>
 * <u>that happened, as a simple event ('did')</u>, <u>stated as a fact</u>, <u>done by</u> <u>one</u> person or
 * thing <u>being talked about (he, she or it)</u>": part of speech, tense, mood, voice, number, person.
 */
final class GrammarMeaning {

    private GrammarMeaning() {
    }

    static List<Segment> explain(GrammarCode g) {
        Sentence s = compose(g);
        if (s == null) {
            return List.of();
        }
        s.leftovers();
        return s.segments();
    }

    /** The pieces of a code that the sentence has no words for (should be none; the tests check every code). */
    static List<Fact> unexplained(GrammarCode g) {
        Sentence s = compose(g);
        return s == null ? List.of() : s.unused();
    }

    private static Sentence compose(GrammarCode g) {
        List<Fact> facts = g.facts();
        if (facts.isEmpty()) {
            return null;
        }
        Sentence s = new Sentence(facts);
        if (g.hebrew()) {
            hebrew(s);
        } else {
            greek(s, g.code());
        }
        s.extras();
        return s;
    }

    // ================================================================ Greek

    private static void greek(Sentence s, String code) {
        String fn = s.value("Function");
        Fact pos = s.get("Function");
        if ("Verb".equals(fn)) {
            greekVerb(s);
            return;
        }
        boolean tail = s.has("Case") || s.has("Number") || s.has("Gender") || s.has("Person");
        if ("Possessive pronoun".equals(fn)) {
            s.hl(pos, "a word showing whose something is");
            s.text(",");
            s.hl(s.get("Person"), possessor(s.value("Person")));
            s.text(", describing");
            nominal(s, true, Kind.POSSESSIVE);
            return;
        }
        if (tail && "Noun".equals(fn)) {
            s.text("a word for");
            nominal(s, true, null, true);
            return;
        }
        String lead = tail ? greekLead(fn) : null;
        if (lead != null) {
            s.hl(pos, lead);
            nominal(s, true, kind(fn));
            return;
        }
        s.hl(pos, greekAlone(fn, code));
    }

    /** Words before "one male person or thing ..." for a word that has case, number or gender. */
    private static String greekLead(String fn) {
        if (fn == null) {
            return null;
        }
        return switch (fn) {
            case "Noun" -> "a word for";
            case "Adjective" -> "describing";
            case "Numeral" -> "a number describing";
            case "Definite article" -> "'the', pointing to";
            case "Personal pronoun" -> "a word standing in for";
            case "Demonstrative pronoun" -> "a pointing word ('this', 'that') for";
            case "Demonstrative pronoun+Conjunction" -> "a joining and pointing word ('and this') for";
            case "Relative pronoun" -> "a linking word ('who', 'which') for";
            case "Interrogative pronoun" -> "a question word ('who?', 'which?') about";
            case "Indefinite pronoun" -> "a word for someone or something not named ('a certain', 'any') —";
            case "Interrogative/Indefinite pronoun" -> "a question word or a word for someone not named ('who?', 'a certain') —";
            case "Reflexive pronoun" -> "a word pointing back to the subject ('-self') for";
            case "Reciprocal pronoun" -> "a word meaning 'one another' for";
            case "Correlative pronoun" -> "a matching word ('such', 'as great as') for";
            case "Correlative or Interrogative pronoun" -> "a matching or question word ('such', 'how great?') for";
            default -> "a word (" + fn.toLowerCase() + ") for";
        };
    }

    /** A word with nothing but its part of speech. */
    private static String greekAlone(String fn, String code) {
        if (fn == null) {
            return "a word";
        }
        return switch (fn) {
            case "Adverb", "Adverb or adverb and particle combined" -> "a word saying how, when or where something happens";
            case "Conjunction" -> code != null && code.startsWith("COND")
                    ? "a joining word that sets a condition ('if')" : "a joining word ('and', 'but', 'or')";
            case "Preposition" -> "a word for position or relationship ('in', 'to', 'from')";
            case "Interjection" -> "an exclamation ('O!', 'look!')";
            case "Particle", "Particle or Disjunctive" -> "a small word adding emphasis or contrast";
            case "Interrogative Particle" -> "a small word that makes a question";
            case "Negative Particle" -> "a small word meaning 'not'";
            case "Indeclinable Proper Noun" -> "a name that never changes its form";
            case "Indeclinable Noun of Other type" -> "a word that never changes its form";
            case "Aramaic transliterated word" -> "an Aramaic word written in Greek letters";
            case "Noun" -> "a word for a person or thing";
            case "Adjective", "Numeral" -> "a describing word";
            default -> "a word (" + fn.toLowerCase() + ")";
        };
    }

    /** Which pronouns to give as examples for a person ("he" for a verb, "himself" for a reflexive pronoun). */
    private static Kind kind(String fn) {
        if ("Reflexive pronoun".equals(fn)) {
            return Kind.REFLEXIVE;
        }
        return "Personal pronoun".equals(fn) ? Kind.PRONOUN : null;
    }

    private static void greekVerb(Sentence s) {
        Fact mood = s.get("Mood") != null ? s.get("Mood") : s.get("Form");
        String m = mood == null ? null : mood.value();
        boolean indicative = "Indicative".equals(m);
        s.hl(s.get("Function"), "an action");
        if (indicative || mood == null) {
            s.hl(s.get("Tense"), greekTense(s.value("Tense"), true));
            s.text(",");
            s.hl(mood, greekMood(m));
        } else {
            s.hl(mood, greekMood(m));
            s.text(",");
            s.hl(s.get("Tense"), greekTense(s.value("Tense"), false));
        }
        s.text(",");
        Fact voice = s.get("Voice");
        String v = voice == null ? null : voice.value();
        if (voice == null) {
            s.text("done by");
        } else {
            s.hl(voice, greekVoice(v));
        }
        agent(s, Kind.VERB);
        if ("Middle".equals(v)) {
            s.text(",");
            s.hl(voice, "for or to themselves");
        } else if ("Middle or Passive".equals(v)) {
            s.text(",");
            s.hl(voice, "or by them for themselves");
        } else if (v != null && v.endsWith("Deponent")) {
            s.text(",");
            s.hl(voice, "with a " + v.substring(0, v.length() - " Deponent".length()).toLowerCase()
                    + " form but an active meaning");
        }
    }

    private static String greekTense(String tense, boolean indicative) {
        if (tense == null) {
            return null;
        }
        String t = tense.startsWith("2nd ") ? tense.substring(4) : tense;
        return switch (t) {
            case "Present" -> indicative ? "that is happening now ('does', 'is doing')" : "as something ongoing ('keep doing')";
            case "Imperfect" -> "that was going on in the past ('was doing')";
            case "Future" -> "that will happen ('will do')";
            case "Aorist" -> indicative ? "that happened, as a simple event ('did')" : "as a single event, not ongoing";
            case "Perfect" -> indicative ? "that has happened, and its result still stands ('has done')"
                    : "as finished, with its result still standing";
            case "Pluperfect" -> "that had happened, and its result still stood ('had done')";
            case "indefinite tense" -> "with no tense shown";
            default -> "(" + t.toLowerCase() + ")";
        };
    }

    private static String greekMood(String mood) {
        if (mood == null) {
            return null;
        }
        return switch (mood) {
            case "Indicative" -> "stated as a fact";
            case "Subjunctive" -> "that may happen (possible or intended)";
            case "Optative" -> "wished for ('may it …')";
            case "Imperative" -> "given as a command";
            case "Participle" -> "as an '-ing' word (describing someone or something)";
            case "Infinitive" -> "as a 'to …' word";
            default -> "(" + mood.toLowerCase() + ")";
        };
    }

    private static String greekVoice(String voice) {
        return switch (voice) {
            case "Active", "impersonal active" -> "done by";
            case "Middle" -> "done by";
            case "Passive" -> "done to";
            case "Middle or Passive" -> "done to";
            case "Middle Deponent", "Passive Deponent", "Middle or Passive Deponent" -> "done by";
            case "indefinite voice" -> "done by or to";
            default -> "done (" + voice.toLowerCase() + ") by";
        };
    }

    /** Owner of a possessive pronoun: "1st Person", "2nd Singular", "2nd Plural", "3rd". */
    private static String possessor(String person) {
        if (person == null) {
            return null;
        }
        return switch (personNumber(person)) {
            case 1 -> "belonging to the person or people speaking (my, our)";
            case 2 -> person.contains("Singular") ? "belonging to the one person being spoken to (your)"
                    : person.contains("Plural") ? "belonging to the people being spoken to (your, plural)"
                    : "belonging to the person or people being spoken to (your)";
            default -> "belonging to the person or thing being talked about (his, her, its, their)";
        };
    }

    // ================================================================ Hebrew and Aramaic

    private static void hebrew(Sentence s) {
        String fn = s.value("Function");
        Fact pos = s.get("Function");
        Fact type = s.get("Form");
        String t = type == null ? null : type.value();
        if (fn == null) {
            return;
        }
        switch (fn) {
            case "Verb" -> hebrewVerb(s);
            case "Noun", "Adjective" -> {
                String g = s.value("Gender");
                if (fn.equals("Noun") && !"Location".equals(g) && !"Title".equals(g)) {
                    s.text("a word for");
                    nominal(s, false, null, true);
                } else if (fn.equals("Noun")) {
                    s.hl(pos, "a word for"); // "a word for a place": the place is the gender
                    nominal(s, false, null);
                } else {
                    s.hl(pos, "describing");
                    nominal(s, false, null);
                }
                if (type != null) {
                    s.hl(type, "(" + hebrewType(t, fn) + ")");
                }
                state(s);
            }
            case "Pronoun" -> {
                s.hl(type, hebrewPronounType(t));
                s.hl(pos, "pronoun, standing in for");
                nominal(s, false, Kind.PRONOUN);
                if ("Interrogative".equals(t)) {
                    s.text("('who?', 'what?')");
                }
            }
            case "Suffix" -> {
                s.hl(pos, "an ending joined to the word");
                if (s.has("Person") || s.has("Number") || s.has("Gender")) {
                    s.text(",");
                    s.hl(type, "standing in for");
                    nominal(s, false, Kind.SUFFIX);
                } else if (type != null) {
                    s.text(",");
                    s.hl(type, hebrewSuffix(t));
                }
            }
            case "Particle" -> {
                s.hl(pos, "a small word");
                s.hl(type, hebrewParticle(t));
            }
            case "Preposition" -> {
                s.hl(pos, "a word for position or relationship ('in', 'to', 'from')");
                if (type != null) {
                    s.text(",");
                    s.hl(type, "Definite".equals(t) ? "joined with 'the'" : t.toLowerCase());
                }
            }
            case "Conjunction" -> {
                s.hl(pos, "a joining word ('and', 'but')");
                if (type != null) {
                    s.text(",");
                    s.hl(type, "Consecutive".equals(t) ? "continuing the story ('and then')" : t.toLowerCase());
                }
            }
            case "Adverb" -> s.hl(pos, "a word saying how, when or where something happens");
            default -> s.hl(pos, "a word (" + fn.toLowerCase() + ")");
        }
    }

    private static void hebrewVerb(Sentence s) {
        Fact stem = s.get("Stem");
        Fact form = s.get("Form");
        s.hl(s.get("Function"), "an action");
        if (stem != null) {
            s.hl(stem, stemKind(stem.notes().get("Action"), stem.value()));
        }
        s.text(",");
        if (form != null) {
            s.hl(form, hebrewForm(form.value(), form.notes().get("Mood")));
            s.text(",");
        }
        String voice = stem == null ? null : stem.notes().get("Voice");
        if (stem == null) {
            s.text("done by");
        } else {
            s.hl(stem, switch (voice == null ? "" : voice) {
                case "Passive" -> "done to";
                case "Reflexive/iterative" -> "done to or for oneself (or again and again) by";
                default -> "done by";
            });
        }
        agent(s, Kind.VERB);
        state(s);
    }

    private static String stemKind(String action, String stem) {
        if (action == null) {
            return "(" + stem + ")";
        }
        return switch (action) {
            case "Simple" -> "with its plain, everyday meaning (nothing added)";
            case "Intensive/resultive/transtive" -> "made stronger or more thorough (like 'smash' rather than 'break')";
            case "Causative/declarative" -> "made to happen by someone (like 'feed', which is 'make eat')";
            default -> "in its " + action.toLowerCase() + " form";
        };
    }

    /** "Perfect", "Imperfect" with its mood note ("Jussive"), "Consecutive Imperfect", "Participle passive" ... */
    private static String hebrewForm(String form, String mood) {
        String md = mood == null ? "" : mood.toLowerCase();
        return switch (form) {
            case "Perfect" -> md.contains("jussive") ? "as a finished action ('did'), or a wish"
                    : "as a finished action (usually past: 'did')";
            case "Imperfect" -> switch (md) {
                case "cohortative" -> "as a wish or resolve ('let me …', 'let us …')";
                case "jussive" -> "as a wish or mild command ('let …', 'may …')";
                case "indicative/cohortative" -> "as an unfinished action ('will do'), or a wish ('let me …')";
                case "indicative/jussive" -> "as an unfinished action ('will do'), or a wish ('may …')";
                default -> "as an unfinished action (usually future or ongoing: 'will do', 'does')";
            };
            case "Consecutive Imperfect" -> "as the next event in a story ('and then … did')";
            case "Consecutive Perfect" -> "as the next step of what will happen ('and then … will do')";
            case "Conjunction+Imperfect" -> "joined to 'and', as an unfinished action ('and … will do')";
            case "Imperative" -> "given as a command";
            case "Infinitive" -> "as a 'to …' word";
            case "Participle" -> "as an '-ing' word (ongoing: 'doing')";
            case "Participle passive" -> "as an '-ed' word (having had it done: 'done')";
            default -> "(" + form.toLowerCase() + ")";
        };
    }

    private static String hebrewType(String type, String fn) {
        return switch (type) {
            case "Common" -> fn.equals("Noun") ? "an ordinary noun, not a name" : "an ordinary describing word";
            case "Proper" -> "a name";
            case "Gentilic" -> "a people group, like 'Israelite'";
            case "Title" -> "a title";
            case "Numerical" -> "a number, like 'two'";
            case "Numerical position" -> "a place in order, like 'second'";
            default -> type.toLowerCase();
        };
    }

    private static String hebrewPronounType(String type) {
        if (type == null) {
            return "a";
        }
        return switch (type) {
            case "Personal" -> "a personal";
            case "Interrogative" -> "a question";
            case "Demonstrative" -> "a pointing ('this', 'that')";
            case "Relative" -> "a linking ('who', 'which')";
            default -> "a " + type.toLowerCase();
        };
    }

    private static String hebrewSuffix(String type) {
        return switch (type) {
            case "Directional" -> "showing direction ('towards …')";
            case "Paragogic Hé" -> "an extra letter (ה) adding emphasis";
            case "Paragogic Nun" -> "an extra letter (נ) adding emphasis";
            default -> type.toLowerCase();
        };
    }

    private static String hebrewParticle(String type) {
        if (type == null) {
            return null;
        }
        if (type.startsWith("Definite")) {
            return "meaning 'the' (pointing to a specific person or thing)";
        }
        return switch (type) {
            case "Conditional" -> "meaning 'if' (a condition follows)";
            case "Interrogative" -> "that makes a question";
            case "Interjection" -> "of exclamation ('oh!', 'look!')";
            case "Demonstrative" -> "pointing to a specific person or thing ('this', 'that')";
            case "Negative" -> "meaning 'not'";
            case "Object indicator" -> "marking the object, the person or thing the action is done to (usually not translated)";
            case "Relative" -> "linking back to someone or something ('who', 'which', 'that')";
            default -> "(" + type.toLowerCase() + ")";
        };
    }

    private static void state(Sentence s) {
        Fact state = s.get("State");
        if (state == null) {
            return;
        }
        s.text(",");
        s.hl(state, switch (state.value()) {
            case "Absolute" -> "complete on its own (just 'king', not 'king of …')";
            case "Construct" -> "linked to the next word with 'of' ('king of …')";
            case "Definite" -> "with 'the' built in ('the king')";
            default -> state.value().toLowerCase();
        });
    }

    // ================================================================ shared: who or what

    /** Which example pronouns go with a person; a possessive pronoun's person is its owner, said before. */
    private enum Kind { VERB, PRONOUN, REFLEXIVE, SUFFIX, POSSESSIVE }

    /** Who does (or receives) a verb's action: the person, or the participle's case, or "someone". */
    private static void agent(Sentence s, Kind kind) {
        if (s.has("Person") || s.has("Number") || s.has("Gender") || s.has("Case")) {
            nominal(s, true, kind);
        } else {
            s.text("someone");
        }
    }

    /**
     * "one female person or thing that is doing something (the subject)": number, gender, the person (or plain
     * "person or thing"), case. {@code withCase} false leaves the case out (Hebrew has none).
     */
    private static void nominal(Sentence s, boolean withCase, Kind kind) {
        nominal(s, withCase, kind, false);
    }

    /**
     * "one female person or thing that is the subject ...": number, gender, who (with the person, if any), case.
     * The words "person or thing" are the noun itself for a noun ({@code noun}), so they take the part-of-speech
     * colour; for anything else they belong with the gender ("male person or thing") or stay plain.
     * {@code withCase} false leaves the case out (Hebrew has none).
     */
    private static void nominal(Sentence s, boolean withCase, Kind kind, boolean noun) {
        Fact number = s.get("Number");
        Fact gender = s.get("Gender");
        Fact person = kind == Kind.POSSESSIVE ? null : s.get("Person");
        String g = gender == null ? null : gender.value();
        if (g != null && (g.equals("Location") || g.equals("Title"))) {
            if (number != null) {
                s.hl(number, numberWord(number.value()));
            }
            s.hl(gender, g.equals("Location") ? "a place" : "a title");
        } else {
            boolean dual = number != null && number.value().equals("Dual");
            int p = person == null ? 3 : personNumber(person.value());
            String who = p == 3 ? (dual ? "people or things" : "person or thing") : (dual ? "people" : "person");
            if (noun || gender != null) {
                if (number != null) {
                    s.hl(number, numberWord(number.value()));
                } else {
                    s.text("a");
                }
                if (noun) {
                    if (gender != null) {
                        s.hl(gender, genderWord(g));
                    }
                    s.hl(s.get("Function"), who);
                } else {
                    s.hl(gender, genderWord(g) + " " + who);
                }
            } else if (number != null) {
                // No gender (a Greek verb, "I", "you"): "person or thing" goes with the number, "one person or thing"
                s.hl(number, numberWord(number.value()) + " " + who);
            } else {
                s.text("a " + who);
            }
            if (person != null) {
                s.hl(person, personWords(person.value(), number == null ? null : number.value(), g, kind));
            }
        }
        if (withCase && s.has("Case")) {
            s.hl(s.get("Case"), caseWords(s.value("Case")));
        }
    }


    private static String numberWord(String number) {
        return switch (number) {
            case "Singular" -> "one";
            case "Plural" -> "more than one";
            case "Dual" -> "two";
            default -> number.toLowerCase();
        };
    }

    private static String genderWord(String gender) {
        return switch (gender) {
            case "Masculine" -> "male";
            case "Feminine" -> "female";
            case "Neuter" -> "neuter (not male or female)";
            case "Either gender" -> "male or female";
            default -> gender.toLowerCase();
        };
    }

    private static String caseWords(String c) {
        return switch (c) {
            case "Nominative" -> "that is the subject (who or what the sentence is about)";
            case "Accusative" -> "that is the object (something is done to it)";
            case "Genitive" -> "that something belongs to or comes from ('of')";
            case "Dative" -> "that something is given to or done for ('to', 'for', 'in')";
            case "Vocative" -> "being called or spoken to directly ('O …')";
            default -> "(" + c.toLowerCase() + ")";
        };
    }

    /** 1, 2 or 3 from "1st", "1st Person", "2nd Singular", "First", "Second", "Third". */
    private static int personNumber(String person) {
        char c = person.charAt(0);
        if (c == '1' || person.startsWith("First")) {
            return 1;
        }
        if (c == '2' || person.startsWith("Second")) {
            return 2;
        }
        return 3;
    }

    /** "being talked about (he)": which person, with example pronouns for the number and gender. */
    private static String personWords(String person, String number, String gender, Kind kind) {
        int p = personNumber(person);
        boolean plural = number != null && !number.equals("Singular") || person.contains("Plural");
        String who = switch (p) {
            case 1 -> "speaking or writing";
            case 2 -> "being spoken or written to";
            default -> "being talked about";
        };
        return who + " (" + pronouns(p, plural, gender, kind == null || kind == Kind.POSSESSIVE ? Kind.VERB : kind) + ")";
    }

    private static String pronouns(int person, boolean plural, String gender, Kind kind) {
        String g = gender == null ? "" : gender;
        return switch (kind) {
            case VERB -> switch (person) {
                case 1 -> plural ? "we" : "I";
                case 2 -> plural ? "you all" : "you";
                default -> plural ? "they" : third(g, "he", "she", "it", "he, she or it");
            };
            case PRONOUN -> switch (person) {
                case 1 -> plural ? "we, us" : "I, me";
                case 2 -> plural ? "you all" : "you";
                default -> plural ? "they, them" : third(g, "he, him", "she, her", "it", "he, she or it");
            };
            case REFLEXIVE -> switch (person) {
                case 1 -> plural ? "ourselves" : "myself";
                case 2 -> plural ? "yourselves" : "yourself";
                default -> plural ? "themselves" : third(g, "himself", "herself", "itself", "himself, herself or itself");
            };
            case SUFFIX, POSSESSIVE -> switch (person) {
                case 1 -> plural ? "us, our" : "me, my";
                case 2 -> plural ? "you all, your" : "you, your";
                default -> plural ? "them, their" : third(g, "him, his", "her", "it, its", "him, her or it");
            };
        };
    }

    private static String third(String gender, String male, String female, String neuter, String any) {
        return switch (gender) {
            case "Masculine" -> male;
            case "Feminine" -> female;
            case "Neuter" -> neuter;
            default -> any;
        };
    }

    // ================================================================ extra pieces (Greek)

    private static String extraWords(Fact f) {
        String v = f.value();
        return switch (v) {
            case "Attic Greek form" -> "an older Attic Greek spelling";
            case "Comparative" -> "comparing ('more …')";
            case "Superlative" -> "the most, or very ('most …')";
            case "Contracted form" -> "a shortened, contracted spelling";
            case "Negative" -> "saying 'not'";
            case "Interrogative" -> "asking a question";
            case "Numeral" -> "a number";
            case "Abbreviated" -> "abbreviated";
            case "Abbreviated Numeral" -> "a number written as a letter";
            case "Aeolic" -> "an Aeolic dialect spelling";
            case "Apocopated form" -> "a shortened spelling";
            case "IRRegular or impure form" -> "an irregular spelling";
            case "Indeclinable Letter" -> "a letter of the alphabet, which never changes its form";
            case "Transitive" -> "acting on an object";
            case "Indeclinable Numeral" -> "a number that never changes its form";
            case "Individual" -> "the name of a person";
            case "Location" -> "the name of a place";
            case "Gentilic" -> "the name of a people group";
            case "Person Gentilic" -> "a people group named after a person";
            case "Location Gentilic" -> "people from a named place";
            case "Individual Gentilic" -> "a person named for a people group";
            case "Title" -> "a title";
            case "Title Gentilic" -> "a title for a people group";
            case "Type" -> "the name of a kind of thing";
            case "Person name Transcribed from Aramaic" -> "a person's name taken over from Aramaic";
            case "Transcribed from Aramaic" -> "a word taken over from Aramaic";
            case "Transcribed from Hebrew" -> "a word taken over from Hebrew";
            case "Title Transcribed from Aramaic" -> "a title taken over from Aramaic";
            case "Title Transcribed from Hebrew" -> "a title taken over from Hebrew";
            default -> v.toLowerCase();
        };
    }

    // ================================================================ the sentence being built

    private static final class Sentence {
        private final List<Fact> facts;
        private final Map<String, Fact> byKey = new LinkedHashMap<>();
        private final Set<Fact> used = Collections.newSetFromMap(new IdentityHashMap<>());
        private final List<Segment> out = new ArrayList<>();

        Sentence(List<Fact> facts) {
            this.facts = facts;
            for (Fact f : facts) {
                if (!f.slot().equals("extra")) {
                    byKey.putIfAbsent(f.key(), f);
                }
            }
        }

        Fact get(String key) {
            return byKey.get(key);
        }

        String value(String key) {
            Fact f = byKey.get(key);
            return f == null ? null : f.value();
        }

        boolean has(String key) {
            return byKey.containsKey(key);
        }

        void text(String text) {
            add(text, null, null);
        }

        /** The words for one fact, in its colour. Nothing if there is no such fact or no words. */
        void hl(Fact f, String text) {
            if (f == null || text == null || text.isEmpty()) {
                return;
            }
            used.add(f);
            add(text, f.slot(), f.label());
        }

        /** Extra pieces (Attic spelling, the name of a place ...) after the rest. */
        void extras() {
            for (Fact f : facts) {
                if (f.slot().equals("extra") && !used.contains(f)) {
                    text(",");
                    hl(f, extraWords(f));
                }
            }
        }

        /** Anything still without words gets its own English in brackets, so no piece goes unmarked. */
        void leftovers() {
            for (Fact f : unused()) {
                hl(f, "(" + f.words().toLowerCase() + ")");
            }
        }

        List<Fact> unused() {
            return facts.stream().filter(f -> !used.contains(f)).toList();
        }

        List<Segment> segments() {
            return List.copyOf(out);
        }

        private void add(String text, String slot, String label) {
            if (text.isEmpty()) {
                return;
            }
            if (!out.isEmpty()) {
                String prev = out.get(out.size() - 1).text();
                char last = prev.charAt(prev.length() - 1);
                char first = text.charAt(0);
                if (!Character.isWhitespace(last) && last != '(' && ",.;:)".indexOf(first) < 0) {
                    append(" ", null, null);
                }
            }
            append(text, slot, label);
        }

        /** Plain text joins the plain text before it, so the page gets fewer pieces. */
        private void append(String text, String slot, String label) {
            int lastIndex = out.size() - 1;
            if (slot == null && lastIndex >= 0 && out.get(lastIndex).slot() == null) {
                out.set(lastIndex, new Segment(out.get(lastIndex).text() + text, null, null));
            } else {
                out.add(new Segment(text, slot, label));
            }
        }
    }
}
