// The bar charts on a Strong's page and on the word search, in the section #concordance: a chart's switch between
// two measures, where it has one (data-metric-key; none has now that the Strong's chapter chart lost "Word Count" /
// "Frequency"), Biblical Order or Descending Order for the books (remembered), and clicking a book or chapter, or
// the Strong's page's New Testament / LXX switch, updates the charts and the verse list in place, without
// reloading the page.
// The Strong's page's forms work the same way (data-land on the link: where the keyboard goes after it), and the verse
// word by word at its top is kept to one row here.
// Also the Strong's page's dictionary tabs (a click, or ← → on a tab, shows its panel); the chosen tab is kept when
// the section is replaced.
(function () {
    var SORT = 'bibleStudy.chartSort';

    function metricOf(chart) {
        var key = chart && chart.dataset.metricKey;
        return (key && localStorage.getItem(key)) || 'count';
    }

    function apply(section) {
        var sort = localStorage.getItem(SORT) || 'bible';
        section.querySelectorAll('[data-metric-key]').forEach(function (chart) {
            var metric = metricOf(chart);
            chart.classList.toggle('metric-pct', metric === 'pct');
            chart.querySelectorAll('[data-metric]').forEach(function (b) {
                b.setAttribute('aria-pressed', String(b.dataset.metric === metric));
            });
        });
        section.querySelectorAll('[data-sort]').forEach(function (b) {
            b.setAttribute('aria-pressed', String(b.dataset.sort === sort));
        });
        var list = section.querySelector('.bars');
        if (!list) return;
        var key = metricOf(section.querySelector('.book-chart')) === 'pct' ? 'pct' : 'count';
        Array.from(list.children)
            .sort(function (a, b) {
                return sort === 'count'
                    ? (b.dataset[key] - a.dataset[key]) || (a.dataset.order - b.dataset.order)
                    : a.dataset.order - b.dataset.order;
            })
            .forEach(function (li) { list.appendChild(li); });
    }

    function setup(section) {
        if (!section) return;
        section.querySelectorAll('[data-metric]').forEach(function (b) {
            var chart = b.closest('[data-metric-key]');
            b.addEventListener('click', function () {
                localStorage.setItem(chart.dataset.metricKey, b.dataset.metric);
                apply(section);
            });
        });
        section.querySelectorAll('[data-sort]').forEach(function (b) {
            b.addEventListener('click', function () { localStorage.setItem(SORT, b.dataset.sort); apply(section); });
        });
        apply(section);
        oneRow(section);
        folderTab(section);
    }

    // The verse word by word at the top of a Strong's page: one row, as many words around the word as fit, so the page
    // below it never moves. The words left out are still on the verse's page.
    function oneRow(section) {
        var line = section && section.querySelector('.fs-line');
        if (!line) return;
        var words = Array.from(line.children), hit = Math.max(0, words.findIndex(function (w) { return w.classList.contains('fs-hit'); }));
        words.forEach(function (w) { w.hidden = false; });
        line.classList.add('fs-measure');
        var wide = words.map(function (w) { return Math.ceil(w.getBoundingClientRect().width) + 1; });
        line.classList.remove('fs-measure');
        var gap = parseFloat(getComputedStyle(line).columnGap) || 0, room = line.clientWidth, from = hit, to = hit, used = wide[hit], more = true;
        while (more) {
            more = false;
            if (from > 0 && used + gap + wide[from - 1] <= room) { used += gap + wide[--from]; more = true; }
            if (to < words.length - 1 && used + gap + wide[to + 1] <= room) { used += gap + wide[++to]; more = true; }
        }
        words.forEach(function (w, n) { w.hidden = n < from || n > to; });
        section.querySelector('.fs-part').hidden = from === 0 && to === words.length - 1;
    }

    // The "Folder tab": one tinted shape behind the picked book's column, its section's coloured bar and name, and the
    // chapter chart under them: the column's width down to the coloured bar, the section's width from there, the
    // chart's width from the chart's top. Drawn from where they are (and again when the window changes size).
    function folderTab(section) {
        if (!section) return;
        var old = section.querySelector('svg.folder-tab');
        if (old) old.remove();
        var col = section.querySelector('.spectrum li.active > :first-child'), chart = section.querySelector('.spectrum + .chapter-chart');
        if (!col || !chart) return;
        var name = col.closest('.spec-section').querySelector('.spec-name');
        var R = section.getBoundingClientRect(), A = col.getBoundingClientRect(), C = chart.getBoundingClientRect();
        var S = name ? name.getBoundingClientRect() : { left: A.left, right: A.right, top: C.top, bottom: C.top };
        function x(v) { return Math.round((v - R.left) * 10) / 10; }
        function y(v) { return Math.round((v - R.top) * 10) / 10; }
        var a0 = x(A.left), a1 = x(A.right), at = y(A.top), s0 = Math.min(x(S.left), a0), s1 = Math.max(x(S.right), a1),
            st = y(S.top), c0 = Math.min(x(C.left), s0), c1 = Math.max(x(C.right), s1), ct = y(C.top), cb = y(C.bottom);
        // The outline, clockwise from the column's top left; each point with its corner's radius
        var pts = [[a0, at, 3], [a1, at, 3], [a1, st, 5], [s1, st, 5], [s1, ct, 6], [c1, ct, 6], [c1, cb, 6], [c0, cb, 6],
            [c0, ct, 6], [s0, ct, 6], [s0, st, 5], [a0, st, 5]];
        var d = roundedPath(pts);
        var svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
        svg.setAttribute('class', 'folder-tab');
        svg.setAttribute('width', R.width);
        svg.setAttribute('height', R.height);
        svg.setAttribute('aria-hidden', 'true');
        svg.style.setProperty('--dc', getComputedStyle(chart).getPropertyValue('--dc'));
        svg.innerHTML = '<path d="' + d + '"/>';
        section.prepend(svg);
    }

    // An SVG path through the points ([x, y, radius], all corners square), each corner rounded; points that make no
    // corner (repeated, or in line with their neighbours) are left out
    function roundedPath(pts) {
        var p = pts.slice(), changed = true;
        while (changed && p.length > 3) {
            changed = false;
            for (var i = 0; i < p.length; i++) {
                var a = p[(i + p.length - 1) % p.length], b = p[i], c = p[(i + 1) % p.length];
                if ((a[0] === b[0] && b[0] === c[0]) || (a[1] === b[1] && b[1] === c[1])) { p.splice(i, 1); changed = true; break; }
            }
        }
        function r1(v) { return Math.round(v * 10) / 10; }
        var d = '';
        for (var j = 0; j < p.length; j++) {
            var prev = p[(j + p.length - 1) % p.length], cur = p[j], next = p[(j + 1) % p.length];
            var lin = Math.abs(cur[0] - prev[0]) + Math.abs(cur[1] - prev[1]), lout = Math.abs(next[0] - cur[0]) + Math.abs(next[1] - cur[1]);
            var r = Math.min(cur[2], lin / 2, lout / 2);
            var inX = cur[0] - Math.sign(cur[0] - prev[0]) * r, inY = cur[1] - Math.sign(cur[1] - prev[1]) * r;
            var outX = cur[0] + Math.sign(next[0] - cur[0]) * r, outY = cur[1] + Math.sign(next[1] - cur[1]) * r;
            d += (j ? ' L' : 'M') + r1(inX) + ' ' + r1(inY) + ' Q' + cur[0] + ' ' + cur[1] + ' ' + r1(outX) + ' ' + r1(outY);
        }
        return d + ' Z';
    }
    function draw() {
        var section = document.getElementById('concordance');
        oneRow(section);
        folderTab(section);
    }
    window.addEventListener('resize', draw);
    if (document.fonts) document.fonts.ready.then(draw);

    // After picking a form (land: the kind of link that was clicked) the keyboard is on the same link in the new
    // section, or on the title; the list at the side stays where it was, and the occurrences start in sight.
    function arrive(section, land, railTop) {
        var rail = section.querySelector('.strongs-rail'), title = document.getElementById('occurrence-list');
        var on = section.querySelector('.form-list [aria-current]');
        if (rail && railTop != null) rail.scrollTop = railTop;
        if (rail && on && on.offsetParent) {
            var r = on.getBoundingClientRect(), b = rail.getBoundingClientRect();
            if (r.top < b.top || r.bottom > b.bottom) rail.scrollTop += r.top - b.top - b.height / 3;
        }
        if (!land) return;
        var to = {row: on, way: section.querySelector('.form-way[aria-current]'), word: section.querySelector('.fs-hit .rl-go'),
            number: section.querySelector('.fs-hit .fs-on')}[land] || title;
        if (to) to.focus({preventScroll: true});
        var top = title.getBoundingClientRect().top;
        if (top < 0 && land !== 'word' && land !== 'number') window.scrollBy({top: top - 24, behavior: 'instant'});
    }

    function load(url, push, land) {
        var section = document.getElementById('concordance');
        section.classList.add('loading');
        fetch(url).then(function (r) {
            if (!r.ok) throw new Error(r.status);
            return r.text();
        }).then(function (html) {
            var doc = new DOMParser().parseFromString(html, 'text/html');
            var fresh = doc.getElementById('concordance');
            if (!fresh) throw new Error('no section');
            var hadChapters = !!section.querySelector('.chapter-chart');
            var tab = section.querySelector('[data-tabs] [aria-selected="true"]');
            var rail = section.querySelector('.strongs-rail'), railTop = rail ? rail.scrollTop : null;
            section.replaceWith(fresh);
            setup(fresh);
            var same = tab && fresh.querySelector('[data-tabs] [data-tab="' + tab.dataset.tab + '"]');
            if (same) showTab(same);
            document.title = doc.title;
            if (push) history.pushState(null, '', url);
            arrive(fresh, land, railTop);
            var chapters = fresh.querySelector('.chapter-chart');
            if (chapters && !hadChapters) chapters.scrollIntoView({block: 'nearest', behavior: 'smooth'});
        }).catch(function () { location.href = url; });
    }

    function showTab(tab) {
        var box = tab.closest('[data-tabs]'), tabs = Array.from(box.querySelectorAll('[role=tab]'));
        tabs.forEach(function (t) { t.setAttribute('aria-selected', String(t === tab)); });
        box.querySelectorAll('[data-panel]').forEach(function (p) { p.hidden = p.dataset.panel !== tab.dataset.tab; });
        return tabs;
    }
    document.addEventListener('click', function (e) {
        var tab = e.target.closest('[data-tabs] [role=tab]');
        if (tab) showTab(tab);
    });
    document.addEventListener('keydown', function (e) {
        var tab = e.target.closest && e.target.closest('[data-tabs] [role=tab]');
        if (!tab || (e.key !== 'ArrowRight' && e.key !== 'ArrowLeft')) return;
        var tabs = showTab(tab), next = tabs[(tabs.indexOf(tab) + (e.key === 'ArrowRight' ? 1 : -1) + tabs.length) % tabs.length];
        showTab(next);
        next.focus();
        e.preventDefault();
    });

    // The list of forms: ↑ ↓ Home End go through it
    document.addEventListener('keydown', function (e) {
        var row = e.target.closest && e.target.closest('.form-list a');
        if (!row || e.ctrlKey || e.metaKey || e.altKey || e.shiftKey) return;
        var rows = Array.from(row.closest('.form-list').querySelectorAll('a')), i = rows.indexOf(row);
        var to = rows[{ArrowDown: i + 1, ArrowUp: i - 1, Home: 0, End: rows.length - 1}[e.key]];
        if (to) { e.preventDefault(); to.focus(); }
    });

    // The spectrum's hover box is centred over its column; one that would run past the window's edge (the last
    // columns, a long name) is moved in just enough to fit.
    function fitTip(e) {
        var a = e.target.closest && e.target.closest('.spectrum a, .spectrum .spec-nolink, .fit-tips a, .curve-hit a');
        var tip = a && a.querySelector('.bar-tip');
        if (!tip) return;
        tip.style.marginLeft = '';
        var r = tip.getBoundingClientRect(), edge = document.documentElement.clientWidth - 8;
        if (r.right > edge) tip.style.marginLeft = (edge - r.right) + 'px';
        else if (r.left < 8) tip.style.marginLeft = (8 - r.left) + 'px';
    }
    document.addEventListener('mouseover', fitTip);
    document.addEventListener('focusin', fitTip);

    document.addEventListener('click', function (e) {
        var a = e.target.closest('a[data-chart-link]');
        if (!a || !a.href || e.button !== 0 || e.ctrlKey || e.metaKey || e.shiftKey || e.altKey) return;
        e.preventDefault();
        if (a.hasAttribute('data-noop')) return; // a link to what is already shown (all books, the whole book)
        load(a.href, true, a.dataset.land);
    });
    window.addEventListener('popstate', function () { load(location.href, false); });
    setup(document.getElementById('concordance'));
})();
