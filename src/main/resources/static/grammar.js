// The interlinear table: pointing at a piece of grammar (Gender: Feminine) rings the words that explain it in
// "What it means" (female), and the other way round, so the pair can be matched without relying on colour.
// The rings stay inside one table row, or one [data-pair] block in the other layouts (test showcase).
(function () {
    function ring(e, on) {
        var el = e.target.closest && e.target.closest('[data-slot]');
        var row = el && el.closest('[data-pair], tr');
        if (!row) return;
        row.querySelectorAll('[data-slot="' + el.getAttribute('data-slot') + '"]').forEach(function (x) {
            x.classList.toggle('linked', on);
        });
    }
    // The "Colour coding" switch: turning it off is remembered, so other verses open without colours until it is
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
    // The reading line: a click anywhere on a word (or Enter / Space on it) goes to its grammar below and lights it
    // up for a moment; its Strong's numbers are links to their own pages.
    function goTo(word) {
        var target = document.getElementById(word.getAttribute('data-goto'));
        if (!target) return;
        target.scrollIntoView({ behavior: 'smooth', block: 'center' });
        target.classList.remove('flash');
        void target.offsetWidth;
        target.classList.add('flash');
    }
    addEventListener('click', function (e) {
        if (!e.target.closest || e.target.closest('a, .rl-check')) return;
        var box = e.target.closest('.rl-word');
        var word = e.target.closest('[data-goto]') || (box && box.querySelector('[data-goto]'));
        if (word) goTo(word);
    });
    // And back: the ▲ button on a word's grammar goes back up to the section's heading ("Greek Interlinear"), so
    // the heading and the verse's reading line are in view, and lights up that word in the line.
    addEventListener('click', function (e) {
        var button = e.target.closest && e.target.closest('[data-back-up]');
        var details = button && button.closest('.stk-word[id]');
        if (!details) return;
        var section = details.closest('.grammar-detail');
        var head = section && section.querySelector('.grammar-head');
        var go = document.querySelector('.rl-go[data-goto="' + details.id + '"]');
        var word = go && go.closest('.rl-word');
        var target = head || (word && word.closest('.rl-line'));
        if (target) {
            // Just below the header at the top of the window (taller on a phone, where the search box has its own row).
            var bar = document.querySelector('.site-header');
            var below = bar && getComputedStyle(bar).position !== 'static' ? bar.getBoundingClientRect().bottom : 0;
            scrollTo({ top: target.getBoundingClientRect().top + scrollY - below - 12, behavior: 'smooth' });
        }
        if (!word) return;
        word.classList.remove('flash');
        void word.offsetWidth;
        word.classList.add('flash');
    });
    // Picking words on the reading line for the word search. With "Search Multiple Words" on (the class
    // picking-words on <body>, or on its [data-pick-scope] on the test showcase), clicking a word ticks its hidden
    // box instead of going to its grammar. Ticking a number ticks the same number elsewhere on the page (or inside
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
            var mode = document.querySelector('.grammar-head [data-pick-mode]');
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
