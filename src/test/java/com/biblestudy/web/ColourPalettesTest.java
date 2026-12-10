package com.biblestudy.web;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ColourPalettesTest {

    @Test
    void everySetHasNineColoursAndReadableWhiteText() {
        for (ColourPalettes.Palette p : ColourPalettes.all()) {
            assertThat(p.swatches()).as(p.name()).hasSize(9);
            assertThat(p.minContrast()).as(p.name()).isGreaterThanOrEqualTo(4.5);
            assertThat(p.closestDistance()).as(p.name()).isGreaterThan(5);
        }
    }

    @Test
    void inUseNowIsReadFromTheStylesheet() {
        ColourPalettes.Palette current = ColourPalettes.all().get(0);
        assertThat(current.id()).isEqualTo("current");
        assertThat(current.swatches()).allSatisfy(s -> assertThat(s.hex()).matches("#[0-9a-f]{6}"));
        assertThat(current.style()).startsWith("--hl-pos: #").contains("--hl-gender: #");
    }

    @Test
    void colourMaths() {
        assertThat(ColourPalettes.contrast("#ffffff", "#000000")).isCloseTo(21.0, org.assertj.core.data.Offset.offset(0.01));
        assertThat(ColourPalettes.distance("#123456", "#123456")).isZero();
    }
}
