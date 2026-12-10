package com.biblestudy.repo;

import com.biblestudy.model.GrammarCode;
import com.biblestudy.repo.BibleRepository.Piece;
import com.biblestudy.repo.BibleRepository.StrongsTag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WordPiecesTest {

    private static StrongsTag tag(String t) {
        return new StrongsTag(t, t.substring(0, 5), List.of());
    }

    private static GrammarCode code(String c) {
        return new GrammarCode(c, null, c, null, null);
    }

    @Test
    void theHeavensIsTwoPieces() {
        List<Piece> pieces = BibleRepository.pieces("הַ/שָּׁמַ֖יִם", "ha./sha.Ma.yim", "the/ heavens",
                List.of(tag("H9009"), tag("H8064")), List.of(code("HTd"), code("HNcmpa")));
        assertThat(pieces).extracting(Piece::original).containsExactly("הַ", "שָּׁמַ֖יִם");
        assertThat(pieces).extracting(Piece::translit).containsExactly("ha", "sha.Ma.yim");
        assertThat(pieces).extracting(Piece::gloss).containsExactly("the", "heavens");
        assertThat(pieces).extracting(p -> p.tag().strongs()).containsExactly("H9009", "H8064");
        assertThat(pieces).extracting(p -> p.grammar().code()).containsExactly("HTd", "HNcmpa");
    }

    @Test
    void piecesThatDoNotLineUpAreLeftWhole() {
        assertThat(BibleRepository.pieces("הַ/שָּׁמַ֖יִם", "ha./sha.Ma.yim", "the heavens",
                List.of(tag("H9009"), tag("H8064")), List.of(code("HTd"), code("HNcmpa")))).isEmpty();
        assertThat(BibleRepository.pieces(null, null, null, List.of(tag("H1254")), List.of(code("HVqp3ms")))).isEmpty();
    }
}
