package com.biblestudy.data;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * The free source files the database is built from, and a downloader for any that are missing.
 *
 * <ul>
 *   <li>STEPBible TAHOT / TAGNT: every Hebrew and Greek word with Strong's number, grammar and English gloss
 *       (Tyndale House / STEPBible.org, CC BY 4.0).</li>
 *   <li>STEPBible TBESH / TBESG: brief Hebrew and Greek lexicons keyed by Strong's number.</li>
 *   <li>Berean Standard Bible: English verse text, and its translation tables linking English words to Strong's
 *       numbers (public domain).</li>
 *   <li>Rahlfs LXX (1935) word list with glosses, grammar and Strong's numbers, by Eliran Wong (CC BY-NC-SA 4.0),
 *       built on the CATSS LXX morphology.</li>
 *   <li>CATSS Hebrew-Greek parallel text (Center for Computer Analysis of Texts, University of Pennsylvania):
 *       used under the CCAT user agreement, which allows private, non-commercial use only. Don't publish it
 *       or the database built from it.</li>
 *   <li>Brenton's English translation of the LXX (1851, public domain), and LXX2012, the same translation with
 *       modern American English wording (public domain), both from eBible.org.</li>
 *   <li>Brown-Driver-Briggs and Strong's Hebrew Dictionary, with the Lexical Index that links them to Strong's
 *       numbers, from the Open Scriptures Hebrew Bible project (CC BY 4.0).</li>
 *   <li>Strong's Greek Dictionary (public domain), from the Open Scriptures Strong's project.</li>
 *   <li>Thayer's Greek-English Lexicon of the New Testament (1889, public domain), Every-Promise edition (CC0).</li>
 * </ul>
 */
public final class SourceFiles {

    private static final Logger log = LoggerFactory.getLogger(SourceFiles.class);

    private static final String STEP = "https://raw.githubusercontent.com/STEPBible/STEPBible-Data/master/";
    private static final String AMALGAMATED = "Translators Amalgamated OT+NT/";
    private static final String LEXICONS = "Lexicons/";

    public static final List<String> HEBREW_OT = List.of(
            "TAHOT Gen-Deu - Translators Amalgamated Hebrew OT - STEPBible.org CC BY.txt",
            "TAHOT Jos-Est - Translators Amalgamated Hebrew OT - STEPBible.org CC BY.txt",
            "TAHOT Job-Sng - Translators Amalgamated Hebrew OT - STEPBible.org CC BY.txt",
            "TAHOT Isa-Mal - Translators Amalgamated Hebrew OT - STEPBible.org CC BY.txt");

    public static final List<String> GREEK_NT = List.of(
            "TAGNT Mat-Jhn - Translators Amalgamated Greek NT - STEPBible.org CC-BY.txt",
            "TAGNT Act-Rev - Translators Amalgamated Greek NT - STEPBible.org CC-BY.txt");

    public static final String HEBREW_LEXICON =
            "TBESH - Translators Brief lexicon of Extended Strongs for Hebrew - STEPBible.org CC BY.txt";
    public static final String GREEK_LEXICON =
            "TBESG - Translators Brief lexicon of Extended Strongs for Greek - STEPBible.org CC BY.txt";

    private static final String MORPHOLOGY = "Morphology codes/";
    /** Plain-English explanations of the Hebrew grammar codes (e.g. HVqp3ms). */
    public static final String HEBREW_GRAMMAR =
            "TEHMC - Translators Expansion of Hebrew Morphology Codes - STEPBible.org CC BY.txt";
    /** Plain-English explanations of the Greek grammar codes (e.g. V-AAI-3S). The "Morphhology" typo is in the real name. */
    public static final String GREEK_GRAMMAR =
            "TEGMC - Translators Expansion of Greek Morphhology Codes - STEPBible.org CC BY.txt";

    public static final String ENGLISH_BSB = "bsb.txt";
    private static final String BSB_URL = "https://bereanbible.com/bsb.txt";
    /** The BSB translation tables: each Hebrew/Greek word with its Strong's number and its English in the BSB. */
    public static final String BSB_TABLES = "bsb_tables.tsv";
    private static final String BSB_TABLES_URL = "https://bereanbible.com/bsb_tables.tsv";

    private static final String RAHLFS = "https://raw.githubusercontent.com/eliranwong/LXX-Rahlfs-1935/master/";
    /** Rahlfs LXX files: saved name in lxx/ and path in the repository. */
    private static final List<String[]> LXX = List.of(
            new String[]{"text_accented.csv", "01_wordlist_unicode/text_accented.csv"},
            new String[]{"E-verse.csv", "01_wordlist_unicode/alignment_with_OSSP/E-verse.csv"},
            new String[]{"patched_623693.csv", "03a_morphology_with_JTauber_patches/patched_623693.csv"},
            new String[]{"final_transliteration_SBL.csv", "04_SBL_transliteration/final_transliteration_SBL.csv"},
            new String[]{"beta.csv", "06_English_gloss/beta.csv"},
            new String[]{"final_Strongs.csv", "07_StrongNumber/final_Strongs.csv"},
            new String[]{"OSSP_lexemes.csv", "02_lexemes/OSSP_lexemes.csv"});

