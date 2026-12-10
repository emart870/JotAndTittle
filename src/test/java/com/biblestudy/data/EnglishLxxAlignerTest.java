package com.biblestudy.data;

import com.biblestudy.data.EnglishLxxAligner.Verse;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class EnglishLxxAlignerTest {

    @Test
    void splitsAMergedVerseAtTheOldBoundaries() {
        // LXX numbering (Brenton 1851): the Psalm title is two verses of its own.
        List<Verse> lxx = List.of(
                new Verse("50:1", "For the end, a Psalm of David,"),
                new Verse("50:2", "when Nathan the prophet came to him, when he had gone in to Bersabee."),
                new Verse("50:3", "Have mercy upon me, O God, according to thy great mercy."),
                new Verse("50:4", "Wash me thoroughly from mine iniquity, and cleanse me from my sin."));
        // LXX2012: title and first verse merged, and modern wording.
        List<Verse> modern = List.of(
                new Verse("50:1", "For the end, a Psalm of David, when Nathan the prophet came to him, when he had "
                        + "gone to Bersabee. Have mercy upon me, O God, according to your great mercy."),
                new Verse("50:2", "Wash me thoroughly from my iniquity, and cleanse me from my sin."));

        Map<String, String> out = EnglishLxxAligner.align(lxx, modern);
        assertEquals("For the end, a Psalm of David,", out.get("50:1"));
        assertEquals("when Nathan the prophet came to him, when he had gone to Bersabee.", out.get("50:2"));
        assertEquals("Have mercy upon me, O God, according to your great mercy.", out.get("50:3"));
        assertEquals("Wash me thoroughly from my iniquity, and cleanse me from my sin.", out.get("50:4"));
    }

    @Test
    void followsTextNotVerseNumbers() {
        // Genesis 31:55 in English Bibles is 32:1 in the LXX.
        List<Verse> lxx = List.of(
                new Verse("32:1", "And Laban rose up in the morning, and kissed his sons and his daughters."),
                new Verse("32:2", "And Jacob departed for his journey; and he saw the host of God encamped."));
        List<Verse> modern = List.of(
                new Verse("31:55", "And Laban rose up in the morning, and kissed his sons and his daughters."),
                new Verse("32:1", "And Jacob departed for his journey; and he saw the army of God encamped."));
        Map<String, String> out = EnglishLxxAligner.align(lxx, modern);
        assertEquals("And Laban rose up in the morning, and kissed his sons and his daughters.", out.get("32:1"));
        assertEquals("And Jacob departed for his journey; and he saw the army of God encamped.", out.get("32:2"));
    }

    @Test
    void leavesOutVersesWithNoCounterpart() {
        List<Verse> lxx = List.of(new Verse("11:1", "The words of Neemias the son of Chelcia."));
        Map<String, String> out = EnglishLxxAligner.align(lxx, List.of());
        assertFalse(out.containsKey("11:1"));
    }
}
