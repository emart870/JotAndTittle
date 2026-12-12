// No hover boxes and no link addresses (user's request, 2026-12-11).
//
// 1. Hover boxes: the pages carry no title="…" attributes any more, but lexicon entries imported before then still
//    do, so any title left in the page is taken out. The charts' own hover boxes (.bar-tip) are elements, not titles,
//    and stay.
// 2. Link addresses: the browser shows a link's address in a bottom corner while the mouse is over it or it has the
//    keyboard focus, and offers no setting to turn that off. So while a link is pointed at or focused its address
//    is put away (in data-href; the link keeps its place in the Tab order and its "link" role) and comes back the
//    moment a mouse button goes down or Enter is pressed, before the click: following the link, Ctrl+click, a
//    middle click, the right-click menu and the pages' own scripts all work as before.
(function () {
    function untitle(root) {
        if (root.nodeType !== 1) return;
        if (root.hasAttribute('title')) root.removeAttribute('title');
        root.querySelectorAll('[title]').forEach(function (el) { el.removeAttribute('title'); });
    }
    untitle(document.documentElement);
    new MutationObserver(function (changes) {
        changes.forEach(function (c) {
            if (c.type === 'attributes') { if (c.target.hasAttribute('title')) c.target.removeAttribute('title'); }
            else c.addedNodes.forEach(untitle);
        });
    }).observe(document.documentElement, { subtree: true, childList: true, attributes: true, attributeFilter: ['title'] });

    var hovered = null, focused = null, pressed = null;

    function linkOf(node) {
        return node && node.closest ? node.closest('a[href], a[data-href]') : null;
    }
    function hide(a) {
        if (!a || a === pressed || !a.hasAttribute('href')) return;
        if (!a.hasAttribute('tabindex')) { a.setAttribute('tabindex', '0'); a.dataset.quietTab = ''; }
        if (!a.hasAttribute('role')) { a.setAttribute('role', 'link'); a.dataset.quietRole = ''; }
        a.dataset.href = a.getAttribute('href');
        a.removeAttribute('href');
    }
    function show(a) {
        if (!a || !a.hasAttribute('data-href')) return;
        a.setAttribute('href', a.dataset.href);
        delete a.dataset.href;
        if ('quietTab' in a.dataset) { a.removeAttribute('tabindex'); delete a.dataset.quietTab; }
        if ('quietRole' in a.dataset) { a.removeAttribute('role'); delete a.dataset.quietRole; }
    }
    function settle() { // the address away on the link pointed at or focused, back on every other one
        document.querySelectorAll('a[data-href]').forEach(function (a) { if (a !== hovered && a !== focused) show(a); });
        hide(hovered);
        hide(focused);
    }

    addEventListener('mouseover', function (e) { hovered = linkOf(e.target); settle(); }, true);
    addEventListener('mouseout', function (e) { if (!e.relatedTarget) { hovered = null; settle(); } }, true);
    addEventListener('focusin', function (e) { focused = linkOf(e.target); settle(); }, true);
    addEventListener('focusout', function (e) { if (!linkOf(e.relatedTarget)) { focused = null; settle(); } }, true);

    // From a mouse button going down until just after the click (which comes right after the button goes up), and
    // when Enter is pressed: the real link, so the browser and the pages' scripts see it as always.
    addEventListener('pointerdown', function (e) { pressed = linkOf(e.target); show(pressed); }, true);
    function letGo() { setTimeout(function () { pressed = null; settle(); }, 0); }
    addEventListener('pointerup', letGo, true);
    addEventListener('pointercancel', letGo, true);
    addEventListener('keydown', function (e) {
        if (e.key !== 'Enter') return;
        pressed = linkOf(e.target);
        show(pressed);
        setTimeout(function () { pressed = null; settle(); }, 0);
    }, true);
    addEventListener('pageshow', function () { hovered = focused = pressed = null; settle(); });
})();