    /** CATSS parallel files (only served over plain http). */
    private static final String CATSS = "http://ccat.sas.upenn.edu/gopher/text/religion/biblical/parallel/";
    private static final List<String> CATSS_FILES = List.of(
            "01.Genesis.par", "02.Exodus.par", "03.Lev.par", "04.Num.par", "05.Deut.par", "06.JoshB.par",
            "08.JudgesB.par", "10.Ruth.par", "11.1Sam.par", "12.2Sam.par", "13.1Kings.par", "14.2Kings.par",
            "15.1Chron.par", "16.2Chron.par", "18.Esther.par", "18.Ezra.par", "19.Neh.par", "20.Psalms.par",
            "23.Prov.par", "24.Qoh.par", "25.Cant.par", "26.Job.par", "28.Hosea.par", "29.Micah.par",
            "30.Amos.par", "31.Joel.par", "32.Jonah.par", "33.Obadiah.par", "34.Nahum.par", "35.Hab.par",
            "36.Zeph.par", "37.Haggai.par", "38.Zech.par", "39.Malachi.par", "40.Isaiah.par", "41.Jer.par",
            "43.Lam.par", "44.Ezekiel.par", "46.DanielTh.par");

    /** Brenton's English LXX (1851), one verse per line ("GEN 1:1 In the beginning..."), in LXX numbering. */
    public static final String LXX_ENGLISH = "brenton/eng-Brenton_vpl.txt";
    private static final String BRENTON_ZIP = "https://ebible.org/Scriptures/eng-Brenton_vpl.zip";
    /** LXX2012: Brenton updated to modern American English (public domain); the English shown on LXX pages. */
    public static final String LXX_ENGLISH_MODERN = "lxx2012/eng-lxx2012_vpl.txt";
    private static final String LXX2012_ZIP = "https://ebible.org/Scriptures/eng-lxx2012_vpl.zip";

    /** Open Scriptures Hebrew lexicons (CC BY 4.0; the BDB and Strong's texts are public domain). */
    private static final String OSHB_LEXICON = "https://raw.githubusercontent.com/openscriptures/HebrewLexicon/master/";
    public static final String HEBREW_LEXICON_DIR = "hebrewlexicon";
    /** Brown-Driver-Briggs Hebrew lexicon. */
    public static final String BDB_FILE = "BrownDriverBriggs.xml";
    /** Strong's Hebrew Dictionary. */
    public static final String HEBREW_STRONG_FILE = "HebrewStrong.xml";
    /** Links each BDB entry to its Strong's number. */
    public static final String LEXICAL_INDEX_FILE = "LexicalIndex.xml";

    /** Strong's Greek Dictionary (public domain), Ulrik Petersen's XML edition, from Open Scriptures. */
    private static final String STRONGS_GREEK_URL = "https://raw.githubusercontent.com/openscriptures/strongs/master/"
            + "greek/StrongsGreekDictionaryXML_1.4/strongsgreek.xml";
    public static final String GREEK_STRONG_FILE = "greeklexicon/strongsgreek.xml";

    /**
     * Thayer's Greek-English Lexicon of the New Testament (1889, public domain), the Every-Promise edition (CC0):
     * Markdown files keyed to Strong's numbers, from a fixed commit so the text never changes under the importer.
     */
    private static final String THAYER_URL = "https://raw.githubusercontent.com/imbennyhim/Every-Promise-Thayers/"
            + "a31ff38c40a681ef1029dcc51eb7e7ee3f2ea409/book/";
    public static final String THAYER_DIR = "greeklexicon/thayer";
    public static final List<String> THAYER_FILES = List.of(
            "01-G1-G224.md", "02-G225-G499.md", "03-G500-G745.md", "04-G746-G986.md", "05-G987-G1188.md",
            "06-G1189-G1383.md", "07-G1384-G1514.md", "08-G1515-G1706.md", "09-G1707-G1908.md",
            "10-G1909-G2097.md", "11-G2098-G2288.md", "12-G2289-G2482.md", "13-G2483-G2670.md",
            "14-G2671-G2918.md", "15-G2919-G3096.md", "16-G3097-G3367.md", "17-G3368-G3597.md",
            "18-G3598-G3766.md", "19-G3767-G3937.md", "20-G3938-G4121.md", "21-G4122-G4313.md",
            "22-G4314-G4533.md", "23-G4534-G4782.md", "24-G4783-G5045.md", "25-G5046-G5277.md",
            "26-G5278-G5524.md", "27-G5525-G5624.md");

    private SourceFiles() {
    }

