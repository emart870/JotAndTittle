package com.biblestudy.data;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Plain-English versions of the abbreviations in the Brown-Driver-Briggs and Strong's Hebrew lexicons. */
final class BdbAbbreviations {

    private BdbAbbreviations() {
    }

    private static final Map<String, String> WORDS = Map.ofEntries(
            Map.entry("n", "noun"), Map.entry("vb", "verb"), Map.entry("adj", "adjective"),
            Map.entry("adv", "adverb"), Map.entry("prep", "preposition"), Map.entry("conj", "conjunction"),
            Map.entry("interj", "interjection"), Map.entry("pron", "pronoun"), Map.entry("subst", "noun"),
            Map.entry("part", "particle"), Map.entry("m", "masculine"), Map.entry("f", "feminine"),
            Map.entry("pl", "plural"), Map.entry("du", "dual"), Map.entry("coll", "collective"),
            Map.entry("pr", "proper name"), Map.entry("loc", "of a place"), Map.entry("gent", "of a people"),
            Map.entry("terr", "of a region"), Map.entry("div", "of a god"), Map.entry("mont", "of a mountain"),
            Map.entry("fl", "of a river"), Map.entry("denom", "formed from a noun"), Map.entry("verb", "verbal"),
            Map.entry("abst", "abstract"), Map.entry("concr", "concrete"), Map.entry("indecl", "indeclinable"),
            Map.entry("interrog", "interrogative"), Map.entry("demonstr", "demonstrative"),
            Map.entry("cstr", "construct"), Map.entry("sg", "singular"), Map.entry("collect", "collective"));

    /** "n.pr.m" to "noun, proper name, masculine"; unknown parts are kept as written. */
    static String partOfSpeech(String raw) {
        List<String> out = new ArrayList<>();
        for (String token : raw.replaceAll("[\\[\\]?]", " ").split("[.\\s]+")) {
            if (token.isBlank()) {
                continue;
            }
            String word = WORDS.get(token.toLowerCase());
            out.add(word != null ? word : token);
        }
        String text = String.join(", ", out).replace("noun, proper name", "proper name");
        return text.isEmpty() ? raw : text;
    }

    private static final Map<String, String> STEMS = Map.ofEntries(
            Map.entry("Hiph", "Hiphil"), Map.entry("Niph", "Niphal"), Map.entry("Pi", "Piel"),
            Map.entry("Pu", "Pual"), Map.entry("Hithp", "Hithpael"), Map.entry("Hoph", "Hophal"),
            Map.entry("Pe", "Peal"), Map.entry("Pa", "Pael"), Map.entry("Haph", "Haphel"),
            Map.entry("Pilp", "Pilpel"), Map.entry("Hithpe", "Hithpeel"), Map.entry("Hithpa", "Hithpaal"),
            Map.entry("Po", "Poel"), Map.entry("Pō‛", "Poel"),
            Map.entry("Hithpalp", "Hithpalpel"), Map.entry("Hithpo", "Hithpoel"), Map.entry("Hithpō‛", "Hithpoel"),
            Map.entry("Hothp", "Hothpaal"),
            Map.entry("Hithpol", "Hithpolel"), Map.entry("Pe‛îl", "Peil"));

    /** "Hiph" to "Hiphil". */
    static String stem(String raw) {
        String key = raw.replaceAll("[.\\s]+$", "").trim();
        return STEMS.getOrDefault(key, key);
    }

    private static final Map<String, String> STEM_MEANINGS = Map.of(
            "Qal", "simple action",
            "Niphal", "passive or reflexive of Qal",
            "Piel", "intensive action",
            "Pual", "passive of Piel",
            "Hiphil", "causes the action",
            "Hophal", "passive of Hiphil",
            "Hithpael", "reflexive: acting on or for oneself");

    /** A short plain-English note on a main Hebrew verb stem, or null. */
    static String stemMeaning(String stem) {
        return STEM_MEANINGS.get(stem);
    }

    private static final Map<String, String> STRONG_POS = Map.ofEntries(
            Map.entry("n", "noun"), Map.entry("n-m", "noun, masculine"), Map.entry("n-f", "noun, feminine"),
            Map.entry("v", "verb"), Map.entry("a", "adjective"), Map.entry("a-m", "adjective, masculine"),
            Map.entry("a-f", "adjective, feminine"), Map.entry("adv", "adverb"), Map.entry("d", "adverb"),
            Map.entry("prep", "preposition"), Map.entry("conj", "conjunction"), Map.entry("c", "conjunction"),
            Map.entry("inj", "interjection"), Map.entry("i", "interjection"), Map.entry("p", "pronoun"),
            Map.entry("prt", "particle"), Map.entry("n-pr", "proper name"), Map.entry("np", "proper name"),
            Map.entry("n-pr-m", "name of a man"), Map.entry("n-pr-f", "name of a woman"),
            Map.entry("n-pr-loc", "name of a place"), Map.entry("x", "particle"));

    /** Strong's "n-pr-m n-pr-loc" to "name of a man, name of a place". */
    static String strongPartOfSpeech(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        List<String> out = new ArrayList<>();
        for (String token : raw.trim().split("\\s+")) {
            out.add(STRONG_POS.getOrDefault(token, token));
        }
        return String.join(", ", out);
    }
}
