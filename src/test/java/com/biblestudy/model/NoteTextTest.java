package com.biblestudy.model;

import com.biblestudy.model.NoteText.Line;
import com.biblestudy.model.NoteText.LineKind;
import com.biblestudy.model.NoteText.Span;
import com.biblestudy.model.NoteText.SpanKind;
import com.biblestudy.model.NoteText.VerseLink;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NoteTextTest {

    private static Book book(String code) {
        return Books.find(code).orElseThrow();
    }

    @Test
    void boldAndItalicLoseTheirMarks() {
        List<Span> spans = NoteText.parse("God's love reaches **the whole world**, *not one nation*.").get(0).spans();
        assertThat(spans).extracting(Span::text)
                .containsExactly("God's love reaches ", "the whole world", ", ", "not one nation", ".");
        assertThat(spans.get(1).bold()).isTrue();
        assertThat(spans.get(1).italic()).isFalse();
        assertThat(spans.get(3).italic()).isTrue();
        // italics inside bold, and a lone star left alone
        List<Span> inner = NoteText.parse("**a *b* c** and 2 * 3").get(0).spans();
        assertThat(inner).extracting(Span::text).containsExactly("a ", "b", " c", " and 2 * 3");
        assertThat(inner.get(1).bold()).isTrue();
        assertThat(inner.get(1).italic()).isTrue();
    }

    @Test
    void listsQuotesAndWhereEachLineIs() {
        String text = "Gave:\n• a gift\n\t- not a loan\n> We love because He first loved us.\n\n* starred";
        List<Line> lines = NoteText.parse(text);
        assertThat(lines).extracting(Line::kind).containsExactly(LineKind.TEXT, LineKind.LIST, LineKind.LIST,
                LineKind.QUOTE, LineKind.TEXT, LineKind.LIST);
        assertThat(lines.get(2).level()).isEqualTo(1);
        assertThat(lines.get(2).plain()).isEqualTo("• not a loan");
        assertThat(lines.get(3).plain()).isEqualTo("We love because He first loved us.");
        assertThat(lines.get(4).blank()).isTrue();
        assertThat(text.substring(lines.get(1).start(), lines.get(1).end())).isEqualTo("• a gift");
        assertThat(lines.get(5).end()).isEqualTo(text.length());
    }

    @Test
    void tags() {
        assertThat(NoteText.tags("Love that gives #Love #promises, not #love again; C# and &#39; aren't tags. #end-"))
                .containsExactly("love", "promises", "end");
        Span tag = NoteText.parse("#salvation").get(0).spans().get(0);
        assertThat(tag.kind()).isEqualTo(SpanKind.TAG);
        assertThat(tag.text()).isEqualTo("#salvation");
    }

    @Test
    void verseReferences() {
        List<VerseLink> refs = NoteText.verses(
                "Back to Numbers 21:9, then 1 John 4:9-11, Ps 23:1, Song of Solomon 2:4 and Gen. 1:1. Verse 3:16 isn't one.");
        assertThat(refs).containsExactly(
                new VerseLink(book("Num"), 21, 9, 9),
                new VerseLink(book("1Jn"), 4, 9, 11),
                new VerseLink(book("Psa"), 23, 1, 1),
                new VerseLink(book("Sng"), 2, 4, 4),
                new VerseLink(book("Gen"), 1, 1, 1));
        assertThat(refs.get(1).covers(book("1Jn"), 4, 10)).isTrue();
        assertThat(refs.get(1).covers(book("1Jn"), 4, 12)).isFalse();
        Span span = NoteText.parse("see John 3:16.").get(0).spans().get(1);
        assertThat(span.text()).isEqualTo("John 3:16");
    }

    @Test
    void strongsNumbers() {
        List<Span> spans = NoteText.parse("“Loved” is G25; God is H430, not H2O or G25a.").get(0).spans();
        assertThat(spans).filteredOn(s -> s.kind() == SpanKind.STRONGS).extracting(Span::strongs)
                .containsExactly("G0025", "H0430");
    }
}
