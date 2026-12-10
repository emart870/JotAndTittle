package com.biblestudy.model;

/**
 * One book of the Bible.
 *
 * @param id        canonical order, 1 (Genesis) to 66 (Revelation)
 * @param code      three-letter code used by the STEPBible data and in URLs (e.g. "Jhn")
 * @param name      display name (e.g. "John")
 * @param bsbName   name used in the Berean Standard Bible text file (e.g. "Psalm")
 */
public record Book(int id, String code, String name, String bsbName) {

    public boolean isOldTestament() {
        return id <= 39;
    }

    /** Hebrew for the Old Testament, Greek for the New. */
    public String language() {
        return isOldTestament() ? "Hebrew" : "Greek";
    }
}