    /** Downloads every source file that is not already in {@code dir}. */
    public static void downloadMissing(Path dir) throws IOException {
        Files.createDirectories(dir);
        for (String name : HEBREW_OT) {
            fetch(STEP + encode(AMALGAMATED + name), dir.resolve(name));
        }
        for (String name : GREEK_NT) {
            fetch(STEP + encode(AMALGAMATED + name), dir.resolve(name));
        }
        fetch(STEP + encode(LEXICONS + HEBREW_LEXICON), dir.resolve(HEBREW_LEXICON));
        fetch(STEP + encode(LEXICONS + GREEK_LEXICON), dir.resolve(GREEK_LEXICON));
        fetch(STEP + encode(MORPHOLOGY + HEBREW_GRAMMAR), dir.resolve(HEBREW_GRAMMAR));
        fetch(STEP + encode(MORPHOLOGY + GREEK_GRAMMAR), dir.resolve(GREEK_GRAMMAR));
        fetch(BSB_URL, dir.resolve(ENGLISH_BSB));
        fetch(BSB_TABLES_URL, dir.resolve(BSB_TABLES));

        Files.createDirectories(dir.resolve("lxx"));
        for (String[] file : LXX) {
            fetch(RAHLFS + file[1], dir.resolve("lxx").resolve(file[0]));
        }
        Files.createDirectories(dir.resolve("catss"));
        for (String name : CATSS_FILES) {
            fetch(CATSS + name, dir.resolve("catss").resolve(name));
        }
        Files.createDirectories(dir.resolve(HEBREW_LEXICON_DIR));
        for (String name : List.of(BDB_FILE, HEBREW_STRONG_FILE, LEXICAL_INDEX_FILE)) {
            fetch(OSHB_LEXICON + name, dir.resolve(HEBREW_LEXICON_DIR).resolve(name));
        }
        Files.createDirectories(dir.resolve(GREEK_STRONG_FILE).getParent());
        fetch(STRONGS_GREEK_URL, dir.resolve(GREEK_STRONG_FILE));
        fetchThayer(THAYER_URL, dir.resolve(THAYER_DIR));
        Path brenton = dir.resolve(LXX_ENGLISH);
        if (!Files.exists(brenton)) {
            Files.createDirectories(brenton.getParent());
            Path zip = brenton.resolveSibling("eng-Brenton_vpl.zip");
            fetch(BRENTON_ZIP, zip);
            unzipOne(zip, brenton.getFileName().toString(), brenton);
            Files.delete(zip);
        }
        Path modern = dir.resolve(LXX_ENGLISH_MODERN);
        if (!Files.exists(modern)) {
            Files.createDirectories(modern.getParent());
            Path zip = modern.resolveSibling("eng-lxx2012_vpl.zip");
            fetch(LXX2012_ZIP, zip);
            unzipOne(zip, modern.getFileName().toString(), modern);
            Files.delete(zip);
        }
    }

    /**
     * Downloads Thayer's files from {@code baseUrl} into {@code thayerDir}. Thayer's is an extra dictionary, so a
     * failure (offline, or the repository gone) is only logged: the app then starts without it, and Strong's pages
     * just don't show its card. Stops at the first failure rather than waiting on every file in turn.
     *
     * @return true if every file is there
     */
    static boolean fetchThayer(String baseUrl, Path thayerDir) {
        try {
            Files.createDirectories(thayerDir);
            for (String name : THAYER_FILES) {
                fetch(baseUrl + name, thayerDir.resolve(name));
            }
            return true;
        } catch (IOException | RuntimeException e) {
            log.warn("Couldn't download Thayer's Greek-English Lexicon ({}); the app will start without it", e.toString());
            return false;
        }
    }

    /** Extracts one file, by name, from a zip archive. */
    private static void unzipOne(Path zip, String name, Path target) throws IOException {
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
            for (ZipEntry e = in.getNextEntry(); e != null; e = in.getNextEntry()) {
                if (!e.isDirectory() && Path.of(e.getName()).getFileName().toString().equals(name)) {
                    Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                    return;
                }
            }
        }
        throw new IOException(name + " not found in " + zip);
    }

    private static void fetch(String url, Path target) throws IOException {
        if (Files.exists(target) && Files.size(target) > 0) {
            return;
        }
        log.info("Downloading {}", target.getFileName());
        Path partial = target.resolveSibling(target.getFileName() + ".part");
        HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
        connection.setInstanceFollowRedirects(true);
        connection.setConnectTimeout(30_000);
        connection.setReadTimeout(300_000);
        try {
            int status = connection.getResponseCode();
            if (status != 200) {
                throw new IOException("Download failed (HTTP " + status + "): " + url);
            }
            try (InputStream in = connection.getInputStream()) {
                Files.copy(in, partial, StandardCopyOption.REPLACE_EXISTING);
            }
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            connection.disconnect();
            Files.deleteIfExists(partial);
        }
    }

    private static String encode(String path) {
        return path.replace(" ", "%20").replace("+", "%2B");
    }
}
