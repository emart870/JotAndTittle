# Jot & Tittle (Bible Study App)

A private Java Bible study app modelled on BibleHub's interlinear: Spring Boot 4.2, **Java 17 (stay on 17)**,
Thymeleaf, SQLite. It runs on 127.0.0.1 and as a Windows desktop app named "Jot & Tittle". Work happens on `main`.

`HANDOFF.md` holds the detailed history, every file and every past decision; `README.md` lists the features and
data sources. Read them whole only before larger work (see "Saving tokens"). This file holds the rules that apply
every time.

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

## Saving tokens

- **Small tasks don't need `HANDOFF.md` or `README.md`.** For a fix, a wording change or a style tweak in a known
  place, search them (`grep -n`) for the file or feature you touch and read only that part. Read them whole before
  larger work: a new feature, a new area of the code, or a redesign.
- **Read the page as text, not as a picture.** In the browser preview, check with `get_page_text`, `read_page`,
  `read_console_messages` and `javascript_tool` (for cut-off text or sideways scrolling, compare `scrollWidth` with
  `clientWidth`; for sizes and colours, read `getComputedStyle`). Take a screenshot only when the look itself is the
  question, and then one per width, at `scale` 0.5 unless detail matters.
- **Keep command output short.** Run the tests with `-q` (a passing run prints a few lines). On a failure, find the
  failing tests with `grep -l "FAILURE\|ERROR" target/surefire-reports/*.txt` and read only those. Don't print whole
  logs or build output; read the end or search them.

## Design rules (the "Vellum" look)

Use what is already there before adding anything new.

- **Colours:** only the variables in `:root` of `static/style.css` (`--bg`, `--surface`, `--ink`, `--ink2`, `--ink3`,
  `--rule`, `--rule-2`, `--acc`, the grammar colours `--g-*`, …). No new hex values in rules. To tint, use
  `color-mix()` with a variable. Book sections take their colour from `--dc`.
- **Fonts:** `--serif` (Sitka Text) for reading, `--display` (Sitka Banner) for big titles and numbers, its digits in **Palatino Linotype** (the user's choice, 2026-12-11: Sitka's figures look bad; the `"Numerals"` face at the top of `style.css` does it, so any number in `--display` gets them, and new number styles should use `--display` or Palatino too), `--sans`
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
- **Laptops only** (the user's decision, 2026-12-11): design for a 1280 px window; when a layout changes with the
  width, also look at 1920 px. No phone checks and no new phone layouts. No sideways scrolling, nothing cut off.
- **Text:** never cut off or clipped. Prefer wrapping (`text-wrap: balance`) to ellipses. Keep numbered names
  together ("1&nbsp;Thessalonians", using a no-break space).
- **Motion:** none needed; if added, keep it short and respect `prefers-reduced-motion`.

**Lists, pickers and charts:** before designing one, read `docs/design-research.md` (how modern sites show
chapter lists and ranked-word charts). Skip it for other work.

## Checks after every change

**Showcase rounds are light.** When a change only puts trial options on /test-showcase, check it in the preview
(1280 px, no cut-off text, no console errors), then reinstall the desktop app so the user sees the
round at http://127.0.0.1:8080/test-showcase (the address they use; the reinstall is one command and runs the tests).
Add one line to `HANDOFF.md`; don't rewrite the docs or take extra screenshots. Do the full checks below once, when the
chosen option goes into the app.

For every other change:

1. Run the tests (`.\mvnw.cmd -q test`, or `build-desktop.ps1`, which runs them too). All must pass.
2. Check in the browser preview (`bible-study-app-dev-8081`) at 1280 px: no cut-off text, no
   sideways scrolling, no console errors. Restart the preview after CSS, JS or Java changes; the CSS is served at
   a content-hash URL.
3. Reinstall the desktop app (stop "Jot & Tittle", run `build-desktop.ps1`, start it, wait for http://127.0.0.1:8080),
   in the user's Terminal panel (`run_in_terminal`), so `%LOCALAPPDATA%` changes are the real ones.
   - The exact command (plain `.\build-desktop.ps1` is refused: Windows has scripts turned off on this computer):
     `powershell -NoProfile -ExecutionPolicy Bypass -File .\build-desktop.ps1`
   - Read the terminal right after starting it (`read_terminal`), to see that it really is building, before waiting for
     the app.
4. Update `HANDOFF.md` (and `README.md` if a feature changed), then report briefly what changed.
