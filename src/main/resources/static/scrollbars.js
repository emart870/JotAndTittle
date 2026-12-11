// A column that scrolls on its own (the note on a word, your notes, a chart, the dictionaries) shows its scrollbar only
// while it scrolls: this marks it .scrolling, and takes the mark off 700 ms after the last scroll, when the CSS fades
// the bar out (style.css, --sb). The page's own scrollbar is left as it is.
(function () {
    var timers = new WeakMap();
    addEventListener('scroll', function (e) {
        var el = e.target;
        if (!el || el.nodeType !== 1) return;
        el.classList.add('scrolling');
        clearTimeout(timers.get(el));
        timers.set(el, setTimeout(function () { el.classList.remove('scrolling'); }, 700));
    }, true);
})();
