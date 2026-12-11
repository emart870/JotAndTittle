// The bar charts on a Strong's page and on the word search, in the section #concordance: on a Strong's page each
// chart's own switch between its two measures ("Word Count" / "Frequency"; the word search's chart has only its
// count, and no data-metric-key), Biblical Order or Descending Order for the books (all remembered),
// and clicking a book or chapter updates the charts and the verse list in place, without reloading the page.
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
        // In a long book the chapters scroll sideways: bring the selected one into view.
        var scroller = section.querySelector('.columns-scroll');
        var active = scroller && scroller.querySelector('li.active');
        if (active) scroller.scrollLeft = active.offsetLeft - (scroller.clientWidth - active.offsetWidth) / 2;
    }

    function load(url, push) {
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
            section.replaceWith(fresh);
            setup(fresh);
            document.title = doc.title;
            if (push) history.pushState(null, '', url);
            var chapters = fresh.querySelector('.chapter-chart');
            if (chapters && !hadChapters) chapters.scrollIntoView({block: 'nearest', behavior: 'smooth'});
        }).catch(function () { location.href = url; });
    }

    document.addEventListener('click', function (e) {
        var a = e.target.closest('a[data-chart-link]');
        if (!a || !a.href || e.button !== 0 || e.ctrlKey || e.metaKey || e.shiftKey || e.altKey) return;
        e.preventDefault();
        load(a.href, true);
    });
    window.addEventListener('popstate', function () { load(location.href, false); });
    setup(document.getElementById('concordance'));
})();
