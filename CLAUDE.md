# Jot & Tittle (Bible Study App)

A private Java Bible study app modelled on BibleHub's interlinear: Spring Boot 4.2, **Java 17 (stay on 17)**,
Thymeleaf, SQLite. It runs on 127.0.0.1 and as a Windows desktop app named "Jot & Tittle". Work happens on `main`.

`HANDOFF.md` holds the detailed history, every file and every past decision; `README.md` lists the features and
data sources. Read them before larger work. This file holds the rules that apply every time.

## Working rules

- **Commit or push only when the user asks** ("Commit and push"). End commit messages with the `Co-Authored-By` line.
- **Never commit `/data/`.** The CCAT agreement does not allow sharing it, and the Rahlfs LXX is CC BY-NC-SA.
- Plain language, in the app and in replies: a layperson should understand every label and definition.
- For bigger choices, give a short list of options with pros and cons and let the user decide. For a look or
  layout, build the options (usually five) on **/test-showcase** first, using the app's own markup and styles, then
  move the chosen one into the app and clear the page when the user asks.
- The user prefers the browser tab over an app window, and declined screen access (computer use). Check things in
  the browser preview and with scripts.
- Never enter passwords for the user.

## Design rules (the "Vellum" look)

Use what is already there before adding anything new.

- **Colours:** only the variables in `:root` of `static/style.css` (`--bg`, `--surface`, `--ink`, `--ink2`, `--ink3`,
  `--rule`, `--rule-2`, `--acc`, the grammar colours `--g-*`, …). No new hex values in rules. To tint, use
  `color-mix()` with a variable. Book sections take their colour from `--dc`.
- **Fonts:** `--serif` (Sitka Text) for reading, `--display` (Sitka Banner) for big titles and numbers, `--sans`
  (Segoe UI Variable) for labels and controls, `--hebrew-font` and `--greek-font` for the original languages. Only
  fonts that ship with Windows, so the app works without internet. Keep sizes consistent with similar text
  elsewhere.
- **Layout:** every page is the 112 px sticky margin column (where you are, how to move on) plus the content.
  Prefer hairlines and spacing to boxes and shadows. Line things up on the page's existing columns; a new element
  should not start a new grid of its own.
- **Order of titles:** each level clearly quieter than the one above (page, testament, section, group, set). One
  main thing per screen should stand out.
- **Colour is never the only signal:** colour-coded things also have a label, position or shape. Colour coding
  can be switched off (`html.hl-off`), and the page must still make sense.
- **Contrast:** text at least 4.5:1 on its background (large text 3:1). `--ink3` is the faintest allowed for text.
- **Keyboard and screen readers:** every control is a real `button` or `a`, reachable with Tab, with the visible
  `:focus-visible` ring. Toggles carry `aria-pressed` or `aria-expanded`. Decorative text (like the Hebrew or Greek
  name on a book tile) is `aria-hidden` when the English already says it.
- **Responsive:** design for 1280 px first, and it must also work on a phone (375 px): no sideways scrolling,
  nothing cut off, tap targets about 40 px. Use the existing breakpoints (900, 720, 460 px) where they fit.
- **Text:** never cut off or clipped. Prefer wrapping (`text-wrap: balance`) to ellipses. Keep numbered names
  together ("1&nbsp;Thessalonians", using a no-break space).
- **Motion:** none needed; if added, keep it short and respect `prefers-reduced-motion`.

### Lists and pickers (from research, 2026-12-10)

How modern sites show collections like chapters, episodes, tracks and lessons:

- **List or grid?** Lists for items you read and compare (text, details); grids for items you recognise by sight
  (pictures) or by a short label alone (numbers). Lists also scan faster and use less space (NN/g, Microsoft).
- **The tracklist row** (Spotify, Apple Music): number on the left (quiet, tabular), the main text in the middle
  (most prominent), a short fact on the right (muted, right-aligned). The whole row is the target.
- **Tables of contents** give a scannable overview and direct access. Split long ones into labelled chunks; a
  sticky one should highlight where you are; a short page may not need one (NN/g).
- **Long lists need a way to jump:** a section index at the side (Apple's A–Z index) or labelled groups. Bible
  books run from 1 to 150 chapters, so every design must work for both.
- **Courses** (LearnDash, LearnUpon): grouped sections, a clear "you are here" state, done marks and a progress
  bar, and "continue where you left off".
- **Big targets:** Bible-app users praise large boxes and dislike small pop-up pickers on touch screens.
- **Detail on demand:** show the essentials and reveal more on hover or focus, but never hide what a phone user
  needs, since phones have no hover.

### Bar charts (from research, 2026-12-10)

- **Horizontal bars for ranked words** (long labels read left to right), sorted most first. Lollipops (a thin stem
  and a dot) or dot plots are lighter alternatives when there are many rows; word clouds are not precise.
- **Maximise data, minimise ink** (Tufte): no backgrounds, borders, shadows, gradients or 3-D. Value labels at the
  bar ends replace gridlines; if a grid is needed it is a 1 px solid hairline in a quiet grey.
- **One colour for one series**, no legend; use a second colour only to highlight the one thing the chart is about
  (the Economist/FT way: one accent, the rest grey).
- **Marks:** bars at most 24 px thick with air between them; 4 px rounded ends, square at the baseline; lines 2 px;
  dots at least 8 px with a 2 px ring in the background colour.
- **Text in text colours**, never in the bar colour; numbers in a column use tabular figures, one big standalone
  number uses normal ones. A label that doesn't fit inside a bar goes outside it, never clipped.
- **Restraint** (Stripe, Linear, Vercel): dark, quiet chrome, few charts, one hero number at most per view, the rest
  as plain numbers.
- **Hover and focus** highlight a mark and give its details, but every value is also visible or in the text.
- Title a chart with what it shows ("Most used words"), not a conclusion.

## Checks after every change

**Showcase rounds are light.** When a change only puts trial options on /test-showcase, check it in the preview
(1280 px and phone width, no cut-off text, no console errors), then reinstall the desktop app so the user sees the
round at http://127.0.0.1:8080/test-showcase (the address they use; the reinstall is one command and runs the tests).
Add one line to `HANDOFF.md`; don't rewrite the docs or take extra screenshots. Do the full checks below once, when the
chosen option goes into the app.

For every other change:

1. Run the tests (`.\mvnw.cmd -q test`, or `build-desktop.ps1`, which runs them too). All must pass.
2. Check in the browser preview (`bible-study-app-dev-8081`) at 1280 px and at phone width: no cut-off text, no
   sideways scrolling, no console errors. Restart the preview after CSS, JS or Java changes; the CSS is served at
   a content-hash URL.
3. Reinstall the desktop app (stop "Jot & Tittle", run `build-desktop.ps1`, start it, wait for http://127.0.0.1:8080),
   in the user's Terminal panel (`run_in_terminal`), so `%LOCALAPPDATA%` changes are the real ones.
4. Update `HANDOFF.md` (and `README.md` if a feature changed), then report briefly what changed.
