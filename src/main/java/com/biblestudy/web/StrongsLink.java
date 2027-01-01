package com.biblestudy.web;

import com.biblestudy.model.Book;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * The address of a Strong's page with what is picked on it: the LXX, and some of the word's forms, as one spelling
 * ({@code form=ἠγάπησεν}), one grammar of it ({@code grammar=V-AAI-3S}) or a kind of form ({@code kind=time:past},
 * {@code kind=Case:Dative}). A link to a book or a chapter keeps the forms.
 */
record StrongsLink(String display, boolean lxx, String form, String grammar, String kind) {

    /** {@code form=here}: the form of the occurrence that {@code at} names ("Jhn.3.16.5": John 3:16, word 5). */
    static final String HERE = "here";

    static StrongsLink all(String display, boolean lxx) {
        return new StrongsLink(display, lxx, null, null, null);
    }

    StrongsLink everyForm() {
        return all(display, lxx);
    }

    StrongsLink withForm(String spelling, String code) {
        return new StrongsLink(display, lxx, spelling, code, null);
    }

    StrongsLink withKind(String kind) {
        return new StrongsLink(display, lxx, null, null, kind);
    }

    String url() {
        return url(null, null);
    }

    String url(Book book, Integer chapter) {
        return url(book, chapter, null, null);
    }

    String url(Book book, Integer chapter, Integer page, String at) {
        StringBuilder out = new StringBuilder("/strongs/").append(display);
        add(out, "form", form);
        add(out, "grammar", grammar);
        add(out, "kind", kind);
        add(out, "book", book == null ? null : book.code());
        add(out, "chapter", chapter);
        add(out, "page", page);
        add(out, "at", at);
        add(out, "text", lxx ? "lxx" : null);
        return out.toString();
    }

    private static void add(StringBuilder out, String name, Object value) {
        if (value != null) {
            out.append(out.indexOf("?") < 0 ? '?' : '&').append(name).append('=')
                    .append(URLEncoder.encode(value.toString(), StandardCharsets.UTF_8));
        }
    }
}
