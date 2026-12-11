# Hand-off: Bible Study App

Give this file to a new session as its starting context. Read `README.md` too: it lists every feature, every source file and every data source. `CLAUDE.md` (read automatically by Claude Code each session) holds the standing rules: how the user likes to work, the design rules for the Vellum look, and the checks after every change. Keep it short and in step with this file.

## What the project is

- A private Java Bible study app, modelled on BibleHub's interlinear.
- Built with Spring Boot 4.2, Java 17 (stay on 17), Thymeleaf templates and a SQLite database (`data/bible.db`).
- It runs as a web app on 127.0.0.1 and is also packaged with jpackage as a Windows desktop app (tray icon, opens the browser).
- **Name:** the GitHub repository is **Jot & Tittle** (`JotAndTittle`; GitHub names can't contain "&"), picked from ten suggested names. Since the Vellum redesign the header wordmark and the page titles say "Jot & Tittle" (as in the mockups the user approved); the desktop app, its shortcut and `%LOCALAPPDATA%\Bible Study` are still "Bible Study".
- **Code:** https://github.com/emart870/JotAndTittle (public). See "Git" below.


## How to work on it

- **Dev preview:** `preview_start` with name `bible-study-app-dev-8081` (port 8081).
  - After a start, wait with a curl loop until the page answers before navigating.
  - Static CSS and JS are served at content-hash URLs, so after changing them, **restart the preview server** (`preview_stop`, then `preview_start`).
- **Tests:** `.\mvnw.cmd -q test` (PowerShell), then read `target\surefire-reports\*.txt`.
  - There are currently 17 test classes (75 tests), all passing. `ColourPalettesTest` went with the dead `ColourPalettes.java`; an old report file of it may linger in `target\surefire-reports` until a `clean`.
  - `GrammarMeaningTest` includes a database-wide check that every grammar fact of every code gets highlighted words.
- **Desktop reinstall** (also runs the tests):
  ```powershell
  Get-Process -Name "Bible Study" -ErrorAction SilentlyContinue | Stop-Process -Force
  powershell -NoProfile -ExecutionPolicy Bypass -File .\build-desktop.ps1
  Start-Process "$env:LOCALAPPDATA\Programs\Bible Study\Bible Study.exe"
  ```
  - Then wait for http://127.0.0.1:8080. This can take minutes when the database rebuilds.
  - The desktop app keeps its own data copy in `%LOCALAPPDATA%\Bible Study\data`, which `build-desktop.ps1` copies only the first time.
  - New raw files are downloaded on start by `SourceFiles.downloadMissing`, or you can copy them in by hand.
- **A fresh copy from GitHub** has no `data` folder (it is never committed). `BibleImporter` now creates it before opening the database (SQLite makes the file but not its folder; a friend's first `.\mvnw.cmd spring-boot:run` failed with `SQLITE_CANTOPEN` on 2026-12-10). Read `bible.home` as a String: injected as a `Path`, Spring reads "." as the classpath (`target/classes`). Checked on a copy with no `data`: download, build in 43 s, pages served.
- **`build-desktop.ps1` finds jpackage** on the PATH, in `JAVA_HOME`, beside `java`, through `java -XshowSettings:properties` (`java.home`; Oracle's installer puts a stand-in `java` in `Common Files\Oracle\Java\javapath` with no jpackage beside it, which stopped a friend's build on 2026-12-10), then in the usual folders of Oracle, Adoptium, Microsoft, Zulu and Corretto JDKs.
- **Schema rebuilds:** bump `SCHEMA_VERSION` in `BibleImporter.java` (now **"14"**). On the next start, the database is rebuilt from `data/raw` (about 30 s or more).
- **Editing gotchas:**
  - Python heredoc edits should assert `count == 1`.
  - Avoid writing `\u0001`-style escapes through Python or sed; they turned into raw control characters once. GNU sed treats `\u` in a replacement as "uppercase".
  - The Edit tool is safest for exact text.
- **Palette tools** (OKLab optimiser `opt4.py`, helpers `pal.py`, and the dataviz validator in `v/`) live in a session scratchpad. They may be gone; easy to recreate.

## Key files (recently changed)

### The look: "Vellum" (applied to the whole app on 2026-12-10)

- Chosen by the user on /test-showcase over three rounds (see below), in the **"Moved to the left"** layout (Claude picked it when the user said "implement this Vellum for the entire app" without choosing; it was the recommended option and answers their "empty space on the left" remark; switching to Centred means fixed column widths and `justify-content: center` on `main`).
- **Every page** is a grid on `main`: a 112 px **margin column** (`.margin`: where you are and how to move on: `.m-label` small caps, `.m-big` 96 px chapter number, `.m-num` for a Strong's number, `.m-nav` links, `.m-group` with a `.lbl`), then the content (`.body`). The margin is sticky. Under 900 px it becomes a line across the top.
- Type: Sitka Text for reading (17 px body, 21 px prose), Sitka Banner for the wordmark, `h1` (56 px, light) and the big numbers, Segoe UI Variable Small for labels (`.lbl`, `.rule`, `.kicker`: 11.5 px small caps, letter-spacing .16em). Only Windows fonts, so no internet needed.
- No boxes: hairlines (`--rule`), and `.rule` = a small-caps label followed by a line ("THE GREEK OF VERSE 16 ————").
- Colours (`:root` in `style.css`): bg `#14120f`, ink `#ece5d6`, ink2 `#a99f8c`, ink3 `#8a8070` (lightened from the mockup's `#776f60` so small labels pass 4.5:1), rule `#2a261f`, accent terracotta `#e0895a`, bars `#b9764f`.
- **Grammar colours are now text colours and underlines, not fills** (the user's old rule "white text on coloured highlights" belonged to the jewel-tone fills, which Vellum replaced): pos `#8fa9cc`, tense `#79b3ac`, voice `#9cbc84`, mood/type `#bb9bcb`, person `#d9a35f`, case `#d97c6b`, number `#b8b96c`, gender `#d78fa8`, extra `#a89e8a`. Classes `.s-<slot>` set `--c`.
- Header (`fragments :: header`): wordmark "Jot *&* Tittle", nav Read / Word search (the current one marked by a small script), an underlined search box; press **/** anywhere to type in it. Not sticky. The old ☰ menu is gone.
- Footer: the same credits, small, lined up with the content column.

### Templates

- **`templates/verse.html`:** three columns (`main.verse-page`):
  - Margin: book (link), chapter number (link to the chapter), ← previous / next → verse (short labels: "Verse 15", "2:25" across chapters, the full label across books; the chapter number opens the whole chapter, so the "Whole chapter" link was removed at the user's request), and for the OT a "Text" group: Hebrew / Greek (LXX). The fixed triangle arrows are gone.
  - Text: verses v−2..v+2 of the BSB as prose (`chapterVerses`, from `BibleController`), the current one lit with an accent number; then `interlinearHead(title)` (a `.rule` with the two switches Colour coding and Search Multiple Words at its end); then `layouts :: readingLine(words, book, lxx, ids, sel)`. LXX: per LXX verse its English as prose, its source, a rule "The Greek of Psalms 50:1 (LXX)" and its reading line (ids `lxx<n>-word-<position>`).
  - Side (`.side`): "On this word" (`.note-word`, one `layouts :: wordNote` per word, only the selected one shown) and "Your notes on …" (`.notes`, a lined textarea). At 1660 px and wider they sit side by side, each sticky; narrower they stack in one sticky scrolling column; under 1180 px the side column goes under the verse.
  - **Column widths (user's request):** the text column takes what is left; the note on the word is 320 px and your notes 340 px by default (one shared column of 320 px under 1660 px). The grid on `main.verse-page` has explicit gutter tracks (`column-gap: 0`), and in them two sticky `.col-handle[data-col-handle="text"|"note"]` strips (role separator) draw the hairlines. Dragging one (pointer capture), or focusing it and pressing ← → (Shift: bigger steps), moves width between its two neighbours; double-click puts the defaults back. Minimums: text 360, note 240, notes 220, shared column 260. The widths are CSS variables `--w-note`, `--w-notes`, `--w-side` set on `main`, and are kept in sessionStorage `bibleStudy.verseColumns` = `{verse: "Jhn.3.16", widths}` (`main[data-verse]`): they stay while the user stays on the verse (other words, reload, Hebrew/LXX switch) and are dropped as soon as another verse opens, so coming back (Back button included, via `pageshow`) shows the defaults. No handles under 1180 px.
  - The stacked grammar list under the line, the ▲ back-up button and the scroll-and-flash are **gone**: clicking a word now shows its note beside the verse.
- **`templates/layouts.html`:** `readingLine`, `pick`, `wordNote(w, book, lxx, ids, shown)` (word, transliteration, ‘gloss’, dictionary form, Strong's link with its count from the `counts` model map (LXX count on LXX pages), "In the LXX" Greek for a Hebrew word, then a `.wd-part[data-pair]` per piece or grammar part), `gram(g)` (meaning with `.m.s-<slot>[data-slot]` underlines, shown first by CSS `order`; the `dl.wd-props` list; the example) and `wordPick(lxx)`. The other old layouts (stacked, cards, compact) were removed.
- **`templates/grammar.html`:** only `tagLine(t, aligned)` is left ("H7225 · LXX G746", used in a piece's header in the note); the old table and its pieces were removed.
- **`templates/index.html`:** "The Books": a `.rule` per testament, each division a row (name and subtitle, then its groups). **Book tiles (user's pick, option D of five on /test-showcase, with E's colours, no chapter counts):** every book is a `.book-tile` of one size in a grid of `--book-cols` even columns (5; 3 under 720 px; 2 under 460 px), the same columns all down the page because every list is as wide as `.division-body`. Books shown together (`Layout.LINE`: 1 and 2 Samuel, 1–3 John) get a row of their own; the Three are a row of three and the Twelve four across in three rows (`li:nth-child(4n+1)` starts a row; off under 720 px). Each section has a colour, `--dc` from the grammar palette by `nth-child` (Law gold, Prophets red, Writings green; Gospels blue, History teal, Pauline purple, General pink, Prophecy olive): a 3 px strip on top of its tiles and a square by its name. A numbered book's number is joined to its name with a no-break space (`replaceFirst` in the template) so "1 Thessalonians" never splits. **Each tile also shows the book's name in Hebrew or Greek** (user's pick, option B of five; bigger at their request: Hebrew 20 px, Greek 14 px, so only the two Thessalonians wrap at 1280 px), at the right under the English, from `model/BookTitles` (Hebrew names such as Bereshit, Greek titles such as Κατὰ Ἰωάννην; the transliteration on hover; `aria-hidden` so screen readers read only the English). One `tile(b)` fragment in index.html draws every tile. **Group titles** ("Former Prophets"; user's pick, option 5 without its book count): a 3 px bar in the section colour, then the title in plain 14 px bold sans, the note in italic. **The Three and the Twelve** (user's pick, option 3 "Outline" of five): each set in a thin frame in the section colour, its name set into the top edge; the frame is only as wide as its tiles (`--n` columns, 3 or 4, found with `:has`) and reaches 12 px past them, so the tiles stay in the page's columns. No extra space after Prophecy (user's request): `.home` has 48 px of bottom padding and the last section's `.canon` margin and last division's padding are 0. Margin: empty (the Contents links were removed at the user's request; the empty column keeps the page in line with the others, and it is hidden under 900 px by `.margin:empty`).
- **`templates/book.html`:** kicker "50 chapters" (no language, user's request), the name as `h1`. **The chapters** (user's pick: "Grouped" of round 2 on /test-showcase, without its jump index, and without the "Chapters" rule): `.chapter-groups`, groups of ten (`model/ChapterSummary.inTens`) under titles that stay in view (sticky `h2`), a `.chapter-row` per chapter like a tracklist: number (quiet), its first ten words (`ChapterSummary.opening`), verse count; the whole row is the link. `BibleRepository.chapterSummaries` reads them in one query. **Most used words** (user's request) to the right: see the chapter page. **`templates/chapter.html`:** margin like the verse page (book name, which opens the book; ← Chapter n / Chapter n →; the "All chapters" link and the "Click a verse number" hint were removed at the user's request). **Each verse on its own line** (`ol.verse-list`, user's request): a 52 px column for the verse number (17 px bold sans, accent, padded to about 40 px tall so it is easy to click; it opens the verse word by word, hovering it tints the row), then the text (20 px). Each row has `id="v16"`, and `:target` tints it. **Most used words** (user's request, also on the book page): `fragments :: wordChart(words, title)` in the right column of `.reading-cols` (sticky; below the text under 1100 px): the 20 most used English words (`BOOK_WORDS`, `CHAPTER_WORDS`). Titles (user's wording): "Most Used Words In The Book" on the book page, "Most Used Words In The Chapter" on the chapter page. **Never taller than 90% of the window** (user's request, so all 20 words stay in view while scrolling): `max-height: 90vh`, and the row padding shrinks with the window height (`clamp(0px, 2.25vh - 16px, 7px)`); below about 650 px tall the chart scrolls on its own. Checked at 680 to 1100 px tall. Style "Ledger" (user's pick from 7 on /test-showcase): the title as a 24 px display heading with a hairline and a short accent mark (made to stand out, user's request); each row has a rank number (quiet), the word with a capital first letter (`#strings.capitalize`), its count on the right, and a 3 px track beneath filled to its share (accent on hover). The "leaving out small words" note was removed at the user's request. `model/WordCounts` leaves out small words ("and", "the", pronouns, "said", "replied", "one" …), counts without regard to capitals except all-capital words ("LORD", God's name, stays apart from "Lord"), joins possessives ("God's") and keeps hyphenated words whole ("mother-in-law").
- **`templates/strongs.html`:** margin: "Greek/Hebrew lexicon", the number, links to Meaning / Other dictionaries / In the LXX / Where it's used. From 1400 px wide two columns (`.strongs-body`): the word and its dictionaries (`.lex-col`), and beside it `#concordance` (still replaced whole by `charts.js`). Narrower they stack.
- **`templates/word-search.html`:** margin + form with underlined input; from 1400 px `#concordance` has two columns: `.ws-side` (the words, NT/LXX tabs, summary, chart) and `.ws-main` (results, pager).
- **`templates/test-showcase.html`** with **`web/TestShowcaseController.java`:** the **/test-showcase** page (renamed from /colours; /colours redirects to it). **The user asked to keep this page**, and uses it for trying out options. **Last round (decided):** seven styles for the "Most used words" chart (1 Ledger, 2 Data bars, 3 Lollipop, 4 Ranked, 5 Hero + table, 6 Columns, 7 Squares), tried beside real pages chosen under "Try on" (`?on=Gen`, `?on=Jhn.3`, …). `WordCounts.totalWords` was added for the "per 1,000 words" figures. The user picked 1 "Ledger" (with ranks, capitals, a bigger title and no note), now in the book and chapter pages. The page still shows that round; clear it before the next. A round uses `style.css` and the app's own markup, with its own additions in a `<style>` block.
  - **Round 1 (2026-12-10):** five redesigns of the whole app (1. Graphite, 2. Vellum, 3. Workbench, 4. Nocturne, 5. Index; in git history). **The user chose Vellum**.
  - **Round 2:** five ideas for Vellum's empty right-hand side (where else the word is used, dictionary entry, the other language, usage by book, your notes; in git history). **The user chose "Your notes"**: saved as you type in localStorage `bibleStudy.notes.<book>.<ch>.<v>` (later moved to files in OneDrive, see "Your notes in OneDrive" below).
  - **Round 3:** Centred vs Moved to the left; then the user asked for Vellum across the whole app.

### Styles and scripts

- **`static/style.css`:** rewritten for Vellum (about 600 lines, every colour a variable in `:root`). Pixel sizes (no 112.5% root any more). Colour coding off (`html.hl-off`): grammar text in ink and grey underlines.
- **`static/grammar.js`:**
  - Selecting a word: a click on a `.rl-word` (not on its Strong's links), Enter / Space on its `button.rl-go`, or ← → (reversed for Hebrew) shows the note whose id is the button's `data-goto`, marks the word `.on`, and puts `#w=<id>` in the address (so Back and reload keep the word). On a narrow window it scrolls the note into view if it is out of sight.
  - Your notes: the page fills the box (`th:text="${note}"`, with a leading `\n` because a browser drops a text box's first line break) and saves with `PUT /notes/{book}/{ch}/{v}` (text/plain, debounced 400 ms, again with `keepalive` on `pagehide`; a failed save shows a red message and is retried on the next change). **Tab types a tab** (user's request; `tab-size: 4`); with several lines selected Tab indents them all and Shift+Tab takes a tab off each (or off the cursor's line). It goes through `execCommand('insertText')` so Ctrl+Z still works (`setRangeText` as fallback). Escape, then Tab, leaves the box for keyboard users.
  - Hover rings link a grammar piece and its words in the meaning (same `data-slot` inside one `[data-pair]`).
  - **Your notes in OneDrive (user's request, so they survive a broken computer):** `repo/NotesStore` keeps them as files: `%OneDrive%\Jot & Tittle\Notes` when OneDrive is there (the user signed in to it on 2026-12-10), else `bible.home/notes`; `bible.notes-dir` overrides (the 8081 preview in `.claude/launch.json` uses `data/dev-notes`, so testing never touches the real notes). One file per book, `43 John.json` = `{"3:16": "text"}` in verse order, written to `.saving` then moved in (no half-written file is synced); a book with no notes left loses its file. The first time the folder is made, `attrib +P -U` sets "Jot & Tittle" to "Always keep on this device". **Backups:** `Backups/notes-YYYY-MM-DD.json` (every note, one file) on app start (`ApplicationReadyEvent`) and quit (`@PreDestroy`), newest 30 kept. `web/NotesController`: `GET/PUT /notes/{b}/{c}/{v}`, `POST /notes/from-browser` (grammar.js sends any old localStorage `bibleStudy.notes.*` once and removes them after a success), `GET /notes/export` (download), `POST /notes/import` (an export or a backup). Merging never loses a note: an empty verse gets it, the same text is left, a different one goes below the existing note. Writes need a PUT or JSON, which other websites can't send here without a CORS preflight. The box's footer reads "Kept in OneDrive › Jot & Tittle › Notes" (full path on hover) with Export all notes and Import… under it. Tests: `NotesStoreTest`.
  - The persistent Colour coding switch uses localStorage key `bibleStudy.grammarColours = 'off'`; an inline script in the `fragments.html` head sets `html.hl-off` before the page draws.
  - Search Multiple Words: unchanged (capture-phase click on `.picking-words .rl-word` ticks the hidden `.rl-check`; the bar at the foot).

### Java

- **`model/GrammarCode.java`** and **`model/GrammarMeaning.java`:**
  - These split grammar codes into coloured parts (slots pos, tense, voice, mood, type, person, case, number, gender, extra).
  - They write the coloured plain-English "What it means".
  - When a word has no gender, "person or thing" is highlighted together with the Number ("one person or thing").
- **`data/GreekLexiconImporter.java`:**
  - Imports Strong's Greek Dictionary (Open Scriptures, public domain) into the `greek_lexicon` table.
  - Source file: `data/raw/greeklexicon/strongsgreek.xml`.
  - It strips the DOCTYPE and turns the edition's wrong "genitive case" (Strong's "gen." = generally) back into "generally".
  - Shown on Strong's pages through `BibleRepository.moreLexicons(...)` (Hebrew numbers: BDB plus Strong's Hebrew).
- **`data/LxxImporter.java`:**
  - The Brenton reader now keeps lettered verses (e.g. 2 Chr 35:19a).
  - **`BibleRepository.lxxOccurrences`** shows the Greek, with the word in bold and a note, for the roughly 200 LXX verses with no English (mostly Proverbs 24–31, which Rahlfs orders differently).

### Word search (added at the user's request)

- **`/word-search?q=G25+G2889&range=3&text=lxx&page=2`** (`web/WordSearchController.java`, `templates/word-search.html`): verses (range 0) or passages (range 1-20, `MAX_RANGE`) where all the Strong's numbers appear. Greek: New Testament and LXX, with a tab and count for each; Hebrew: Hebrew OT. Up to 8 numbers, all G or all H. 50 passages a page.
- **By book chart** on the word search (`&book=Jhn` lists one book's matches): `WordSearchRepository.byBook / inBook`, `ChartBar.matches`, `WordSearchController.url`. It shows the match count only: the user had the "% of verses" switch removed, so this chart has no `data-metric-key` (charts.js then keeps it on the count). At the user's request no percentage is shown anywhere on it, tooltips included ("John: 14 matches · click to list only its matches"). The chart script was moved out of `strongs.html` into **`static/charts.js`**, shared by both pages (it works on `section#concordance`).
- **`model/PassageFinder.java`**: the shortest windows that hold every word, within the range and inside one book; windows sharing verses are joined while the joined span still fits the range. Unit-tested in `PassageFinderTest`.
- **`repo/WordSearchRepository.java`**: numbers verses in reading order (Bible: `verses` table order; LXX: English book order then Rahlfs word order, books of the Hebrew Bible only, each LXX book (JoshA, DanTh...) kept apart), cached on first use. `EnglishHighlight.htmlTerms` marks each word as `<b class="term term-i">`; colours `--term` in style.css.
- javac 17.0.4 miscompiles a `record` declared inside a method of an inner class (VerifyError), so those records sit at class level.
- **Header**: Read and Word search links (the ☰ menu was replaced in the Vellum redesign). On narrow windows the search box moves under the title.
- **Main search box**: two or more Strong's numbers redirect to the word search.
- **Range stepper** (user's choice): `fragments :: rangeStepper(value, max)` (`span.rp-stepper`: − button, number input `name=range`, `.rp-unit` verse/verses, + button), run by **`static/stepper.js`** (clamps 0..max, greys out the ends). Used in `word-search.html` and in the verse-page bar.
- **Search Multiple Words** (user's choice, pick mode): a switch `[data-pick-mode]` in `verse.html`'s `interlinearHead`, beside Colour coding (not remembered between pages; turned back on if the page comes back with words still picked). It puts `picking-words` on `<body>`; `grammar.js` then catches clicks on `.rl-word` (capture phase) and ticks the word's hidden `.rl-check` instead of showing its note. The boxes are always hidden; every word gets a faint bar under it, a picked word an accent bar and a ✓.
- **Reading line tick boxes** (hidden on verse pages): `layouts :: pick` on each word's main Strong's number (Hebrew prefixes have no box, but are links like every number on the line); the word itself is a `button.rl-go` (data-goto = its note's id). The bar `layouts :: wordPick(lxx)` (verse pages) is run by `grammar.js`.

## Open ideas the user raised but did not ask for yet

- **Branch:** the Vellum redesign lives on the branch **`Art-Design`** (pushed to GitHub; the user wanted a space in the name, which git doesn't allow). On 2026-12-10 the user had **`Art-Design` merged into `main`** (a fast-forward) and then **deleted** (here and on GitHub); work happens on `main`, which has the Vellum look. The original look is at commit `5ba781c`.
- **Next (the user's plan):** walk through the app page by page with the user and tweak the Vellum pages, starting with the verse page.
- Possible follow-ups, only if the user asks:
  - rename the desktop app itself (shortcut, install folder) to "Jot & Tittle";
  - a link to /test-showcase from somewhere in the app (it is reachable only by typing the address);
  - Thayer's Greek lexicon (no licensed machine-readable copy was found).

## Git and GitHub

- The project became a git repository (branch `main`) on 2026-12-10. Remote `origin` = https://github.com/emart870/JotAndTittle.git, **public** (anyone with the link can read and clone it; only the user can push). `main` tracks `origin/main`.
- **Commit or push only when the user asks** ("Commit and push" is how they say it). End commit messages with the `Co-Authored-By` line. On Windows PowerShell, `git commit -F -` with a here-string fails; write the message to a file in the scratchpad and use `git commit -F <file>`.
- Pushing works: the user signed in to GitHub through Git Credential Manager in their own terminal (the first push from a Claude session failed with "Invalid username or token"; the sign-in window can't open there). Later pushes from a session work. The GitHub CLI (`gh`) is not installed.
- `.gitignore` keeps out `/data/` (the downloaded texts and `bible.db`) and `target/`. The rule is anchored (`/data/`) so the importer code in `src/main/java/com/biblestudy/data/` is kept: an unanchored `data/` once hid it. **Never commit the data**: the CCAT agreement does not allow sharing it, and the Rahlfs LXX is CC BY-NC-SA. The code itself is fine to share; anyone who runs it downloads the texts from the original sources (they need Git and Java 17).
- Line-ending warnings (LF to CRLF) on `git add` are harmless.

## Decisions on how the app runs

- The user asked for other ways to run it than "double-click, opens in the browser". Options offered: (1) its own window via Edge app mode, (2) a Tauri/Electron shell, (3) JavaFX WebView, (4) a hosted website (the CCAT data could not be served publicly; it would need dropping or a login), (5) an installable web app.
- Option 1 was built on a branch and worked (closing the window quit the app), but the user **prefers the browser tab** (address bar, tabs, bookmarks) and had the branch deleted. Don't propose the app window again unless they bring it up.

## How the user likes to work

- They send batches of short requests under headings ("# Verse Page", "# Grammar, word by word").
- They want plain-language wording in the app: definitions a layperson understands.
- They want consistent font sizes, and white text on coloured highlights.
- After changes: run the tests, check in the browser preview (1280 px), reinstall the desktop app, and report briefly what changed.
- For bigger choices they like a short list of options with pros and cons, then decide; for trying something out they may ask for a git branch first.
- They declined screen access (computer use) when asked; check things in the browser preview and with scripts instead.
