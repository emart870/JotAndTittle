package com.biblestudy.model;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A verse's English cut into its words, so a cross-reference can be attached to one of them. Each piece of text
 * between spaces is one token, numbered from 0: the marks before it ("“"), the word ("loved"), the marks after it
 * (",”") and the space that follows. A token with no letter or digit (a dash standing alone) has an empty word.
 */
public final class VerseWords {

    private VerseWords() {
    }

    public record Token(String pre, String word, String post, String space) {
        /** Not called isWord: Thymeleaf would read that as the word itself. */
        public boolean hasWord() {
            return !word.isEmpty();
        }
    }

    private static final Pattern CHUNK = Pattern.compile("(\\S+)(\\s*)");
    private static final Pattern PARTS = Pattern.compile("^([^\\p{L}\\p{N}]*)(.*?)([^\\p{L}\\p{N}]*)$");

    public static List<Token> split(String text) {
        List<Token> out = new ArrayList<>();
        if (text == null) {
            return out;
        }
        Matcher m = CHUNK.matcher(text);
        while (m.find()) {
            String chunk = m.group(1);
            Matcher p = PARTS.matcher(chunk);
            if (p.matches() && !p.group(2).isEmpty()) {
                out.add(new Token(p.group(1), p.group(2), p.group(3), m.group(2)));
            } else {
                out.add(new Token(chunk, "", "", m.group(2)));
            }
        }
        return out;
    }
}
