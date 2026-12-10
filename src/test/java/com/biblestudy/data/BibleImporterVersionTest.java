package com.biblestudy.data;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BibleImporterVersionTest {

    @Test
    void newDatabaseHasNoVersion() throws SQLException {
        try (Connection db = DriverManager.getConnection("jdbc:sqlite::memory:")) {
            assertNull(BibleImporter.readVersion(db));
        }
    }

    @Test
    void readsTheStoredVersion() throws SQLException {
        try (Connection db = DriverManager.getConnection("jdbc:sqlite::memory:");
             Statement st = db.createStatement()) {
            st.execute("CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT)");
            st.execute("INSERT INTO meta VALUES ('schema_version', '9')");
            assertEquals("9", BibleImporter.readVersion(db));
        }
    }

    @Test
    void otherErrorsAreNotMistakenForAnEmptyDatabase() throws SQLException {
        // A failing read (here: a closed connection; in real life e.g. a busy file) must not trigger a rebuild.
        Connection db = DriverManager.getConnection("jdbc:sqlite::memory:");
        db.close();
        assertThrows(SQLException.class, () -> BibleImporter.readVersion(db));
    }
}
