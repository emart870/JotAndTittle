package com.biblestudy.data;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class SourceFilesTest {

    /** Thayer's is optional: an address that can't be reached is logged, not thrown, so the app still starts. */
    @Test
    void aFailedThayerDownloadDoesNotStopTheApp(@TempDir Path dir) {
        boolean ok = SourceFiles.fetchThayer("http://127.0.0.1:1/no-such-place/", dir.resolve("thayer"));
        assertThat(ok).isFalse();
        assertThat(dir.resolve("thayer")).isEmptyDirectory(); // no half-written files left behind
    }
}
