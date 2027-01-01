# Bible Study App

An interlinear Bible in your browser, written in Java (Spring Boot), called **Jot & Tittle** (the desktop app too, since 2026-12-11; before that it was named Bible Study). It is set like a printed book in a warm dark style ("Vellum"): text faces, hairlines instead of boxes, and on every page a narrow margin column on the left that says where you are and how to move on. For any verse it shows:

- the English text (Berean Standard Bible), with the two verses before and after it as one passage, the verse itself lit
- in the header of every page, **Study** (the home page) and **Search** (the word search), and a search box for a reference (`John 3:16`) or a Strong's number (`G26`); press **/** anywhere to type in it
- on the home page, **The Holy Book**: the books as tiles of one size in even columns, each with its name in Hebrew or Greek beneath and each section in its own colour, grouped in rows: the Old Testament in the order of the Hebrew Bible (the Law; the Prophets, Former and Latter, with the Latter Prophets as the Three and the Twelve; the Writings: Sifrei Emet (Books Of Truth: Job, Proverbs, Psalms), Megilloth in festival order, Historical Books); the New Testament as the Gospels, History (Acts), the Pauline Epistles (Epistles To The Saints, then Epistles To Fellow Workers), the General Epistles (the Epistle Of The Exhorter, Hebrews; the Epistles Of The Pillars, James, Peter and John, from Galatians 2:9; the Epistle Of The Brother, Jude) and Prophecy (Revelation)
- on a book's page, its chapters in groups of ten, a row each with how the chapter begins and how many verses it has; on a chapter's page, each verse on its own line with a big verse number that opens it word by word (pointing anywhere to the left of a verse's text lights it; a bar runs down the side of each verse). Beside a book's chapters, **Most Used Words In The Book**: the 20 Hebrew (or Aramaic) or Greek words the book uses most, all forms of a word counted together, each in its dictionary form with its English in square brackets (`λόγος [word]`), ranked, with a count and a bar each (small words like "and", "the", "to be" and "to say" are left out)
- each Hebrew (OT) or Greek (NT) word with its pronunciation, English meaning and grammar
- the **Hebrew Interlinear** or **Greek Interlinear**, laid out as a **reading line**: first the verse word by word in reading order (right to left for Hebrew), each word with its Strong's number, the word, how to say it and its English, like a printed interlinear; and beside the verse a note **on this word**, for the word selected on the line. Clicking a Strong's number in the line opens its page; clicking anywhere else on a word (or the ← → keys) selects it, and the address remembers it. The note gives the word, how to say it and its English, its dictionary form, its Strong's number with how many times it occurs (a link to its page), and for Hebrew the Greek word the LXX used for it. A Hebrew word written as one but made of pieces (הַ/שָּׁמַיִם, "the" + "heavens") gets a part per piece. Its grammar is a list per piece, each in its own colour: Greek `V-AAI-3S` is Part of Speech: **Verb**, Tense: **Aorist**, Voice: **Active**, Mood: **Indicative**, Person: **3rd**, Number: **Singular**; Hebrew `HVqp3ms` is Part of Speech: **Verb**, Stem: **Qal (Simple, Active)**, Form: **Perfect (Past/present, Indicative)**, Person, Gender and Number. What it means is written from those pieces, above the list, with each piece's words underlined in the same colour: "an action · that happened, as a simple event ('did') · stated as a fact · done by · one · person or thing · being talked about (he, she or it)". Hovering a piece rings its partner. A **Color Coding** switch at the head of the word's grammar turns the colours off; the choice is remembered, so other verses open the same way until it is turned back on. LXX words use the same codes as the New Testament
- **your notes** on each verse, beside it on lined paper, saved as you type in your OneDrive (`OneDrive\Jot & Tittle\Notes`, one file per book), so they're in the cloud too and on any computer signed in to the same OneDrive. Each time the app starts or quits it keeps a dated copy of all of them in `Backups` there (the last 30). "Export all notes" downloads them as one file, and "Import…" adds such a file (or a backup) back without losing anything. Tab indents (a selection of lines too) and Shift+Tab takes the indent off; press Escape and then Tab to move on from the box
- notes can be **formatted** (bold, italics, lists, quotes, from buttons over the note or Ctrl+B / Ctrl+I), and three kinds of words become links: **tags** like #love, **verse references** like Numbers 21:9, and **Strong's numbers** like G25 (pointing at one shows the word). Under a note: the other notes that mention the verse or share a tag. The **Your notes** page (Notes in the top bar) lists and searches every note, by word or by tag
- on a verse page, the note on the word you click sits under the verse, and your notes have the right-hand column to themselves; on a wide window the line between the verse and your notes can be dragged to change their widths (or focused and moved with the arrow keys; a double-click puts it back). The width stays while you stay on that verse, and goes back to the usual one when you open another verse
- **your own cross-references** on a chapter's page and on a verse's page (the same ones, with the same letters): **Ctrl+right-click** a word and type the verse it points to (the book's name is suggested as you type: "Psa" offers Psalms; `rom 5 8`, a range such as `1 John 1:7-9`, or a whole chapter such as `John 1`, each shown with its first verse; several per word, × takes one away). **To point to one word**, not the whole verse: the verse you type pops up on a card under the field; click the word there (or press ↓, move with the arrow keys and press Enter). Enter in the field, or “The whole verse”, points to the verse as a whole. Every cross-reference goes both ways: the word it points to gets a letter of its own (a verse pointed to as a whole gets it at its end), listing the verses that point to it, and the word is underlined where the verse is quoted. The word then has a small raised letter after it (a, b, c… through the chapter, as in a printed study Bible); click it and the verses it points to unfold under the verse with their text, each a link to its page. **Edit** in the fold-out adds a field for another verse, puts a × on each verse to remove it (on a verse that points here, it removes the link at the verse it came from too), offers **Change the word** (or **Pick a word**) to point to another word of the same verse, and lets you drag the verses into a new order (or move them with ↑ ↓). They are saved at once beside your notes (`OneDrive\Jot & Tittle\Notes\Cross-references`, one file per book, with a dated copy in `Backups` each time the app starts and quits)
- **cross-references and notes on a whole verse**: on a chapter's page, beside each verse, a narrow column (as in a study Bible's margin) shows the verses it points to as a whole and your note on it. Click the big **→** before them to edit them: they stand one to a line, with a field under them to add one, a click to strike one out and a ⠿ grip to drag them into a new order; click the → again to finish (the struck ones are removed then). **Ctrl+right-click** a verse's number to add the first one. On a verse's page the same cross-references unfold from a **→** at the verse's end, with their text and an Edit button (there, too, a click strikes one out and Done removes it); Ctrl+right-click a verse's number there to add the first one.
- **notes on single words**, inside your note on the verse: write the word in quotes and then braces, `“world”{ your note }` (or `“world” 2{ … }` for the second "world" of the verse); what is inside the braces is the note on that word, and what comes after belongs to the verse again. The word gets a small raised number (1, 2, 3… through the chapter); click it to read the note under the verse. **Ctrl+click** a word to write the quotes and braces for you (with the right number) and put the cursor inside, or to jump inside them if they are there; **Ctrl+right-click** a word to add a cross-reference to it (while Ctrl is held, the word under the mouse lights up)
- the Strong's number of every word, which links to a lexicon entry and to every other verse where that word appears
- on a Strong's page, the word large, with its transliteration, how to say it and its meaning under it, and beside it the **Strong's Entry**; then its Old Testament, New Testament or LXX usage, with how many occurrences and in how many books on the title's line; then the occurrences, with the word's forms and the dictionaries beside them, one at a time (a tab each, in this order). A Greek word ends with **From the Hebrew** (the Hebrew words it translates in the LXX); a Hebrew word has **Brown-Driver-Briggs** and **LXX Usage** (the Greek words the LXX uses for it, most first, with counts)
- on a Strong's page, the **forms of the word**: a verse word by word at the top (click a number for every form of that word, or the Greek or Hebrew word for that form only), and a list of every form with its count beside the occurrences, also by kind (only the past, only commands, only one case); each occurrence has the original, the English and a word-for-word line. On a verse page, "Only this form" under a word's count goes there too
- on a Hebrew Strong's page, two fuller lexicons: **Brown-Driver-Briggs** (numbered senses, verb stems, how often BDB counts the word) and **Strong's Hebrew Dictionary** (where the word comes from, its meaning, and every way the KJV translates it)
- on a Greek Strong's page, **Strong's Greek Dictionary** at the top (where the word comes from, its meaning, and every way the KJV translates it, with links to related Greek and Hebrew numbers), then as tabs Abbott-Smith's lexicon (laid out by numbered sense, with the LXX note and synonyms set apart) and **Thayer's Greek-English Lexicon** (the full 1889 entry, with numbered senses, every verse reference a link to its verse, and a short key to the Greek editions Thayer compares)
- on a Strong's page, a chart of how often the word occurs in each book: every book of the Testament is a column, in the home page's order and grouped by its sections in their colours, so the books where it is never used show too (a dot). Point at a column for the book's name and count ("Isaiah: 1"); click it to see a second chart, chapter by chapter, joined to the book's column like a folder and its tab (the same columns, in the book's colour, each with its count; a long book such as Psalms in rows of 50), and to list only that book's verses; click a chapter to list only its verses. Click the chapter again, or the chart's heading or chapter count, to see the whole book again; click the book again, or the count on the title's line, to see every book again. The page updates in place, without jumping to the top. The chapter chart shows each chapter's count. The **New Testament** / **LXX** switch also updates in place
- in the list of verses, the English that translates the word is in bold (from the BSB's own word-by-word translation tables; for LXX verses, matched by meaning as a best guess)
- on a chapter or verse page, the **previous and next chapter or verse** in the window's bottom corners, like a printed book's page number (the full book name over the chapter or chapter:verse), going on from book to book in the Hebrew Bible's order
- on every page, **mouse gestures**: hold the right button and click the left to go back; hold the left and click the right to go forward
- for Old Testament verses, a switch in the margin (the big letters א Hebrew / Α LXX) between the **Hebrew Interlinear** (the default) and the **LXX (Greek) Interlinear** (the Greek Old Testament, with Brenton's translation in modern English, LXX2012). When one Hebrew verse matches several LXX verses, each has its own English and reading line
- in the note on a Hebrew word, the Strong's number of the Greek word the LXX translated it with: under **In the LXX** with the Greek itself (`G746 ἀρχῇ`, or "no separate Greek word"), or, for a word made of pieces, beside each piece's own number (`H7225 LXX G746`; `LXX –` means the LXX has no separate word for it)
- on a Strong's page, the words the LXX most often uses for a Hebrew word (its LXX Usage tab), or for a Greek word the Hebrew words it most often translates (its From the Hebrew tab)
- on a Greek Strong's page, a switch between its New Testament verses and its **LXX verses** (the two titles, "New Testament Usage" and "LXX Usage", side by side), each linking to the verse page in the LXX view
- the **word search** (**/word-search**, **Search** at the top of every page): the verses where several Strong's numbers appear together, e.g. `G26 G4102`. **Within** (a − / + stepper; the number can also be typed) sets how many verses apart they may be: 0 (the default) finds verses with every word; 3 finds passages where every word appears within 3 verses of each other (up to 20; a passage can cross a chapter break but not a book). Greek numbers search the New Testament and the LXX (a switch with a count for each), Hebrew numbers the Hebrew Old Testament. Each word has its own colour, in its line at the top, the Hebrew or Greek found and the English. Verses inside a passage that have none of the words are shown quieter, for the context. A **By book** bar chart, like the one on a Strong's page, shows the number of matches in each book, in Biblical Order or Descending Order (the list of results itself stays in English Bible order); click a book to list only its matches. Typing several numbers in the main search box opens the word search too
- on a verse page, a **Search Multiple Words** switch at the end of the line above the interlinear: while it is on, clicking a word on the reading line picks it (it gets a ✓ and an accent bar) instead of showing its note. A bar at the foot of the window lists the picked words; set **within** and **Find verses** opens the word search with them (on an LXX page it opens on the LXX). Picking a number picks the same number elsewhere on the page

- the **English search** (**/english-search**, or type words in quotes in the search box at the top: `"living water"`; without quotes the box looks for a passage and forgives spelling and spaces, so `Jhon3` opens John 3; a quote no verse has word for word still finds the verses with all its words): the verses of the Berean Standard Bible with every word you type, searched as you type. It forgives spelling mistakes (`beleive` finds believe), finds other forms of a word (`loved` finds love and loving) and the end of an unfinished last word (`jerus` finds Jerusalem); small words like "the" aren't needed, and words in quotes must stand side by side (`"living water"`). The best matches come first (the words in the order typed, close together), or switch to Bible order. Over the results, each word says what it was read as

- the **test showcase**, **/test-showcase** (e.g. http://127.0.0.1:8080/test-showcase; the old address /colours leads there), for trying out looks and layouts before they go into the app. It is empty between rounds and is reached only by typing its address

## Desktop app (double-click)

Double-click **Jot & Tittle** on the Desktop or in the Start menu. Your browser opens on the home page after a few seconds, and an open-book icon appears in the notification area by the clock (it may be under the `^` arrow). Right-click that icon for **Open Jot & Tittle** and **Quit Jot & Tittle**; double-clicking it opens the browser again, and so does double-clicking the desktop shortcut while the app is running.

- The app is in `%LOCALAPPDATA%\Programs\Jot & Tittle` (about 160 MB, including its own copy of Java).
- Its data is in `%LOCALAPPDATA%\Jot & Tittle\data` (a copy of this project's `data` folder), and its log in `%LOCALAPPDATA%\Jot & Tittle\logs\jot-and-tittle.log`. (`build-desktop.ps1` moves the data of the older "Bible Study" app to this folder and removes its program and shortcuts.) If it can't start, the reason is also saved in `logs\startup-errors.log`.
- Only one copy runs at a time: opening it again while it is starting just waits for it, then opens the browser.
- It needs no internet, except once after an update that adds new Bible data (see "Getting the newest version"). Only this computer can open it (it listens on 127.0.0.1 only).
- Only one copy can use port 8080, so quit the desktop app before running the app from PowerShell, and the other way round.

To build or update it after changing the code or pulling new code (quit the app first):

```powershell
powershell -ExecutionPolicy Bypass -File .\build-desktop.ps1
```

To remove it, delete those two folders and the two shortcuts.

## Run it from the code

```powershell
.\mvnw.cmd spring-boot:run
```

Then open http://localhost:8080. Stop it with `Ctrl+C`.

The first start downloads the source files into `data/raw` (about 180 MB) and builds `data/bible.db`, which takes about a minute. Later starts take a few seconds.

Things to try: search for `John 3:16`, `Gen 1:1`, `Psalm 23`, `1 Cor 13:4`, or a Strong's number such as `G26` or `H430`. On `Isaiah 7:14`, switch to "LXX (Greek) Interlinear" to see παρθένος; `Psalm 23:1` is Psalm 22:1 in the LXX.

## Getting the newest version

1. Quit the app: for the desktop app, right-click its icon by the clock, then **Quit Jot & Tittle**; when it runs from PowerShell, press `Ctrl+C`.
2. In the project folder, get the new code:

   ```powershell
   git pull
   ```

3. Start it again. For the desktop app, reinstall it first, since the installed copy doesn't change by itself:

   ```powershell
   powershell -ExecutionPolicy Bypass -File .\build-desktop.ps1
   ```

   From PowerShell, just run `.\mvnw.cmd spring-boot:run` as usual.

You don't need to touch the `data` folder. `git pull` leaves it alone (it isn't in the repository), and when an update needs new Bible data (such as Thayer's lexicon), the first start downloads what is missing and rebuilds the database by itself. That start takes a minute or two and needs the internet once; later starts take a few seconds again. The desktop app does the same in its own data folder.

Your notes are kept through every update. If an older version kept your notes in the browser, they move into the notes folder the first time you open a verse page in that browser.

If the first start after an update fails, quit the app, delete `bible.db` (in `data`, or for the desktop app in `%LOCALAPPDATA%\Jot & Tittle\data`) and start it again: it builds a new one. The reason it failed is shown in the PowerShell window, or for the desktop app in its log (see "Desktop app" above).

## How it is organized

| Path | What it does |
|---|---|
| `src/main/java/com/biblestudy/data/SourceFiles.java` | Lists the source files and downloads any that are missing |
| `src/main/java/com/biblestudy/data/BibleImporter.java` | Builds the SQLite database from those files on first start |
| `src/main/java/com/biblestudy/data/GrammarCodeParser.java` | Reads the plain-English explanations of grammar codes |
| `src/main/java/com/biblestudy/data/HebrewLexiconImporter.java` | Adds Brown-Driver-Briggs and Strong's Hebrew Dictionary to the Hebrew Strong's pages |
| `src/main/java/com/biblestudy/data/GreekLexiconImporter.java` | Adds Strong's Greek Dictionary to the Greek Strong's pages |
| `src/main/java/com/biblestudy/data/ThayerImporter.java` | Adds Thayer's Greek-English Lexicon to the Greek Strong's pages (Markdown to HTML, verse and Strong's links) |
| `src/main/java/com/biblestudy/data/BsbTags.java` | Finds which English words of each BSB verse translate which Strong's number |
| `src/main/java/com/biblestudy/data/GreekDefinition.java` | Lays out the Greek lexicon entries by sense |
| `src/main/java/com/biblestudy/data/LxxImporter.java` | Adds the LXX words, Brenton's English, and the Hebrew-to-Greek word links |
| `src/main/java/com/biblestudy/data/LxxAlignment.java` | Matches the CATSS parallel text to the Hebrew and Greek words by spelling |
| `src/main/java/com/biblestudy/data/EnglishLxxAligner.java` | Fits the LXX2012 wording into the LXX verse numbering |
| `src/main/java/com/biblestudy/model/LxxBooks.java` | Book names in the LXX sources (e.g. Nehemiah is 2 Esdras 11-23) |
| `src/main/java/com/biblestudy/model/LxxGrammar.java` | Reads LXX grammar codes such as `V.AAI3S` |
| `src/main/java/com/biblestudy/model/GrammarMeaning.java` | Writes what a grammar code means, with words for each piece of the grammar in that piece's colour |
| `src/main/java/com/biblestudy/repo/BibleRepository.java` | All database queries (verse, words, lexicon, concordance) |
| `src/main/java/com/biblestudy/web/` | Web pages: home, book, chapter, verse, Strong's, the word search (`WordSearchController.java`), and the test showcase (`TestShowcaseController.java`) |
| `src/main/resources/templates/grammar.html` | A word's Strong's number with the LXX's Greek for it ("H7225 · LXX G746") |
| `src/main/java/com/biblestudy/model/PassageFinder.java` | The word search's core: the shortest passages where all the words appear within a range of verses |
| `src/main/java/com/biblestudy/repo/WordSearchRepository.java` | The word search's queries: verses in reading order (Bible and LXX), and the passages with the words marked |
| `src/main/resources/templates/layouts.html` | The verse page's interlinear: the reading line, the note on a word (its grammar), and the word-search bar |
| `src/main/java/com/biblestudy/model/Books.java` | The 66 books and parsing of references like "1 cor 13:4" |
| `src/main/java/com/biblestudy/model/BookGroups.java` | How the home page groups the books (Hebrew Bible order; New Testament sections) |
| `src/main/java/com/biblestudy/DesktopMode.java` | The double-click app: tray icon, opening the browser, data folder |
| `build-desktop.ps1`, `packaging/icon.ico` | Builds and installs the desktop app with `jpackage` (part of any JDK 14 or later; the script finds it through `JAVA_HOME`, the `java` command or the usual JDK folders) |
| `src/main/resources/templates/` | HTML pages (Thymeleaf) |
| `src/main/resources/static/style.css` | Styling: the "Vellum" look, every colour a variable at the top |
| `src/main/resources/static/grammar.js` | The verse page: selecting a word, your notes, Colour coding, Search Multiple Words, the rings between grammar and meaning |
| `src/main/resources/static/stepper.js` | The − / + range steppers (word search form, and the bar on verse pages) |
| `src/main/resources/static/gestures.js` | The mouse gestures for back and forward, on every page |
| `src/main/resources/static/charts.js` | The book and chapter bar charts (Strong's pages and the word search): the switches, and loading a book's list in place |

`reports/grammar-combinations.md` lists every grammar description the interlinear table can show, with counts. To make it again: `.\mvnw.cmd test -Dtest=GrammarReport -DgrammarReport=true`.

To rebuild the database after changing the importer, increase `SCHEMA_VERSION` in `BibleImporter.java` (or delete `data/bible.db`).

## Notes

- **Greek text:** the words of the Nestle-Aland text, which modern translations follow. Verses that are only in the Textus Receptus (the Greek text behind the KJV), such as Mark 16:9-20 and John 7:53-8:11, show that Greek instead.
- **Hebrew text:** the Leningrad Codex, following the Qere readings. Psalm titles appear at the start of verse 1, as in English Bibles.
- **LXX text:** Rahlfs' 1935 edition. Joshua and Judges follow Codex Vaticanus and Daniel follows Theodotion, the versions Brenton translated. The LXX verse is found through the Hebrew-Greek alignment, so when the numbering differs (e.g. Psalms, Jeremiah 25-51) the page shows the right LXX verse and its number.
- **English of the LXX:** LXX2012 is Brenton's translation with modern spelling and wording, but it numbers many verses the way English Bibles do (it merges Psalm titles into verse 1, and Malachi 4 is the LXX's 3:19-24). So its wording is matched, word by word, to Brenton's 1851 edition, which uses the LXX numbering, and cut at those verse boundaries. Where LXX2012 has no text, including all of Nehemiah, which it leaves out, the page shows the 1851 wording and says so. Verses only the LXX has, numbered with a letter (2 Chronicles 35:19a-d), are included. About 200 LXX verses have no English in either (mostly Proverbs 24-31, which Rahlfs orders differently); in the list of verses on a Strong's page, those show the Greek instead. `⌃` in LXX2012 marks a plural "you".
- **How the Hebrew-Greek links are made:** the CATSS parallel text pairs each Hebrew word or short phrase with its Greek translation. Each pair is matched to the Hebrew and Greek words here by spelling (about 99% of Hebrew words match). Inside a pair, each Greek word goes to the Hebrew word part it is most often paired with across the whole Old Testament. This is right for most words. In longer phrases a small word ("and", "me") can land on the wrong neighbour, and "the" (G3588) is left out when another Greek word is linked to the same part.
- **Java 17 on Windows:** older Java 17 builds have a bug ("Unable to establish loopback connection") that stops the web server from starting when the Windows temp folder path contains a space or a short `~1` name. `BibleStudyAppApplication.main` works around it. Updating Java 17 also fixes it: `winget upgrade EclipseAdoptium.Temurin.17.JDK`.

## Data sources and licences

- Hebrew and Greek text, Strong's tagging, glosses, the TBESH/TBESG lexicons and the TEHMC/TEGMC grammar explanations: [STEPBible.org](https://STEPBible.github.io/STEPBible-Data/) data by Tyndale House, Cambridge, licensed [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
- English text: [Berean Standard Bible](https://berean.bible), public domain, and its translation tables (which English words translate which Hebrew or Greek word), public domain.
- LXX: Rahlfs 1935 word list, glosses, transliteration and Strong's numbers by [Eliran Wong](https://github.com/eliranwong/LXX-Rahlfs-1935), licensed [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/), based on the CATSS LXX morphology (with James Tauber's corrections).
- Hebrew-Greek alignment: CATSS parallel Hebrew-Greek text, [CCAT, University of Pennsylvania](http://ccat.sas.upenn.edu/). **Used under the CCAT user agreement: private, non-commercial use only.** Don't publish or share the downloaded data or `data/bible.db`, and don't host this app publicly without CCAT's permission. The agreement asks each user to sign and return a user declaration (`data/raw/catss/00.user-declaration.txt`).
- Hebrew lexicons: Brown-Driver-Briggs and Strong's Hebrew Dictionary (both public domain), with the Lexical Index linking them to Strong's numbers, from the [Open Scriptures Hebrew Bible Project](https://github.com/openscriptures/HebrewLexicon), licensed [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Many BDB entries there are still the outline of the full entry (senses without all the verse references).
- Strong's Greek Dictionary (public domain), Ulrik Petersen's XML edition, from [Open Scriptures](https://github.com/openscriptures/strongs). That edition writes out Strong's "gen." (generally) as "genitive case" in many definitions; the app puts "generally" back.
- Thayer's Greek-English Lexicon of the New Testament (J. H. Thayer, corrected edition 1889, public domain), keyed to Strong's numbers, in the [Every Promise edition](https://github.com/imbennyhim/Every-Promise-Thayers) (CC0), downloaded from a fixed commit. 5,521 entries; about 100 of them are only the short "Thayer's Definitions" form, and the edition keeps some transcription slips of its source.
- English LXX: [LXX2012](https://ebible.org/Scriptures/details.php?id=eng-lxx2012), Sir Lancelot Brenton's translation updated to modern American English by Michael Paul Johnson, public domain; and Brenton's original (1851), public domain, from [eBible.org](https://ebible.org/Scriptures/details.php?id=eng-Brenton).
