# Design research

Notes from research on how modern sites show lists and charts. `CLAUDE.md` points here: read this file before
designing a list, picker or chart, not for other work. The general design rules (the Vellum look) are in `CLAUDE.md`.

## Lists and pickers (2026-12-10)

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

## Bar charts (2026-12-10)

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
