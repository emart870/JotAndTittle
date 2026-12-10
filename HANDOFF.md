# Hand-off: Bible Study App

Give this file to a new session as its starting context. Read `README.md` too: it lists every feature, every source file and every data source.

## What the project is

- A private Java Bible study app, modelled on BibleHub's interlinear.
- Built with Spring Boot 4.2, Java 17 (stay on 17), Thymeleaf templates and a SQLite database (`data/bible.db`).
- It runs as a web app on 127.0.0.1 and is also packaged with jpackage as a Windows desktop app (tray icon, opens the browser).
- **Name:** the GitHub repository is **Jot & Tittle** (`JotAndTittle`; GitHub names can't contain "&"), picked from ten suggested names. Inside the app it is still called "Bible Study" (page titles, header, desktop shortcut, `%LOCALAPPDATA%\Bible Study`); renaming it in the app was offered but not asked for.
- **Code:** https://github.com/emart870/JotAndTittle (public). See "Git" below.


## How to work on it

- **Dev preview:** `preview_start` with name `bible-study-app-dev-8081` (port 8081).
  - After a start, wait with a curl loop until the page answers before navigating.
  - Static CSS and JS are served at content-hash URLs, so after changing them, **restart the preview server** (`preview_stop`, then `preview_start`).
- **Tests:** `.\mvnw.cmd -q test` (PowerShell), then read `target\surefire-reports\*.txt`.
  - There are currently 19 test classes, all passing.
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
- **Schema rebuilds:** bump `SCHEMA_VERSION` in `BibleImporter.java` (now **"14"**). On the next start, the database is rebuilt from `data/raw` (about 30 s or more).
- **Editing gotchas:**
  - Python heredoc edits should assert `count == 1`.
  - Avoid writing `\u0001`-style escapes through Python or sed; they turned into raw control characters once. GNU sed treats `\u` in a replacement as "uppercase".
  - The Edit tool is safest for exact text.
- **Palette tools** (OKLab optimiser `opt4.py`, helpers `pal.py`, and the dataviz validator in `v/`) live in a session scratchpad. They may be gone; easy to recreate.

## Key files (recently changed)

### Templates

- **`templates/verse.html`:** the verse page.
  - Contents: English text, then the **Hebrew Interlinear / Greek Interlinear** section, drawn with the **Reading line** layout (`layouts :: reading(words, book, lxx, ids)`), chosen by the user from the five on /test-showcase. It replaced the table.
  - LXX view: one section titled "Greek Interlinear (LXX)", with an `h3` heading, English text and a reading line for *each* LXX verse (element ids `lxx<n>-word-<position>`).
  - Holds the `interlinearHead(title)` fragment: the heading plus two switches, Search Multiple Words and Colour coding.
  - The old block-style interlinear was **removed** at the user's request.
- **`templates/grammar.html`:** the small pieces of the interlinear, and the old table (no longer shown anywhere).
  - Fragment `grammarTable(words, book, lxx)`, plus `wordCell`, `pieceCell`, `tagLine` and `grammarCells`.
  - The table was layout 1 on the old showcase; kept, unused.
  - Its small pieces (`wordOriginal`, `wordStrongs`, `pieceOriginal`, `pieceStrongs`, `codeParts`, `meaningText`) are shared with `layouts.html`, so every layout shows the same information.
  - Fragments call each other as `~{grammar :: …}`.
- **`templates/test-showcase.html`** with **`web/TestShowcaseController.java`** and **`web/ColourPalettes.java`:** the **/test-showcase** page (renamed from /colours at the user's request; /colours redirects to it). **The user asked to keep this page**, and uses it from now on for trying out options.
  - **Now:** the user asked to clear the page and show two sets of five designs, and **chose 1. Stepper and 4. Pick mode** (renamed "Search Multiple Words"); both are in the app, and marked "(chosen, now in the app)" on the showcase. The old "Now" cards are labelled "Before".
    - **Picking the range** (`#range-pickers`): each card is a working `form.ws-form.rp-demo` with a `p.rp-readout` saying what it would search: Now (browser number box), 1. Stepper (`.rp-stepper`, − / + buttons that grey out at 0 and 20), 2. Slider (`.rp-slider`, `--pct` fill, label in words), 3. Quick choices (`.rp-pills`, 0 1 2 3 5 10 20), 4. Drop-down in words (`.rp-select`), 5. Plain number (`.rp-plain`, no arrows, "verses" inside). The stepper card uses the app's own `fragments :: rangeStepper`.
    - **Tick boxes** (`#tick-boxes`): each card is a `div.pick-demo.pick-N[data-pick-scope]` around two `layouts :: readingLine` (first 9 words of John 3:16, Genesis 1:1): Now, 1. Gold box, 2. Number button (the number itself toggles), 3. Corner badge (+ in the word's corner), 4. Pick mode (a "Pick words" switch, then clicking a word picks it; a capture-phase click handler in the page), 5. Show on hover (boxes hidden until hover or until one is ticked). Styles: `.pick-1` … `.pick-5` in `style.css`. Design 4 is run by the app's own CSS and `grammar.js` (the scope gets `picking-words`).
    - `grammar.js` keeps ticks in step only inside the closest `[data-pick-scope]` (the whole page on verse pages).
  - **Earlier rounds (cleared from the page, code kept):** the old sections below are no longer on the page, but their Java, fragments and CSS remain (there was no git then, so nothing was deleted).
  - **Interlinear layouts** (old first section): five layouts on John 3:16 and Genesis 1:1, picked with buttons: 1. Table (now), 2. Word on top, 3. Word cards, 4. Reading line, 5. Compact rows. They come from **`templates/layouts.html`** (fragments `stacked`, `cards`, `reading`, `compact`, sharing `partRows`). The user asked for these because Grammar and What it means outshine the Greek/Hebrew and English; the colours stay. The user chose **4. Reading line**, now on the verse pages; the showcase labels it "(now)" and opens on it, and its colour preview uses it too.
  - Hover rings work in every layout: `grammar.js` rings within the closest `[data-pair]` block or table row.
  - **Grammar colours** (old second section): it shows the colour sets side by side, with contrast numbers and the closest pair of colours in each set.
  - It has a live preview on John 3:16 (sample words) and Genesis 1:1, and "See it as" colour-blind filters.
  - "In use now" is read from the `--hl-*` variables in `style.css`.
  - `body.keep-colours` keeps the colours visible even when the verse-page switch is off.
- **`templates/chapter.html`:** previous/next chapter are fixed mid-screen triangle arrows (the `.verse-arrow` CSS).
- **`templates/book.html`** with **`style.css`:** the chapter grid has 10 per row (5 under 560 px).

### Styles and scripts

- **`static/style.css`:**
  - Root font size is 112.5% (18 px).
  - `main` is at most 1180 px wide.
  - Grammar colours are **Jewel tones**, chosen by the user:

    | Slot | Colour |
    |---|---|
    | pos | `#0a47a5` |
    | tense | `#007fad` |
    | voice | `#028858` |
    | mood (and Hebrew type) | `#7930a9` |
    | person | `#b65f00` |
    | case | `#a11122` |
    | number | `#205c00` |
    | gender | `#c7427a` |
    | extra | `#4d5660` |

  - `.hl-off body:not(.keep-colours) .hl` holds the rules for when colour coding is turned off.
  - The switch (`.hl-switch`) is plain gold (`--accent`), with no rainbow.
- **`static/grammar.js`:**
  - Reading line: the Strong's numbers on the line are links (`a.rl-num`, inside `label.rl-pick` for the main number, which keeps `pointer-events: auto` though the label has none) to `/strongs/...`. A click anywhere else in a word's box (`.rl-word`), or Enter / Space on its `button.rl-go`, scrolls to its grammar and flashes it (`data-goto`).
  - And back: the ▲ button in each word's grammar header (`button.stk-up[data-back-up]`, in `layouts :: stacked` when it has ids) scrolls up to the section's `.grammar-head` ("Greek Interlinear"), just below the sticky header (its real height, taller on phones), and flashes the word in the line (`.rl-word.flash`). The user first had "click anywhere in the grammar" and replaced it with this button. In Search Multiple Words mode, a click on the number picks the word instead (the capture handler cancels the link).
  - Hover rings link a grammar piece to its words in "What it means" (same `data-slot`, same row).
  - The persistent Colour coding switch uses localStorage key `bibleStudy.grammarColours = 'off'`.
  - An inline script in the `fragments.html` head sets `html.hl-off` before the page draws.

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
- **Header menu (☰)** in `fragments.html` (`details.site-menu`): Books, Word search. On narrow windows the search box moves under the title.
- **Main search box**: two or more Strong's numbers redirect to the word search.
- **Range stepper** (user's choice): `fragments :: rangeStepper(value, max)` (`span.rp-stepper`: − button, number input `name=range`, `.rp-unit` verse/verses, + button), run by **`static/stepper.js`** (clamps 0..max, greys out the ends). Used in `word-search.html` and in the verse-page bar.
- **Search Multiple Words** (user's choice, pick mode): a switch `[data-pick-mode]` in `verse.html`'s `interlinearHead`, beside Colour coding (not remembered between pages; turned back on if the page comes back with words still picked). It puts `picking-words` on `<body>`; `grammar.js` then catches clicks on `.rl-word` (capture phase) and ticks the word's hidden `.rl-check` instead of going to its grammar. CSS `:is(.grammar-detail, .pick-4)` hides the boxes and makes picked words gold.
- **Reading line tick boxes** (hidden on verse pages): `layouts :: pick` on each word's main Strong's number (Hebrew prefixes have no box, but are links like every number on the line); the word itself is a `button.rl-go` (data-goto). The bar `layouts :: wordPick(lxx)` (verse pages) is run by `grammar.js`. `layouts :: reading` = `readingLine` (the word line) + the grammar below it.

## Open ideas the user raised but did not ask for yet

- No pending requests. Everything is committed and pushed (latest: Strong's numbers on the line open their page; the ▲ button on each word's grammar goes back up).
- Possible follow-ups, only if the user asks:
  - show the name "Jot & Tittle" in the app itself (header, page titles, desktop app name);
  - a link to /test-showcase from somewhere in the app (the ☰ menu would be the place) (it is reachable only by typing the address);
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
