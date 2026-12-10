package com.biblestudy.repo;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GreekOnlyTest {

    @Test
    void showsTheGreekWithTheWordInBold() {
        String words = "κατὰ\u0001G2596\u0002τὸν\u0001G3588\u0002νόμον\u0001G3551\u0002<x>\u0001";
        assertThat(BibleRepository.greekOnly(words, "G3551"))
                .startsWith("<span lang=\"grc\" class=\"occ-greek\">κατὰ τὸν <b>νόμον</b> &lt;x&gt;</span>")
                .contains("No English for this verse");
    }
}
