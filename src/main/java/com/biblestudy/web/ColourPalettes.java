package com.biblestudy.web;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Colour sets for the grammar colour coding, shown side by side on the test showcase (/test-showcase) so one can be
 * chosen. The first, "In use now", is read from style.css, so it always matches what the verse pages show; to
 * switch to another set, copy its colours into the {@code --hl-*} variables in style.css.
 *
 * <p>Every set keeps to the same rules: white text on each colour passes 4.5:1, and the colours are spread apart
 * (OKLab distance) so they read as different. The page shows both numbers for each set.
 */
final class ColourPalettes {

    private ColourPalettes() {
    }

    /** The colour slots in display order, with the grammar titles each one colours. */
    static final Map<String, String> SLOTS = slots();

    private static Map<String, String> slots() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("pos", "Part of Speech");
        m.put("tense", "Tense · Hebrew Form");
        m.put("voice", "Voice · Hebrew Stem");
        m.put("mood", "Mood · Hebrew Type");
        m.put("person", "Person");
        m.put("case", "Case · Hebrew State");
        m.put("number", "Number");
        m.put("gender", "Gender");
        m.put("extra", "Other");
        return m;
    }

    /** One colour of a set: its slot ("tense"), the titles it colours, its hex value and white text's contrast on it. */
    record Swatch(String slot, String title, String hex, double whiteContrast) {
        public String contrastText() {
            return String.format("%.1f:1", whiteContrast);
        }
    }

    /**
     * A colour set. {@code closest} names the two colours nearest to each other and {@code closestDistance} how far
     * apart they are (OKLab ×100: under about 10 is hard to tell apart at a glance, 15+ is clearly different).
     */
    record Palette(String id, String name, String description, List<Swatch> swatches, String closest,
                   double closestDistance, double minContrast) {

        /** The CSS variables for this set, for a style attribute: "--hl-pos: #2453a9; ...". */
        public String style() {
            StringBuilder out = new StringBuilder();
            for (Swatch s : swatches) {
                out.append("--hl-").append(s.slot()).append(": ").append(s.hex()).append("; ");
            }
            return out.toString().trim();
        }

        public String closestText() {
            return String.format("%.0f", closestDistance);
        }

        public String minContrastText() {
            return String.format("%.1f:1", minContrast);
        }
    }

    private static final String GREY = "#4d5660";

    /** The sets on offer. Colours in slot order: pos, tense, voice, mood, person, case, number, gender (+ grey for other). */
    static List<Palette> all() {
        List<Palette> out = new ArrayList<>();
        out.add(palette("current", "In use now", "The colours the verse pages use today.", current()));
        out.add(palette("spectrum", "Spectrum",
                "One colour from each part of the rainbow: blue, orange, teal, purple, sky blue, brick red, green, pink.",
                "#05489e", "#c35102", "#007a61", "#642ea9", "#057fac", "#924041", "#025f06", "#a52b81"));
        out.add(palette("calm", "Quiet part of speech",
                "Part of Speech, which every word has, in a calm slate blue so it stays in the background; the rest bright.",
                "#5b7998", "#175eb3", "#007960", "#845cba", "#cc4604", "#96414f", "#2a5b00", "#c0488d"));
        out.add(palette("grouped", "Verbs cool, nouns warm",
                "Grouped by meaning: what a verb does (tense, voice, mood) in blues and teal; what a noun is (case, "
                        + "number, gender) in red, orange and pink; person in green; part of speech in slate.",
                "#607893", "#1e62c2", "#008469", "#5631a3", "#2b6426", "#ab2b42", "#bd5a2d", "#a25391"));
        out.add(palette("jewel", "Jewel tones",
                "Deep, rich colours: sapphire, cerulean, emerald, amethyst, amber, ruby, forest green, rose.",
                "#0a47a5", "#007fad", "#028858", "#7930a9", "#b65f00", "#a11122", "#205c00", "#c7427a"));
        out.add(palette("soft", "Soft",
                "Muted, greyed colours that are easier on the eye, but closer to each other than the other sets.",
                "#3c5c96", "#1d7ca0", "#2d7c67", "#736890", "#b15b3a", "#86484c", "#3e611a", "#a65e86"));
        return out;
    }

    private static Palette palette(String id, String name, String description, String... colours) {
        Map<String, String> hex = new LinkedHashMap<>();
        int i = 0;
        for (String slot : SLOTS.keySet()) {
            hex.put(slot, slot.equals("extra") && i >= colours.length ? GREY : colours[i]);
            i++;
        }
        return palette(id, name, description, hex);
    }

    private static Palette palette(String id, String name, String description, Map<String, String> hex) {
        List<Swatch> swatches = new ArrayList<>();
        double minContrast = Double.MAX_VALUE;
        for (Map.Entry<String, String> e : SLOTS.entrySet()) {
            String h = hex.getOrDefault(e.getKey(), GREY);
            double c = contrast(h, "#ffffff");
            minContrast = Math.min(minContrast, c);
            swatches.add(new Swatch(e.getKey(), e.getValue(), h, c));
        }
        double best = Double.MAX_VALUE;
        String pair = "";
        for (int a = 0; a < swatches.size(); a++) {
            for (int b = a + 1; b < swatches.size(); b++) {
                double d = distance(swatches.get(a).hex(), swatches.get(b).hex());
                if (d < best) {
                    best = d;
                    pair = SLOTS.get(swatches.get(a).slot()) + " and " + SLOTS.get(swatches.get(b).slot());
                }
            }
        }
        return new Palette(id, name, description, swatches, pair, best, minContrast);
    }

    private static final Pattern VARIABLE = Pattern.compile("--hl-([a-z]+):\\s*(#[0-9a-fA-F]{6})");

    /** The colours in style.css now. */
    private static Map<String, String> current() {
        Map<String, String> hex = new LinkedHashMap<>();
        try (InputStream in = ColourPalettes.class.getResourceAsStream("/static/style.css")) {
            if (in != null) {
                Matcher m = VARIABLE.matcher(new String(in.readAllBytes(), StandardCharsets.UTF_8));
                while (m.find()) {
                    hex.putIfAbsent(m.group(1), m.group(2).toLowerCase());
                }
            }
        } catch (IOException ignored) {
            // shown with the grey fallback
        }
        return hex;
    }

    // ---------------------------------------------------------------- colour maths

    /** WCAG contrast ratio of two colours. */
    static double contrast(String a, String b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminance(String hex) {
        double[] c = linear(hex);
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
    }

    /** How different two colours look: distance in OKLab, ×100. */
    static double distance(String a, String b) {
        double[] p = oklab(a);
        double[] q = oklab(b);
        return 100 * Math.sqrt(Math.pow(p[0] - q[0], 2) + Math.pow(p[1] - q[1], 2) + Math.pow(p[2] - q[2], 2));
    }

    private static double[] oklab(String hex) {
        double[] c = linear(hex);
        double l = Math.cbrt(0.4122214708 * c[0] + 0.5363325363 * c[1] + 0.0514459929 * c[2]);
        double m = Math.cbrt(0.2119034982 * c[0] + 0.6806995451 * c[1] + 0.1073969566 * c[2]);
        double s = Math.cbrt(0.0883024619 * c[0] + 0.2817188376 * c[1] + 0.6299787005 * c[2]);
        return new double[]{
                0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
                1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
                0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s};
    }

    private static double[] linear(String hex) {
        int rgb = Integer.parseInt(hex.substring(1), 16);
        double[] out = new double[3];
        for (int i = 0; i < 3; i++) {
            double v = ((rgb >> (16 - 8 * i)) & 0xff) / 255.0;
            out[i] = v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
        return out;
    }
}
