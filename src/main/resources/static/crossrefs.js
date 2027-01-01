// Your cross-references on the chapter page and on a verse page (chapter.html's "verses", CrossRefController).
//  - A small letter after a word opens, under the verse, the verses it points to (one per verse at a time).
//  - "Add Cross-References" turns every word into a button; clicking one opens a box under its verse with the
//    verses it already points to (× takes one away) and a field to type another. The × in its corner, Escape, or a
//    click outside it closes it. Each change is saved at once, and
//    the server sends the verse list back drawn again, which replaces the old one here.
//  - Ctrl+right-click on a word opens that box too, with the switch off (user's request, 2026-12-12).
//  - Notes on words (user's picks, 2026-12-12): in your note on the verse, “world” 2{ … } makes what is inside the
//    braces a note on that word (WordNotes), shown as a small number after the word. Ctrl+click on a word writes its
//    “word”{ } in the note (with the number that tells it from the same word elsewhere in the verse) and puts the
//    cursor inside, or goes inside it if it is there; on another verse it opens that verse's page to do it
//    (?note=first-last).
//  - Edit in a fold-out (the user's pick of five, 2026-12-12: "An Edit switch"): a × on each verse takes it away (
//    no Undo line since the user's request, 2026-12-12), and the verses a word points to can be put in a new order: drag the ⠿ grip, or press ↑ ↓ on it. On the list
//    at a verse's end ("pointed to by"), × takes the cross-reference away at the verse it was added on.
//  - A verse as a whole (the user's pick, "A side column", 2026-12-12): on the chapter page, beside each verse, its
//    own cross-references (stored on word -1) and your note on it (without its notes on words). The → before them
//    edits them (user's request, 2026-12-12): one to a line, a click strikes one out (Done, the → again, removes the
//    struck ones), the ⠿ grip moves them, and a field under them adds one. Ctrl+right-click on a verse's number starts
//    the same, also for a verse with none yet. On a verse page (the user's pick, "A mark at the verse's end",
//    2026-12-12) the same cross-references unfold from a → at each verse's end, a fold-out like a word's (word -1);
//    Ctrl+right-click on a verse's number opens it in Edit there.
//  - Pointing to one word (the user's pick of five, "A card under the field", 2026-12-30): in every field where a
//    verse is typed, the verse pops up on a card under it. A click on a word (or ↓, the arrow keys and Enter) points
//    to that word; Enter in the field, or "The whole verse", to the verse. "Change the word" in a fold-out's Edit
//    opens the same card. The cross-reference then shows at that word in the other verse too.
(() => {
    'use strict';
    if (!document.querySelector('[data-xr-list]')) return;
    const list = () => document.querySelector('[data-xr-list]');
    // form: {v, w}; editing: the fold-outs in Edit ("16:3", "16:end"); after: what to do once the list is drawn again
    // sideEditing: the verses whose side column is in Edit; struck: by verse, the cross-references struck out there
    const st = {form: null, editing: new Set(), after: null, sideEditing: new Set(), struck: {}};

    function el(tag, props, ...kids) {
        const e = document.createElement(tag);
        for (const [k, v] of Object.entries(props || {})) {
            if (v == null || v === false) continue;
            if (k === 'class') e.className = v;
            else if (k === 'text') e.textContent = v;
            else if (k.startsWith('on')) e.addEventListener(k.slice(2), v);
            else e.setAttribute(k, v === true ? '' : String(v));
        }
        for (const c of kids.flat()) if (c != null && c !== false) e.append(c);
        return e;
    }
    const quote = w => '“' + w + '”';
    // what opens a fold-out: a word's letter or number, and "Notes" beside a verse
    const MARKS = '.vt .xr-mark, .vt .wn-mark';
    const row = v => list().querySelector('li[data-v="' + v + '"]');

    // ---------------------------------------------------------------- the letters and numbers

    // One panel open per verse, a cross-reference's or a word note's
    function toggle(mark) {
        const li = mark.closest('li');
        const open = mark.getAttribute('aria-expanded') !== 'true';
        li.querySelectorAll(MARKS).forEach(m => {
            const on = open && m === mark;
            m.setAttribute('aria-expanded', String(on));
            const panel = document.getElementById(m.getAttribute('aria-controls'));
            if (panel) panel.hidden = !on;
        });
    }

    // ---------------------------------------------------------------- adding

    // (Ctrl+right-click on a word opens its box; the "Add Cross-References" switch, which made the words buttons, was
    // taken off at the user's request, 2026-12-12)

    function closeForm() {
        list().querySelector('.xr-add')?.remove();
        const had = st.form;
        st.form = null;
        return had;
    }

    function openForm(v, w, focus = true) {
        list().querySelector('.xr-add')?.remove();
        const li = row(v);
        const word = li?.querySelector('.vt [data-w="' + w + '"]');
        if (!word) { st.form = null; return; }
        st.form = {v, w};
        const panel = li.querySelector('.xr-panel[data-w="' + w + '"]');
        const refs = panel ? own(panel).map(p => ({ref: p.dataset.ref, label: p.dataset.label})) : [];
        const input = el('input', {type: 'text', class: 'xr-input', placeholder: 'A verse, such as Romans 5:8',
            'aria-label': 'A verse for ' + quote(word.textContent) + ' to point to', autocomplete: 'off'});
        const err = el('p', {class: 'xr-err', role: 'status'});
        const sug = suggestions(input);
        const add = (ref, target, at) => send('PUT', v, '', {word: +w, ref, targetWord: target}, at);
        const pop = popup(input, {v, w, err, add});
        const form = el('form', {class: 'xr-add', onsubmit: e => {
                e.preventDefault();
                if (input.value.trim()) add(input.value.trim(), null, pop.err());
            }},
            el('div', {class: 'xr-add-head'}, 'Cross-references for ', el('b', {text: quote(word.textContent)})),
            el('button', {type: 'button', class: 'xr-close', text: '×', title: 'Close', 'aria-label': 'Close', onclick: done}),
            refs.length ? el('div', {class: 'xr-chips'}, refs.map(r => el('span', {class: 'xr-chip'},
                el('span', {text: r.label}),
                el('button', {type: 'button', class: 'xr-x', 'aria-label': 'Take away ' + r.label, text: '×',
                    onclick: () => send('DELETE', v, '?word=' + w + '&ref=' + encodeURIComponent(r.ref), null, err)})))) : null,
            el('div', {class: 'xr-add-row'}, el('span', {class: 'xr-field'}, input, sug),
                el('button', {type: 'submit', class: 'nb', text: 'Add'})),
            err);
        form.addEventListener('keydown', e => { if (e.key === 'Escape') { e.preventDefault(); done(); } });
        li.querySelector('.verse-text').append(form);
        if (focus) input.focus();
    }

    // Under the field, while a book's name is still being typed, the books it could be ("Psa": Psalms), from the
    // app (Books.suggest). ↑ ↓ choose one, Enter or a click puts it in the field, Escape closes the list.
    let lists = 0; // each field's list has its own id (the box and a fold-out's field may be open at once)
    function suggestions(input) {
        const id = 'xr-sug' + (++lists);
        const box = el('ul', {class: 'xr-sug', role: 'listbox', id, 'aria-label': 'Books', hidden: true});
        Object.entries({role: 'combobox', 'aria-autocomplete': 'list', 'aria-expanded': 'false', 'aria-controls': id})
            .forEach(([k, v]) => input.setAttribute(k, v));
        let active = -1, asked = 0;
        const options = () => [...box.children];
        function show(names) {
            box.replaceChildren(...names.map((n, i) => el('li', {role: 'option', id: id + '-' + i, 'aria-selected': 'false', text: n})));
            setActive(-1);
            box.hidden = !names.length;
            input.setAttribute('aria-expanded', String(names.length > 0));
        }
        function setActive(i) {
            active = i;
            options().forEach((o, j) => o.setAttribute('aria-selected', String(j === i)));
            if (i >= 0) input.setAttribute('aria-activedescendant', id + '-' + i);
            else input.removeAttribute('aria-activedescendant');
        }
        function pick(option) {
            input.value = option.textContent + ' ';
            show([]);
            input.focus();
        }
        input.addEventListener('input', async () => {
            const q = input.value, n = ++asked;
            if (!/^\s*([1-3]\s*)?\p{L}[\p{L} .]*$/u.test(q)) { show([]); return; }
            let names = [];
            try {
                const res = await fetch('/cross-refs/books?q=' + encodeURIComponent(q));
                if (res.ok) names = await res.json();
            } catch (e) { /* no suggestions, the field still works */ }
            if (n !== asked) return; // a later key was pressed meanwhile
            // the whole name typed already: nothing more to suggest
            show(names.length === 1 && names[0].toLowerCase() === q.trim().toLowerCase() ? [] : names);
        });
        input.addEventListener('keydown', e => {
            if (box.hidden) return;
            const count = options().length;
            if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
                e.preventDefault();
                setActive(e.key === 'ArrowDown' ? (active + 1) % count : (active <= 0 ? count : active) - 1);
            } else if (e.key === 'Enter' && active >= 0) {
                e.preventDefault();
                pick(options()[active]);
            } else if (e.key === 'Escape') {
                e.preventDefault();
                e.stopPropagation(); // closes the list, not the box
                show([]);
            }
        });
        box.addEventListener('mousedown', e => e.preventDefault()); // the focus stays in the field
        box.addEventListener('click', e => { const o = e.target.closest('li'); if (o) pick(o); });
        input.addEventListener('blur', () => show([]));
        return box;
    }

    // ---------------------------------------------------------------- the card with the verse typed

    const single = ref => /^\S+ \d+:\d+(?: @|$)/.test(ref);
    const found = new Map(); // each verse is looked up once
    function lookup(text) {
        const q = text.trim();
        if (!found.has(q)) {
            found.set(q, fetch('/cross-refs/verse?q=' + encodeURIComponent(q))
                .then(r => { if (!r.ok) throw new Error(); return r.json(); })
                .catch(() => { found.delete(q); return {error: 'Could not look that up: the app is not answering.'}; }));
        }
        return found.get(q);
    }

    // Why word i of a verse can't be pointed to from word w of verse v: it is that word, or it is there already
    // (but: the one being changed, left out)
    function blocked(verse, i, v, w, but) {
        if (+w === i && verse.ref === list().dataset.xr.split('/').slice(-2).join(' ') + ':' + v) return 'the word itself';
        const panel = row(v)?.querySelector('.xr-panel[data-w="' + w + '"]');
        const refs = panel ? own(panel).map(p => p.dataset.ref)
            : [...row(v)?.querySelectorAll('.va-links a') || []].map(a => a.dataset.ref);
        return refs.some(r => r !== but && r.startsWith(verse.ref + ' @' + i + ' ')) ? 'already there' : null;
    }

    // A verse on a card. o: {chosen: the word pointed to now, blocked(i), pick(i or null, err), close(), up(): out of the
    // top line with ↑, typing: under a field}
    function card(verse, o) {
        const can = verse.kind === 'verse' && verse.words.some(k => k.word);
        const err = el('p', {class: 'xr-err', role: 'status'});
        const text = el('p', {class: 'xr-card-text'});
        const all = () => [...text.querySelectorAll('.xr-w:not(:disabled)')];
        if (can) {
            text.setAttribute('role', 'group');
            text.setAttribute('aria-label', 'The words of ' + verse.label + ': arrow keys to move, Enter to choose');
            verse.words.forEach((k, i) => {
                if (!k.word) { text.append(k.pre + k.space); return; }
                const no = o.blocked(i);
                const b = el('button', {type: 'button', class: 'xr-w', 'data-i': i, tabindex: -1, text: k.word, disabled: !!no, 'aria-label': no && k.word + ', ' + no,
                    'aria-pressed': String(i === o.chosen), onclick: () => o.pick(i, err),
                    onfocus: () => all().forEach(x => { x.tabIndex = x === b ? 0 : -1; })});
                text.append(el('span', {class: 'xr-wm'}, k.pre, b, k.post), k.space);
            });
            // one Tab stop: the arrow keys move over the words
            const first = all().find(b => +b.dataset.i === o.chosen) || all()[0];
            if (first) first.tabIndex = 0;
        } else {
            text.append(verse.words.map(k => k.pre + k.word + k.post + k.space).join('') || '(no words in this translation)');
        }
        const box = el('div', {class: 'xr-card', role: 'group', 'aria-label': verse.label},
            el('div', {class: 'xr-card-head'}, el('b', {text: verse.label}), el('span', {text: can ? 'Click the word to point to'
                : verse.kind === 'verse' ? 'No words to pick here' : verse.kind === 'chapter' ? 'A chapter is pointed to as a whole' : 'These verses are pointed to as a whole'})),
            text,
            el('div', {class: 'xr-card-foot'}, el('button', {type: 'button', class: 'nb', text: can ? 'The whole verse' : 'Add it', onclick: () => o.pick(null, err)}),
                el('span', {text: !can ? 'or press Enter' : o.typing ? '↓ goes to the words · Enter takes the whole verse' : '← → move over the words · Esc closes'})),
            err);
        box.err = err;
        box.start = can ? () => all().find(b => b.tabIndex === 0)?.focus() : null;
        box.addEventListener('keydown', e => {
            if (e.key === 'Escape') { e.preventDefault(); e.stopPropagation(); o.close(); return; }
            const words = all(), at = words.indexOf(e.target);
            if (at < 0 || !/^(Arrow|Home$|End$)/.test(e.key)) return;
            e.preventDefault();
            e.stopPropagation(); // on a verse page ← → also move over the original's words (grammar.js)
            const place = b => b.getBoundingClientRect(), mid = b => (place(b).left + place(b).right) / 2;
            let to;
            if (e.key === 'ArrowRight') to = words[at + 1];
            else if (e.key === 'ArrowLeft') to = words[at - 1];
            else if (e.key === 'Home') to = words[0];
            else if (e.key === 'End') to = words[words.length - 1];
            else {
                // the word most nearly above or below, on the next line
                const down = e.key === 'ArrowDown', here = place(e.target).top;
                const beyond = words.filter(b => down ? place(b).top > here + 8 : place(b).top < here - 8);
                if (beyond.length) {
                    const line = place(down ? beyond[0] : beyond[beyond.length - 1]).top;
                    to = beyond.filter(b => Math.abs(place(b).top - line) < 8)
                        .reduce((a, b) => Math.abs(mid(b) - mid(e.target)) < Math.abs(mid(a) - mid(e.target)) ? b : a);
                } else if (!down) o.up?.();
            }
            to?.focus();
        });
        return box;
    }
    // Scrolls just enough to show a card that opened
    const show = e => requestAnimationFrame(() => { if (e.isConnected) e.scrollIntoView({block: 'nearest'}); });

    // The card under a field where a verse is typed. o: {v, w: the word (or -1, the verse) it is for, err: the field's
    // own line for what is wrong, add(ref, word or null, err)}. Gives back err(): where to say what is wrong now.
    // Call it after suggestions(input), whose keys go first.
    function popup(input, o) {
        let box = null, asked = 0, timer;
        const say = el('p', {class: 'visually-hidden', role: 'status'});
        const open = () => box?.isConnected;
        const clear = () => { box?.remove(); box = null; };
        const close = () => { clear(); input.focus(); };
        function look(wait) {
            const n = ++asked, text = input.value;
            clearTimeout(timer);
            o.err.textContent = '';
            if (!/\p{L}.*\d/u.test(text)) { clear(); return; }
            timer = setTimeout(async () => {
                const verse = await lookup(text);
                if (n !== asked || !input.isConnected) return;
                clear();
                if (verse.error != null) { o.err.textContent = verse.error; return; }
                box = card(verse, {typing: true, blocked: i => blocked(verse, i, o.v, o.w), up: () => input.focus(), close,
                    pick: (i, err) => o.add(verse.label, i, err)});
                input.after(box);
                // Enter was quicker than the card: what it was told moves where it can be read
                box.err.textContent = o.err.textContent;
                o.err.textContent = '';
                if (!say.isConnected) input.after(say);
                say.textContent = verse.label + (box.start ? ' is shown. Down arrow to pick a word, Enter for the whole verse.' : ' is shown. Enter adds it.');
                show(box);
            }, wait);
        }
        input.addEventListener('input', () => look(150));
        // put away by Escape or a press elsewhere: a click in the field, or ↓, shows it again
        input.addEventListener('click', () => { if (!open() && input.value.trim()) look(0); });
        input.addEventListener('keydown', e => {
            if (e.defaultPrevented) return; // the list of books had it
            if (e.key === 'Escape' && open()) { e.preventDefault(); e.stopPropagation(); close(); }
            else if (e.key === 'ArrowDown' && open() && box.start) { e.preventDefault(); box.start(); }
            else if (e.key === 'ArrowDown' && !open() && input.value.trim()) { e.preventDefault(); look(0); }
        });
        return {err: () => open() ? box.err : o.err};
    }
    // A press outside a card closes it (a press on Add goes through)
    document.addEventListener('mousedown', e => {
        document.querySelectorAll('.xr-card').forEach(c => {
            if (!c.contains(e.target) && !c.closest('.xr-field')?.contains(e.target)) c.remove();
        });
    });

    // "Change the word" on a line of a fold-out in Edit: the card on that line
    async function changeWord(panel, p, err) {
        const v = panel.closest('li').dataset.v, w = panel.dataset.w, k = key(panel), ref = p.dataset.ref;
        const btn = p.querySelector('.xr-change'), m = / @(\d+) /.exec(ref), place = own(panel).indexOf(p);
        const verse = await lookup(ref.replace(/ @.*$/, ''));
        if (!p.isConnected) return;
        if (verse.error != null) { err.textContent = verse.error || 'Could not look that up.'; return; }
        panel.querySelectorAll('.xr-card').forEach(c => c.remove());
        const box = card(verse, {chosen: m ? +m[1] : null, blocked: i => blocked(verse, i, v, w, ref),
            close: () => { box.remove(); btn.focus(); },
            pick: (i, at) => {
                st.after = () => { const now = panelOf(k); if (now) own(now)[place]?.querySelector('.xr-change')?.focus(); };
                request('PUT', address(v, '/word'), {word: +w, ref, targetWord: i}, at);
            }});
        p.append(box);
        show(box);
        if (box.start) box.start(); else box.querySelector('button').focus();
    }

    // Closing the box puts the focus back on its word
    function done() {
        const had = closeForm();
        if (had) row(had.v)?.querySelector('.vt [data-w="' + had.w + '"]')?.focus();
    }

    // The address of a change: to a verse of this chapter (v, and a path after it), or to another verse ({at: "Rom/5/8"},
    // when a cross-reference is taken away from the verse it points to; this chapter's list comes back). On a verse
    // page, the server sends back only the verses it shows (around).
    function address(v, path, params) {
        const q = new URLSearchParams(params || {});
        const around = list().dataset.around;
        if (around) q.set('around', around);
        let base = list().dataset.xr + '/' + v;
        if (typeof v === 'object') {
            base = list().dataset.xr.replace(/[^/]+\/[^/]+$/, '') + v.at;
            q.set('in', list().dataset.xr.split('/').slice(-2).join('/'));
        }
        return base + (path || '') + (String(q) ? '?' + q : '');
    }

    // Saves a change, then draws the list again, keeping what was open
    async function send(method, v, query, body, err) {
        const params = Object.fromEntries(new URLSearchParams(query.replace(/^\?/, '')));
        return request(method, address(v, '', params), body, err);
    }

    async function request(method, url, body, err) {
        err.textContent = '';
        let res;
        try {
            res = await fetch(url, {method,
                headers: body ? {'Content-Type': 'application/json'} : {},
                body: body ? JSON.stringify(body) : undefined});
        } catch (e) {
            err.textContent = 'Could not save: the app is not answering.';
            return;
        }
        const html = await res.text();
        const doc = new DOMParser().parseFromString(html, 'text/html');
        if (!res.ok) {
            err.textContent = doc.body.textContent.trim() || 'Could not save that.';
            return;
        }
        const fresh = doc.querySelector('[data-xr-list]');
        if (!fresh) { err.textContent = 'Could not save that.'; return; }
        redraw(fresh, true);
    }

    // Puts a newly drawn verse list in place of the old one, unfolding again what was open (and the word just changed)
    function redraw(fresh, focus) {
        // a cross-reference's fold-out by its verse and word (its letter may change), a word note's by its id
        const open = [...list().querySelectorAll('.xr-panel:not([hidden])')].map(p => p.dataset.w ? key(p) : p.id);
        const form = st.form, typed = list().querySelector('.xr-input')?.value;
        list().replaceWith(document.adoptNode(fresh));
        const reopen = id => {
            const panel = id && id.includes(':') ? panelOf(id) : null;
            const mark = id && list().querySelector('[aria-controls="' + (panel ? panel.id : id) + '"]');
            if (mark && mark.getAttribute('aria-expanded') !== 'true') toggle(mark);
        };
        open.forEach(reopen);
        for (const k of [...st.editing]) {
            const panel = panelOf(k);
            if (panel && !panel.hidden) edit(panel, true); else st.editing.delete(k);
        }
        for (const v of [...st.sideEditing]) {
            const li = row(v);
            if (li?.querySelector('.va-side')) sideEdit(li, true); else st.sideEditing.delete(v);
        }
        const after = st.after;
        st.after = null;
        if (after) after();
        if (form) {
            reopen(row(form.v)?.querySelector('.xr-panel[data-w="' + form.w + '"]')?.id);
            openForm(form.v, form.w, focus);
            if (!focus && typed) list().querySelector('.xr-input').value = typed;
        }
    }

    // After your note on the verse is saved (grammar.js), its notes on words may have changed
    document.addEventListener('notes-saved', async () => {
        const around = list().dataset.around;
        try {
            const res = await fetch(list().dataset.xr + (around ? '?around=' + around : ''));
            if (!res.ok) return;
            const fresh = new DOMParser().parseFromString(await res.text(), 'text/html').querySelector('[data-xr-list]');
            if (fresh) redraw(fresh, false);
        } catch (e) { /* the numbers catch up on the next save */ }
    });

    // ---------------------------------------------------------------- editing a fold-out

    const key = panel => panel.closest('li').dataset.v + ':' + panel.dataset.w;
    const panelOf = k => { const [v, w] = k.split(':'); return row(v)?.querySelector('.xr-panel[data-w="' + w + '"]'); };
    const lines = panel => [...panel.querySelectorAll(':scope > p[data-ref]')];
    // a word's own, without the verses pointing to it, which its fold-out lists after them
    const own = panel => lines(panel).filter(p => p.dataset.back == null);

    // Edit on or off: a × on every verse, (for a word's verses, two or more) the grip that moves them, and (for a word)
    // a field to add another verse
    function edit(panel, on) {
        const btn = panel.querySelector('.xr-edit');
        if (btn) {
            btn.setAttribute('aria-pressed', String(on));
            btn.textContent = on ? 'Done' : 'Edit';
        } else on = false; // nothing left to edit
        panel.classList.toggle('xr-editing', on);
        panel.querySelectorAll('.xr-grip, .xr-x, .xr-strike, .xr-change, .xr-card, .xr-more, .xr-err').forEach(e => e.remove());
        panel.querySelectorAll(':scope > p[data-ref] > a[hidden]').forEach(a => { a.hidden = false; });
        if (on) st.editing.add(key(panel)); else st.editing.delete(key(panel));
        // a verse's own fold-out with nothing in it (opened by Ctrl+right-click on its number) closes with Done
        if (!on && panel.dataset.w === '-1' && !lines(panel).length) panel.hidden = true;
        if (!on) return;
        const end = panel.dataset.w === 'end', whole = panel.dataset.w === '-1', all = lines(panel);
        const mine = own(panel), err = el('p', {class: 'xr-err', role: 'status'});
        const struck = st.struck[panel.closest('li').dataset.v] || new Set();
        for (const p of all) {
            const label = p.dataset.label, back = p.dataset.back != null;
            if (!back && mine.length > 1) {
                p.prepend(el('button', {type: 'button', class: 'xr-grip', text: '⠿', title: 'Drag to move, or press ↑ ↓',
                    'aria-label': 'Move ' + label + ' (up and down arrow keys)'}));
            }
            if (!back && single(p.dataset.ref)) {
                const at = / @/.test(p.dataset.ref);
                p.append(' ', el('button', {type: 'button', class: 'xr-tbtn xr-change', text: at ? 'Change the word' : 'Pick a word',
                    'aria-label': (at ? 'Change the word of ' : 'Pick a word in ') + label, onclick: () => changeWord(panel, p, err)}));
            }
            // a verse's own: struck out by a click, removed by Done, as in the chapter page's side column (the
            // user's request, 2026-12-12)
            if (whole) {
                const a = p.querySelector('a');
                a.hidden = true;
                a.after(el('button', {type: 'button', class: 'va-strike xr-strike', text: label, title: 'Strike it out (Done removes it)',
                    'aria-label': 'Strike out ' + label, 'aria-pressed': String(struck.has(p.dataset.ref))}));
                continue;
            }
            p.querySelector('a').after(el('button', {type: 'button', class: 'xr-x', text: '×',
                title: back ? 'Remove (at ' + label + ' too)' : 'Remove',
                'aria-label': back ? 'Remove the cross-reference from ' + label : 'Remove ' + label,
                onclick: () => removeLine(panel, p)}));
        }
        if (!end) {
            const v = panel.closest('li').dataset.v, w = panel.dataset.w, k = key(panel);
            const word = panel.querySelector('.xr-panel-head i')?.textContent || '';
            const input = el('input', {type: 'text', class: 'xr-input',
                placeholder: w === '-1' ? 'Add A Cross Reference' : 'Add a verse, such as Romans 5:8',
                'aria-label': (w === '-1' ? 'A verse for verse ' + v : 'Another verse for ' + word) + ' to point to', autocomplete: 'off'});
            const add = (ref, target, at) => {
                st.after = () => panelOf(k)?.querySelector('.xr-more .xr-input')?.focus();
                request('PUT', address(v), {word: +w, ref, targetWord: target}, at);
            };
            const sug = suggestions(input), pop = popup(input, {v, w, err, add});
            panel.append(el('form', {class: 'xr-more', onsubmit: e => {
                e.preventDefault();
                if (input.value.trim()) add(input.value.trim(), null, pop.err());
            }}, el('div', {class: 'xr-add-row'}, el('span', {class: 'xr-field'}, input, sug),
                el('button', {type: 'submit', class: 'nb', text: 'Add'}))));
        }
        panel.append(err);
    }


    // Takes a line's cross-reference away (no "Removed… Undo" line: the user's request, 2026-12-12); the focus goes to
    // the × of the line now in its place, or to Done
    function removeLine(panel, p) {
        const v = panel.closest('li').dataset.v, w = panel.dataset.w, k = key(panel);
        const err = panel.querySelector('.xr-err'), ref = p.dataset.ref;
        const back = p.dataset.back, place = lines(panel).indexOf(p);
        st.after = () => {
            const now = panelOf(k);
            const next = now && (lines(now)[place] || lines(now)[place - 1]);
            (next?.querySelector('.xr-x') || now?.querySelector('.xr-edit') || row(v)?.querySelector('.verse-num'))?.focus();
        };
        if (back) request('DELETE', address({at: back}, '', {word: p.dataset.backW, ref}), null, err);
        else request('DELETE', address(v, '', {word: w, ref}), null, err);
    }

    // Saves a word's verses (or, in the side column, a verse's own) in the order they now stand, then puts the focus
    // back on the grip that moved
    function saveOrder(panel, moved) {
        const ref = moved.dataset.ref;
        if (panel.matches('.va-list')) {
            const v = panel.closest('li[data-v]').dataset.v;
            st.after = () => row(v)?.querySelector('.va-list li[data-ref="' + CSS.escape(ref) + '"] .xr-grip')?.focus();
            request('PUT', address(v, '/order'), {word: -1, refs: linesIn(panel).map(p => p.dataset.ref)},
                panel.parentElement.querySelector('.xr-err'));
            return;
        }
        const v = panel.closest('li').dataset.v, k = key(panel);
        st.after = () => panelOf(k)?.querySelector('p[data-ref="' + CSS.escape(ref) + '"] .xr-grip')?.focus();
        request('PUT', address(v, '/order'), {word: +panel.dataset.w, refs: own(panel).map(p => p.dataset.ref)},
            panel.querySelector('.xr-err'));
    }
    // a grip's list (a fold-out, or the side column's list in Edit) and its lines
    const boxOf = grip => grip.closest('.va-list') || grip.closest('.xr-panel');
    const lineOf = grip => grip.closest('.va-list > li') || grip.closest('p');
    const linesIn = box => box.matches('.va-list') ? [...box.children] : own(box);

    // The grip: ↑ ↓ move a verse one place; dragging moves it where it is let go
    document.addEventListener('keydown', e => {
        const grip = e.target.closest?.('.xr-grip');
        if (!grip || (e.key !== 'ArrowUp' && e.key !== 'ArrowDown')) return;
        e.preventDefault();
        const p = lineOf(grip), panel = boxOf(grip), all = linesIn(panel), i = all.indexOf(p);
        const j = i + (e.key === 'ArrowUp' ? -1 : 1);
        if (j < 0 || j >= all.length) return;
        if (j < i) all[j].before(p); else all[j].after(p);
        grip.focus();
        saveOrder(panel, p);
    });
    let drag = null;
    document.addEventListener('pointerdown', e => {
        const grip = e.target.closest?.('.xr-grip');
        if (!grip || e.button !== 0) return;
        e.preventDefault();
        const p = lineOf(grip), box = boxOf(grip);
        drag = {p, grip, panel: box, before: linesIn(box).map(x => x.dataset.ref).join('|')};
        grip.setPointerCapture(e.pointerId);
        p.classList.add('xr-dragging');
    });
    document.addEventListener('pointermove', e => {
        if (!drag) return;
        const others = linesIn(drag.panel).filter(x => x !== drag.p);
        const over = others.find(x => { const r = x.getBoundingClientRect(); return e.clientY < r.top + r.height / 2; });
        if (over) { if (over.previousElementSibling !== drag.p) over.before(drag.p); }
        else if (others.length && others[others.length - 1].nextElementSibling !== drag.p) others[others.length - 1].after(drag.p);
    });
    const drop = () => {
        if (!drag) return;
        const d = drag;
        drag = null;
        d.p.classList.remove('xr-dragging');
        d.grip.focus();
        if (linesIn(d.panel).map(x => x.dataset.ref).join('|') !== d.before) saveOrder(d.panel, d.p);
    };
    document.addEventListener('pointerup', drop);
    document.addEventListener('pointercancel', drop);

    // ---------------------------------------------------------------- Edit in the side column

    // Edit on or off for a verse's own cross-references (the user's picks of seven each, 2026-12-12): one to a line,
    // a click strikes one out (Done removes the struck ones), the ⠿ grip moves them, and a field under them adds one
    function sideEdit(li, on) {
        const side = li.querySelector('.va-side'), btn = side.querySelector('.va-arrow'), v = li.dataset.v;
        btn.setAttribute('aria-pressed', String(on));
        btn.title = on ? 'Done' : 'Edit these cross-references';
        side.classList.toggle('va-editing', on);
        side.querySelector('.va-ed')?.remove();
        if (on) st.sideEditing.add(v); else st.sideEditing.delete(v);
        if (!on) return;
        const refs = [...side.querySelectorAll('.va-links a')].map(a => ({ref: a.dataset.ref, label: a.textContent}));
        const struck = st.struck[v] || (st.struck[v] = new Set());
        const err = el('p', {class: 'xr-err', role: 'status'});
        const list = el('ol', {class: 'va-list'}, refs.map(r => el('li', {'data-ref': r.ref, 'data-label': r.label},
            refs.length > 1 ? el('button', {type: 'button', class: 'xr-grip', text: '⠿', title: 'Drag to move, or press ↑ ↓',
                'aria-label': 'Move ' + r.label + ' (up and down arrow keys)'}) : null,
            el('button', {type: 'button', class: 'va-strike', text: r.label, 'aria-pressed': String(struck.has(r.ref)),
                title: 'Click to strike it out; Done removes it', 'aria-label': 'Strike out ' + r.label}))));
        const input = el('input', {type: 'text', class: 'xr-input', placeholder: 'Add a verse',
            'aria-label': 'A verse for verse ' + v + ' to point to', autocomplete: 'off'});
        const add = (ref, target, at) => {
            st.after = () => row(v)?.querySelector('.va-addf .xr-input')?.focus();
            request('PUT', address(v), {word: -1, ref, targetWord: target}, at);
        };
        const sug = suggestions(input), pop = popup(input, {v, w: -1, err, add});
        const form = el('form', {class: 'va-addf', onsubmit: e => {
            e.preventDefault();
            if (input.value.trim()) add(input.value.trim(), null, pop.err());
        }}, el('span', {class: 'xr-field'}, input, sug), el('button', {type: 'submit', class: 'nb', text: 'Add'}));
        side.querySelector('.va-refs').after(el('div', {class: 'va-ed'}, refs.length ? list : null, form, err));
    }

    // the → if it shows (the verse still has cross-references), else the verse's number
    const focusArrow = v => {
        const arrow = row(v)?.querySelector('.va-arrow');
        (arrow?.offsetParent ? arrow : row(v)?.querySelector('.verse-num'))?.focus();
    };

    // Done: the struck ones are removed (the last answer draws the list again), and Edit is left
    async function sideDone(li) {
        const v = li.dataset.v, gone = [...(st.struck[v] || [])];
        const err = li.querySelector('.va-ed .xr-err');
        delete st.struck[v];
        st.sideEditing.delete(v);
        if (!gone.length) { sideEdit(li, false); focusArrow(v); return; }
        try {
            for (const ref of gone.slice(0, -1)) {
                const res = await fetch(address(v, '', {word: -1, ref}), {method: 'DELETE'});
                if (!res.ok) throw new Error();
            }
        } catch (e) {
            err.textContent = 'Could not remove them all: look again.';
        }
        st.after = () => focusArrow(v);
        request('DELETE', address(v, '', {word: -1, ref: gone[gone.length - 1]}), null, err);
    }

    // Done in a verse's own fold-out on a verse page: the struck ones are removed (the last one redraws the list)
    async function wholeDone(panel) {
        const li = panel.closest('li'), v = li.dataset.v, k = key(panel);
        const gone = [...(st.struck[v] || [])].filter(ref => lines(panel).some(p => p.dataset.ref === ref));
        delete st.struck[v];
        edit(panel, false);
        const back = () => {
            const now = panelOf(k);
            (now && !now.hidden ? now.querySelector('.xr-edit') : row(v)?.querySelector('a.verse-num, .vt .xr-whole'))?.focus();
        };
        if (!gone.length) { back(); return; }
        const err = el('p', {class: 'xr-err', role: 'status'});
        panel.append(err);
        try {
            for (const ref of gone.slice(0, -1)) {
                const res = await fetch(address(v, '', {word: -1, ref}), {method: 'DELETE'});
                if (!res.ok) throw new Error();
            }
        } catch (e) {
            err.textContent = 'Could not remove them all: look again.';
        }
        st.after = back;
        request('DELETE', address(v, '', {word: -1, ref: gone[gone.length - 1]}), null, err);
    }

    // ---------------------------------------------------------------- notes on words

    const norm = s => s.toLowerCase().replace(/[’‘]/g, "'").replace(/[^\p{L}\p{N}']/gu, '');
    // A note on words opens with them in quotes, maybe a number, and a brace: “world” 2{ … } (as WordNotes reads it)
    const OPEN = /[“"]([^”"\n]+)[”"][ \t]*(\d+)?[ \t]*\{/g;
    // Where a brace opened just before start closes (the end of the note if it never does)
    function closing(text, start) {
        let depth = 1;
        for (let i = start; i < text.length; i++) {
            if (text[i] === '{') depth++;
            else if (text[i] === '}' && --depth === 0) return i;
        }
        return text.length;
    }

    // The heading for words first..last of a verse ({text, words, which}): “world” 2: when the verse has them twice or
    // more (which one, counting from the start), “world”: when once
    function headingFor(li, first, last) {
        const all = [...li.querySelectorAll('.vt [data-w]')].map(e => ({i: +e.dataset.w, word: e.textContent}));
        const at = all.findIndex(x => x.i === first), end = all.findIndex(x => x.i === last);
        if (at < 0 || end < at) return null;
        const mine = all.slice(at, end + 1), want = mine.map(x => norm(x.word));
        let seen = 0, which = 0;
        for (let k = 0; k + want.length <= all.length; k++) {
            if (want.every((w, j) => norm(all[k + j].word) === w)) { seen++; if (k === at) which = seen; }
        }
        const words = mine.map(x => x.word).join(' ');
        return {text: '“' + words + '”' + (seen > 1 ? ' ' + which : '') + '{', want, which: seen > 1 ? which : 1};
    }

    // Writes the heading in your note on this verse (or finds it there) and puts the cursor under it
    function writeNote(li, first, last) {
        const box = document.querySelector('[data-notes]');
        const h = headingFor(li, first, last);
        if (!box || !h) return;
        const text = box.value;
        // already there: the cursor goes to the end of what is inside its braces
        let end = -1, start = -1;
        for (const m of text.matchAll(OPEN)) {
            const words = m[1].trim().split(/\s+/).map(norm).filter(Boolean);
            if (words.join(' ') === h.want.join(' ') && (m[2] ? +m[2] : 1) === h.which) {
                start = m.index + m[0].length;
                end = closing(text, start);
                break;
            }
        }
        box.focus(); // opens the box for writing (grammar.js)
        if (end >= 0) {
            while (end > start && /\s/.test(text[end - 1])) end--;
            box.setSelectionRange(end, end);
        } else {
            // a new one at the end of the note, the cursor on the empty line inside its braces
            const before = !text.trim() ? '' : text.endsWith('\n\n') ? '' : text.endsWith('\n') ? '\n' : '\n\n';
            box.setSelectionRange(text.length, text.length);
            const add = before + h.text + '\n\n}';
            // as typed, so Ctrl+Z takes it away again
            if (!document.execCommand || !document.execCommand('insertText', false, add)) {
                box.setRangeText(add, text.length, text.length, 'end');
                box.dispatchEvent(new Event('input', {bubbles: true}));
            }
            const at = text.length + add.length - 2;
            box.setSelectionRange(at, at);
        }
        box.scrollIntoView({block: 'nearest'});
    }

    // Ctrl+click on a word: a note on it, here on its verse's page, or on that page
    function noteOn(word) {
        const li = word.closest('li'), w = +word.dataset.w;
        if (li.classList.contains('cur')) { writeNote(li, w, w); return; }
        const link = li.querySelector('a.verse-num');
        if (link) location.href = link.getAttribute('href') + '?note=' + w + '-' + w;
    }

    // Opened from another verse or the chapter page (?note=first-last): the heading is written now
    const asked = /^(\d+)-(\d+)$/.exec(new URLSearchParams(location.search).get('note') || '');
    if (asked) {
        const li = list().querySelector('li.cur');
        const url = new URL(location.href);
        url.searchParams.delete('note');
        history.replaceState(history.state, '', url);
        if (li) writeNote(li, +asked[1], +asked[2]);
    }

    // ---------------------------------------------------------------- clicks

    document.addEventListener('click', e => {
        if (!list()?.contains(e.target)) return;
        const target = e.ctrlKey && e.target.closest('.vt [data-w]');
        if (target) { e.preventDefault(); noteOn(target); return; }
        const mark = e.target.closest(MARKS);
        if (mark) { toggle(mark); return; }
        const editBtn = e.target.closest('.xr-edit');
        if (editBtn) {
            const panel = editBtn.closest('.xr-panel'), on = editBtn.getAttribute('aria-pressed') !== 'true';
            if (!on && panel.dataset.w === '-1') wholeDone(panel); else edit(panel, on);
            return;
        }
        const sideBtn = e.target.closest('.va-arrow');
        if (sideBtn) {
            const li = sideBtn.closest('li');
            if (sideBtn.getAttribute('aria-pressed') === 'true') sideDone(li); else { sideEdit(li, true); li.querySelector('.va-addf .xr-input')?.focus(); }
            return;
        }
        const strike = e.target.closest('.va-strike');
        if (strike) {
            const v = strike.closest('li[data-v]').dataset.v, ref = strike.closest('[data-ref]').dataset.ref;
            const struck = st.struck[v] || (st.struck[v] = new Set());
            if (struck.has(ref)) struck.delete(ref); else struck.add(ref);
            strike.setAttribute('aria-pressed', String(struck.has(ref)));
            return;
        }
        const write = e.target.closest('[data-wn-edit]');
        if (write) {
            const [a, b] = write.dataset.wnEdit.split('-').map(Number);
            writeNote(write.closest('li'), a, b);
            return;
        }
    });

    // While Ctrl is held, the words light up under the mouse, to show they can be Ctrl+clicked (user's request,
    // 2026-12-12); the class is set from the keys and from the mouse (Ctrl may be pressed before the window has focus)
    const ctrl = on => document.documentElement.classList.toggle('xr-ctrl', on);
    addEventListener('keydown', e => { if (e.key === 'Control') ctrl(true); });
    addEventListener('keyup', e => { if (e.key === 'Control') ctrl(false); });
    addEventListener('mousemove', e => ctrl(e.ctrlKey), {passive: true});
    addEventListener('blur', () => ctrl(false));

    // A press outside the box closes it (user's request, 2026-12-12), unless it is a Ctrl+right-click on a word, which
    // opens that word's box
    document.addEventListener('mousedown', e => {
        if (!st.form) return;
        if (e.target.closest?.('.xr-add, .xr-sug')) return;
        if (e.target.closest?.('.vt [data-w]') && e.button === 2 && e.ctrlKey) return;
        closeForm();
    });

    // Escape in a fold-out being edited: Done (in the side column too)
    document.addEventListener('keydown', e => {
        const side = e.key === 'Escape' && !e.defaultPrevented && e.target.closest?.('.va-side.va-editing');
        if (side) { e.preventDefault(); sideDone(side.closest('li')); return; }
        const panel = e.key === 'Escape' && e.target.closest?.('.xr-panel.xr-editing');
        if (!panel) return;
        e.preventDefault();
        if (panel.dataset.w === '-1') { wholeDone(panel); return; }
        edit(panel, false);
        panel.querySelector('.xr-edit').focus();
    });

    // Ctrl+right-click on a word: its cross-references box; on a verse's number: the verse's own cross-references, in
    // Edit with the focus in the field (the side column on the chapter page, the → fold-out on a verse page)
    document.addEventListener('contextmenu', e => {
        if (!e.ctrlKey || !list()?.contains(e.target)) return;
        const num = e.target.closest('.verse-num');
        const li = num?.closest('li');
        if (li?.querySelector('.va-side')) {
            e.preventDefault();
            if (!li.querySelector('.va-side.va-editing')) sideEdit(li, true);
            li.querySelector('.va-addf .xr-input')?.focus();
            return;
        }
        const whole = li?.querySelector('.xr-panel[data-w="-1"]');
        if (whole) {
            e.preventDefault();
            const mark = li.querySelector('.vt .xr-whole');
            if (mark) { if (mark.getAttribute('aria-expanded') !== 'true') toggle(mark); }
            else {
                li.querySelectorAll(MARKS).forEach(m => { if (m.getAttribute('aria-expanded') === 'true') toggle(m); });
                whole.hidden = false;
            }
            if (!whole.classList.contains('xr-editing')) edit(whole, true);
            whole.querySelector('.xr-more .xr-input')?.focus();
            return;
        }
        const word = e.target.closest('.vt [data-w]');
        if (!word) return;
        e.preventDefault();
        openForm(word.closest('li').dataset.v, word.dataset.w);
    });
})();
