// A verse page. Pointing at a piece of grammar in the note on a word (Gender: Feminine) rings the words that explain
// it in what it means (female), and the other way round, so the pair can be matched without relying on colour.
// The rings stay inside one part of the word ([data-pair]).
(function () {
    function ring(e, on) {
        var el = e.target.closest && e.target.closest('[data-slot]');
        var row = el && el.closest('[data-pair], tr');
        if (!row) return;
        row.querySelectorAll('[data-slot="' + el.getAttribute('data-slot') + '"]').forEach(function (x) {
            x.classList.toggle('linked', on);
        });
    }
    // The "Color Coding" switch (beside "On this word"): turning it off is remembered, so other verses open without colours until it is
    // turned back on. The class on <html> is also set by a script in the page head, before anything is drawn.
    var KEY = 'bibleStudy.grammarColours';
    function show() {
        var on = !document.documentElement.classList.contains('hl-off');
        document.querySelectorAll('[data-hl-toggle]').forEach(function (b) {
            b.setAttribute('aria-checked', String(on));
        });
    }
    addEventListener('click', function (e) {
        if (!e.target.closest || !e.target.closest('[data-hl-toggle]')) return;
        var off = document.documentElement.classList.toggle('hl-off');
        try { if (off) localStorage.setItem(KEY, 'off'); else localStorage.removeItem(KEY); } catch (x) {}
        show();
    });
    // Coming back to a page with the Back button can show it as it was: bring the switch in line with the setting.
    addEventListener('pageshow', function () {
        var off = false;
        try { off = localStorage.getItem(KEY) === 'off'; } catch (x) {}
        document.documentElement.classList.toggle('hl-off', off);
        show();
    });
    show();
    // The reading line: a click on a word (or Enter / Space on it, or the ← → keys) selects it and shows its note
    // beside the verse; its Strong's numbers are links to their own pages. The selected word is kept in the
    // address (#w=word-3), so coming back to the page shows the same word.
    function select(go, keep) {
        var note = go && document.getElementById(go.getAttribute('data-goto'));
        if (!note) return;
        document.querySelectorAll('.rl-word.on').forEach(function (w) { w.classList.remove('on'); });
        go.closest('.rl-word').classList.add('on');
        document.querySelectorAll('.wd').forEach(function (n) { n.hidden = n !== note; });
        var box = note.closest('.note-word');
        if (box) box.scrollTop = 0;
        if (!keep) {
            history.replaceState(history.state, '', '#w=' + note.id);
            // When the note is under the verse (a narrow window) and out of sight, bring it into view.
            var r = note.getBoundingClientRect();
            if (r.top > innerHeight || r.bottom < 0) note.scrollIntoView({ behavior: 'smooth', block: 'start' });
        }
    }
    addEventListener('click', function (e) {
        if (!e.target.closest || e.target.closest('a, .rl-check')) return;
        var box = e.target.closest('.rl-word');
        if (box) select(box.querySelector('[data-goto]'));
    });
    addEventListener('keydown', function (e) {
        if (e.key !== 'ArrowRight' && e.key !== 'ArrowLeft') return;
        if (e.altKey || e.ctrlKey || e.metaKey || e.shiftKey) return;
        if (e.target.closest && e.target.closest('input, textarea, select, [contenteditable], [data-col-handle]')) return;
        var words = Array.from(document.querySelectorAll('.rl-go'));
        var on = document.querySelector('.rl-word.on .rl-go');
        if (!words.length) return;
        var line = (on || words[0]).closest('.rl-line');
        var step = e.key === 'ArrowRight' ? 1 : -1;
        if (line && line.dir === 'rtl') step = -step;   // Hebrew reads right to left
        var next = words[(words.indexOf(on) + step + words.length) % words.length];
        select(next);
        if (document.activeElement && document.activeElement.classList.contains('rl-go')) next.focus();
        e.preventDefault();
    });
    function fromAddress() {
        var m = /^#w=([\w-]+)$/.exec(location.hash);
        if (m) select(document.querySelector('.rl-go[data-goto="' + m[1] + '"]'), true);
    }
    fromAddress();
    addEventListener('hashchange', fromAddress);

    // Your notes on the verse: saved as you type (400 ms after the last key) to the notes folder through the app
    // (NotesController), which keeps them in OneDrive. A save that fails is tried again on the next change, and
    // when the page is left. Notes the browser kept before (localStorage) are moved into the folder once.
    var notes = document.querySelector('[data-notes]');
    if (notes) {
        var saved = document.querySelector('[data-notes-saved]'), timer, pending = false, typed = false;
        var place = saved.textContent.replace(/^Kept in /, '');
        function status(text, bad) {
            saved.textContent = text;
            saved.classList.toggle('error', !!bad);
        }
        function save(leaving) {
            clearTimeout(timer);
            if (!pending) return;
            pending = false;
            var text = notes.value;
            fetch(notes.dataset.notes, {
                method: 'PUT', body: text, keepalive: !!leaving,
                headers: { 'Content-Type': 'text/plain;charset=UTF-8' }
            }).then(function (r) {
                if (!r.ok) throw new Error(r.status);
                if (!pending) status('Saved in ' + place);
            }).catch(function () {
                pending = true;
                status('Not saved yet: the app isn’t answering. Your text is still here; it will try again.', true);
            });
        }
        notes.addEventListener('input', function () {
            typed = true;
            pending = true;
            clearTimeout(timer);
            timer = setTimeout(save, 400);
        });
        addEventListener('pagehide', function () { save(true); });

        // Moving the notes the browser kept into the folder (once; the browser's copies are removed after).
        try {
            var old = {}, keys = [];
            for (var i = 0; i < localStorage.length; i++) {
                var k = localStorage.key(i);
                if (k && k.indexOf('bibleStudy.notes.') === 0) { old[k] = localStorage.getItem(k); keys.push(k); }
            }
            if (keys.length) {
                fetch('/notes/from-browser', {
                    method: 'POST', body: JSON.stringify(old), headers: { 'Content-Type': 'application/json' }
                }).then(function (r) {
                    if (!r.ok) throw new Error(r.status);
                    return r.json();
                }).then(function (m) {
                    keys.forEach(function (k) { localStorage.removeItem(k); });
                    var n = m.added + m.combined + m.same;
                    status('Moved ' + n + (n === 1 ? ' note' : ' notes') + ' from this browser into ' + place);
                    if (keys.indexOf(notes.dataset.browserKey) >= 0 && !typed) reload();
                }).catch(function () {});
            }
        } catch (x) {}

        function reload() {
            return fetch(notes.dataset.notes).then(function (r) { return r.ok ? r.text() : Promise.reject(); })
                .then(function (text) { if (!typed) { notes.value = text; render(); } });
        }

        // Export downloads every note (a plain link). Import adds a file exported before, or a backup, without
        // losing any note: a different note on the same verse goes below the one already there.
        var file = document.querySelector('[data-notes-file]');
        document.querySelector('[data-notes-import]').addEventListener('click', function () { file.click(); });
        file.addEventListener('change', function () {
            var f = file.files[0];
            if (!f) return;
            save();
            f.text().then(function (text) {
                return fetch('/notes/import', { method: 'POST', body: text, headers: { 'Content-Type': 'application/json' } });
            }).then(function (r) {
                if (!r.ok) throw new Error(r.status);
                return r.json();
            }).then(function (m) {
                status('Imported: ' + m.added + ' added, ' + m.combined + ' added below a note already there, '
                    + m.same + ' already here');
                typed = false;
                reload();
            }).catch(function () {
                status('Couldn’t import that file: it isn’t a notes file from this app.', true);
            }).then(function () { file.value = ''; });
        });
        // Tab types a tab instead of leaving the box. With several lines selected, Tab indents them all and
        // Shift+Tab takes one tab off the start of each (or of the line the cursor is on). Escape, then Tab, leaves
        // the box as usual, for the keyboard.
        var escaped = false;
        function replace(from, to, text, selStart, selEnd) {
            notes.focus();
            notes.setSelectionRange(from, to);
            // execCommand keeps Ctrl+Z working; setRangeText is the fallback.
            if (!document.execCommand || !document.execCommand('insertText', false, text)) {
                notes.setRangeText(text, from, to, 'end');
                notes.dispatchEvent(new Event('input', { bubbles: true }));
            }
            notes.setSelectionRange(selStart, selEnd);
        }
        notes.addEventListener('keydown', function (e) {
            if (e.key === 'Escape') { escaped = true; return; }
            if (e.key !== 'Tab' || e.ctrlKey || e.altKey || e.metaKey) { escaped = false; return; }
            if (escaped) { escaped = false; return; }
            e.preventDefault();
            var v = notes.value, a = notes.selectionStart, b = notes.selectionEnd;
            var multi = v.slice(a, b).indexOf('\n') >= 0;
            if (!e.shiftKey && !multi) {
                replace(a, b, '\t', a + 1, a + 1);
                return;
            }
            var start = v.lastIndexOf('\n', a - 1) + 1;
            var end = b > a && v[b - 1] === '\n' ? b - 1 : b;
            var lines = v.slice(start, end).split('\n');
            var first = 0, removed = 0;
            lines = lines.map(function (line, i) {
                if (!e.shiftKey) { if (i === 0) first = 1; removed -= 1; return '\t' + line; }
                if (line[0] !== '\t') return line;
                if (i === 0) first = -1;
                removed += 1;
                return line.slice(1);
            });
            if (!removed) return;
            var text = lines.join('\n');
            if (multi) replace(start, end, text, start, start + text.length);
            else replace(start, end, text, Math.max(start, a + first), Math.max(start, b + first));
        });

        // Shown or written. Outside the box the note is shown formatted, with its links (.notes.reading; the box
        // stays in the Tab order, out of sight). Clicking the note (not a link), or tabbing into the box, opens the
        // text with the cursor at the end of the line clicked; leaving the box saves the text and shows it
        // formatted again, drawn by the app (NotesPageController, notes :: view), with the notes linked to it.
        var aside = notes.closest('.notes'), shownText = notes.value;
        function fit() {
            notes.style.height = 'auto';
            notes.style.height = notes.scrollHeight + 'px';
        }
        function render() {
            var text = notes.value;
            if (text === shownText) {
                if (document.activeElement !== notes) aside.classList.add('reading');
                return;
            }
            fetch(notes.dataset.notes + '/view', {
                method: 'POST', body: text, headers: { 'Content-Type': 'text/plain;charset=UTF-8' }
            }).then(function (r) { return r.ok ? r.text() : Promise.reject(); }).then(function (html) {
                shownText = text;
                var made = document.createElement('div');
                made.innerHTML = html;   // drawn by the app, every bit of the note's text escaped
                aside.querySelector('[data-notes-shown]').replaceWith(made.firstElementChild);
                if (document.activeElement !== notes) aside.classList.add('reading');
            }).catch(function () {});   // the app isn't answering: the text stays open
        }
        function open() { aside.classList.remove('reading'); fit(); }
        notes.addEventListener('focus', open);
        notes.addEventListener('blur', function () { save(); render(); });
        notes.addEventListener('input', fit);
        aside.addEventListener('click', function (e) {
            if (!aside.classList.contains('reading') || !e.target.closest('[data-notes-view]') || e.target.closest('a')) return;
            if (String(getSelection()).length) return;   // selecting words to copy them
            var line = e.target.closest('[data-end]'), at = line ? +line.dataset.end : notes.value.length;
            open();
            notes.focus();
            notes.setSelectionRange(at, at);
        });

        // Formatting: the buttons over the note, and Ctrl+B / Ctrl+I, put marks in the text: **bold**, *italics*,
        // "• " in front of a list item and "> " in front of a quote. Pressed again, they take the marks away.
        function wrap(mark) {
            var v = notes.value, a = notes.selectionStart, b = notes.selectionEnd, n = mark.length;
            while (a < b && /\s/.test(v[a])) a++;   // a double-click also takes the space after a word
            while (b > a && /\s/.test(v[b - 1])) b--;
            var before = 0, after = 0;
            while (v[a - 1 - before] === '*') before++;
            while (v[b + after] === '*') after++;
            var on = n === 2 ? before >= 2 && after >= 2 && before < 4 : before % 2 === 1 && after % 2 === 1;
            if (on && a < b) replace(a - n, b + n, v.slice(a, b), a - n, b - n);
            else replace(a, b, mark + v.slice(a, b) + mark, a + n, b + n);
        }
        var PREFIX = { list: { add: '• ', re: /^[•\-*][\t ]/ }, quote: { add: '> ', re: /^>[\t ]?/ } };
        function prefix(kind) {
            var p = PREFIX[kind], other = PREFIX[kind === 'list' ? 'quote' : 'list'];
            var v = notes.value, a = notes.selectionStart, b = notes.selectionEnd;
            var start = v.lastIndexOf('\n', a - 1) + 1;
            var end = v.indexOf('\n', b > a && v[b - 1] === '\n' ? b - 1 : b);
            if (end < 0) end = v.length;
            var lines = v.slice(start, end).split('\n');
            function split(l) { var indent = /^[\t ]*/.exec(l)[0]; return [indent, l.slice(indent.length)]; }
            var all = lines.some(function (l) { return l.trim(); })
                && lines.every(function (l) { var r = split(l)[1]; return !r.trim() || p.re.test(r); });
            var shift = 0;
            var text = lines.map(function (l, i) {
                var x = split(l), rest = x[1], was = rest.length;
                if (all) rest = rest.replace(p.re, '');
                else if (rest.trim() || lines.length === 1) rest = p.add + rest.replace(other.re, '').replace(p.re, '');
                if (i === 0) shift = rest.length - was;
                return x[0] + rest;
            }).join('\n');
            if (lines.length > 1) replace(start, end, text, start, start + text.length);
            else replace(start, end, text, Math.max(start, a + shift), Math.max(start, b + shift));
        }
        function format(kind) {
            if (kind === 'bold') wrap('**');
            else if (kind === 'italic') wrap('*');
            else prefix(kind);
        }
        aside.querySelectorAll('[data-fmt]').forEach(function (btn) {
            btn.addEventListener('mousedown', function (e) { e.preventDefault(); });   // the box keeps the cursor
            btn.addEventListener('click', function () {
                var kind = btn.dataset.fmt;
                if (document.activeElement !== notes) {   // from the shown note: add at the end
                    var n = notes.value.length;
                    open();
                    notes.focus();
                    notes.setSelectionRange(n, n);
                    if ((kind === 'list' || kind === 'quote') && n && notes.value[n - 1] !== '\n') replace(n, n, '\n', n + 1, n + 1);
                }
                format(kind);
            });
        });
        notes.addEventListener('keydown', function (e) {
            if (!(e.ctrlKey || e.metaKey) || e.altKey || e.shiftKey) return;
            var k = e.key.toLowerCase();
            if (k === 'b' || k === 'i') {
                e.preventDefault();
                format(k === 'b' ? 'bold' : 'italic');
            }
        });

        // Focus on my notes: hides the interlinear and the note on the word, so the verse and your notes share the
        // page. It stays on (for every verse) until it is pressed again; fragments.html sets it before the page draws.
        var focusButton = document.querySelector('[data-notes-focus]'), FOCUS = 'bibleStudy.notesFocus';
        function setFocus(on, keep) {
            document.documentElement.classList.toggle('notes-focus', on);
            focusButton.setAttribute('aria-pressed', String(on));
            if (!keep) return;
            try { if (on) localStorage.setItem(FOCUS, 'on'); else localStorage.removeItem(FOCUS); } catch (x) {}
        }
        setFocus(document.documentElement.classList.contains('notes-focus'));
        focusButton.addEventListener('click', function () { setFocus(focusButton.getAttribute('aria-pressed') !== 'true', true); });
    }
    // The widths of the columns. Dragging a line between them (or focusing it and pressing ← →) moves width from
    // one column to its neighbour: the verse takes whatever the note and your notes leave. The widths are kept for
    // this tab while you stay on this verse (selecting other words, reloading, switching Hebrew / LXX), and are
    // dropped when you open another verse, so coming back shows the usual widths. A double-click puts them back.
    var page = document.querySelector('main[data-verse]');
    if (page) {
        var COLS = 'bibleStudy.verseColumns', MIN = { note: 240, notes: 220, side: 260, text: 360 };
        var wide = matchMedia('(min-width: 1660px)');
        function width(name) {
            var el = { text: '.text', note: '.note-word', notes: '.notes', side: '.side' }[name];
            return page.querySelector(el).getBoundingClientRect().width;
        }
        function set(widths, keep) {
            ['note', 'notes', 'side'].forEach(function (k) {
                if (widths && widths[k]) page.style.setProperty('--w-' + k, Math.round(widths[k]) + 'px');
                else page.style.removeProperty('--w-' + k);
            });
            if (!keep) return;
            try {
                var now = {};
                ['note', 'notes', 'side'].forEach(function (k) {
                    var v = page.style.getPropertyValue('--w-' + k);
                    if (v) now[k] = parseFloat(v);
                });
                sessionStorage.setItem(COLS, JSON.stringify({ verse: page.dataset.verse, widths: now }));
            } catch (x) {}
        }
        function restore() {
            var saved = null;
            try { saved = JSON.parse(sessionStorage.getItem(COLS)); } catch (x) {}
            if (saved && saved.verse === page.dataset.verse) { set(saved.widths); return; }
            set(null);
            try { sessionStorage.removeItem(COLS); } catch (x) {}
        }
        restore();
        addEventListener('pageshow', function (e) { if (e.persisted) restore(); });

        // Move the line by dx pixels (to the right is positive), from the widths at the start.
        function move(handle, start, dx) {
            var widths = {};
            ['note', 'notes', 'side'].forEach(function (k) {
                var v = page.style.getPropertyValue('--w-' + k);
                if (v) widths[k] = parseFloat(v);
            });
            if (handle === 'note') {   // between the note on the word and your notes
                var both = start.note + start.notes;
                widths.note = Math.max(MIN.note, Math.min(both - MIN.notes, start.note + dx));
                widths.notes = both - widths.note;
            } else {                   // between the verse and the column(s) beside it
                var k = wide.matches ? 'note' : 'side';
                widths[k] = Math.max(MIN[k], Math.min(start[k] + start.text - MIN.text, start[k] - dx));
            }
            set(widths, true);
        }
        function startWidths() {
            return { text: width('text'), note: width('note'), notes: width('notes'), side: width('side') };
        }
        page.querySelectorAll('[data-col-handle]').forEach(function (h) {
            var name = h.getAttribute('data-col-handle'), x0, start;
            h.addEventListener('pointerdown', function (e) {
                if (e.button !== 0) return;
                x0 = e.clientX;
                start = startWidths();
                h.setPointerCapture(e.pointerId);
                h.classList.add('dragging');
                document.body.classList.add('resizing-columns');
                e.preventDefault();
            });
            h.addEventListener('pointermove', function (e) {
                if (start) move(name, start, e.clientX - x0);
            });
            function stop() {
                start = null;
                h.classList.remove('dragging');
                document.body.classList.remove('resizing-columns');
            }
            h.addEventListener('pointerup', stop);
            h.addEventListener('pointercancel', stop);
            h.addEventListener('keydown', function (e) {
                if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight') return;
                move(name, startWidths(), (e.key === 'ArrowRight' ? 1 : -1) * (e.shiftKey ? 64 : 16));
                e.preventDefault();
            });
            h.addEventListener('dblclick', function () {
                set(null);
                try { sessionStorage.removeItem(COLS); } catch (x) {}
            });
        });
    }

    // Picking words on the reading line for the word search. With "Search Multiple Words" on (the class
    // picking-words on <body>), clicking a word ticks its hidden box instead of showing its note. Ticking a number ticks the same number elsewhere on the page (or inside
    // its [data-pick-scope]), and the bar at the foot of the window lists the picked numbers.
    function setMode(button, on) {
        var scope = button.closest('[data-pick-scope]') || document.body;
        scope.classList.toggle('picking-words', on);
        button.setAttribute('aria-checked', String(on));
    }
    addEventListener('click', function (e) {
        var button = e.target.closest && e.target.closest('[data-pick-mode]');
        if (button) setMode(button, button.getAttribute('aria-checked') !== 'true');
    });
    document.addEventListener('click', function (e) {
        var word = e.target.closest && e.target.closest('.picking-words .rl-word');
        if (!word) return;
        e.preventDefault();
        e.stopPropagation();
        var box = word.querySelector('.rl-check');
        if (!box) return;
        box.checked = !box.checked;
        box.dispatchEvent(new Event('change', { bubbles: true }));
    }, true);
    function updatePick() {
        var form = document.querySelector('[data-word-pick]');
        if (!form) return;
        var list = [];
        document.querySelectorAll('.rl-check:checked').forEach(function (c) {
            if (list.indexOf(c.value) < 0) list.push(c.value);
        });
        form.hidden = list.length === 0;
        form.elements.q.value = list.join(' ');
        form.querySelector('[data-wp-count]').textContent = list.length + (list.length === 1 ? ' word' : ' words');
        form.querySelector('[data-wp-list]').textContent = list.join(' · ');
        document.body.classList.toggle('picking', list.length > 0);
        // Coming back to the page with words still picked: keep picking.
        if (list.length) {
            var mode = document.querySelector('[data-pick-mode]');
            if (mode) setMode(mode, true);
        }
    }
    addEventListener('change', function (e) {
        var box = e.target;
        if (!box.classList || !box.classList.contains('rl-check')) return;
        var scope = box.closest('[data-pick-scope]') || document;
        scope.querySelectorAll('.rl-check').forEach(function (c) { if (c.value === box.value) c.checked = box.checked; });
        updatePick();
    });
    addEventListener('click', function (e) {
        if (!e.target.closest || !e.target.closest('[data-wp-clear]')) return;
        document.querySelectorAll('.rl-check:checked').forEach(function (c) { c.checked = false; });
        updatePick();
    });
    addEventListener('pageshow', updatePick);
    addEventListener('mouseover', function (e) { ring(e, true); });
    addEventListener('mouseout', function (e) { ring(e, false); });
})();
