package com.biblestudy.model;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Each book's name in its own language, for the home page's tiles: Hebrew for the Old Testament (the names used in
 * Jewish tradition, mostly a word from the book's first verse: Bereshit, "in the beginning"), Greek for the New (the
 * titles of the Greek New Testament: Κατὰ Ἰωάννην, "according to John"), each with a transliteration.
 */
public final class BookTitles {

    /** A book's own-language name: the text, how to say it, and its language ("he" or "grc"). */
    public record Title(String text, String translit, String lang) {
        public boolean hebrew() {
            return lang.equals("he");
        }
    }

    /** In book order, Genesis to Revelation. */
    private static final List<String[]> TITLES = List.of(
            t("בראשית", "Bereshit"), t("שמות", "Shemot"), t("ויקרא", "Vayikra"), t("במדבר", "Bamidbar"),
            t("דברים", "Devarim"), t("יהושע", "Yehoshua"), t("שופטים", "Shoftim"), t("רות", "Rut"),
            t("שמואל א׳", "Shmuel Alef"), t("שמואל ב׳", "Shmuel Bet"), t("מלכים א׳", "Melakhim Alef"),
            t("מלכים ב׳", "Melakhim Bet"), t("דברי הימים א׳", "Divrei HaYamim Alef"),
            t("דברי הימים ב׳", "Divrei HaYamim Bet"), t("עזרא", "Ezra"), t("נחמיה", "Nechemyah"),
            t("אסתר", "Ester"), t("איוב", "Iyov"), t("תהלים", "Tehillim"), t("משלי", "Mishlei"),
            t("קהלת", "Kohelet"), t("שיר השירים", "Shir HaShirim"), t("ישעיהו", "Yeshayahu"),
            t("ירמיהו", "Yirmeyahu"), t("איכה", "Eikhah"), t("יחזקאל", "Yechezkel"), t("דניאל", "Daniyyel"),
            t("הושע", "Hoshea"), t("יואל", "Yoel"), t("עמוס", "Amos"), t("עובדיה", "Ovadyah"), t("יונה", "Yonah"),
            t("מיכה", "Mikhah"), t("נחום", "Nachum"), t("חבקוק", "Chavakuk"), t("צפניה", "Tsefanyah"),
            t("חגי", "Chaggai"), t("זכריה", "Zekharyah"), t("מלאכי", "Malakhi"),
            t("Κατὰ Ματθαῖον", "Kata Matthaion"), t("Κατὰ Μᾶρκον", "Kata Markon"), t("Κατὰ Λουκᾶν", "Kata Loukan"),
            t("Κατὰ Ἰωάννην", "Kata Iōannēn"), t("Πράξεις", "Praxeis"), t("Πρὸς Ῥωμαίους", "Pros Rhōmaious"),
            t("Πρὸς Κορινθίους Αʹ", "Pros Korinthious A"), t("Πρὸς Κορινθίους Βʹ", "Pros Korinthious B"),
            t("Πρὸς Γαλάτας", "Pros Galatas"), t("Πρὸς Ἐφεσίους", "Pros Ephesious"),
            t("Πρὸς Φιλιππησίους", "Pros Philippēsious"), t("Πρὸς Κολοσσαεῖς", "Pros Kolossaeis"),
            t("Πρὸς Θεσσαλονικεῖς Αʹ", "Pros Thessalonikeis A"), t("Πρὸς Θεσσαλονικεῖς Βʹ", "Pros Thessalonikeis B"),
            t("Πρὸς Τιμόθεον Αʹ", "Pros Timotheon A"), t("Πρὸς Τιμόθεον Βʹ", "Pros Timotheon B"),
            t("Πρὸς Τίτον", "Pros Titon"), t("Πρὸς Φιλήμονα", "Pros Philēmona"), t("Πρὸς Ἑβραίους", "Pros Hebraious"),
            t("Ἰακώβου", "Iakōbou"), t("Πέτρου Αʹ", "Petrou A"), t("Πέτρου Βʹ", "Petrou B"),
            t("Ἰωάννου Αʹ", "Iōannou A"), t("Ἰωάννου Βʹ", "Iōannou B"), t("Ἰωάννου Γʹ", "Iōannou G"),
            t("Ἰούδα", "Iouda"), t("Ἀποκάλυψις", "Apokalypsis"));

    private static final Map<String, Title> BY_CODE = Books.all().stream().collect(Collectors.toMap(Book::code,
            b -> new Title(TITLES.get(b.id() - 1)[0], TITLES.get(b.id() - 1)[1], b.isOldTestament() ? "he" : "grc")));

    private BookTitles() {
    }

    public static Title of(Book book) {
        return BY_CODE.get(book.code());
    }

    /** Book code ("Gen") to its title, for templates. */
    public static Map<String, Title> byCode() {
        return BY_CODE;
    }

    static int count() {
        return TITLES.size();
    }

    private static String[] t(String text, String translit) {
        return new String[] {text, translit};
    }
}
