// The "within − 3 verses +" steppers (the word search's form, and the bar on a verse page): − and + change the number
// by one and grey out at 0 and the top; the word after the number says "verse" or "verses". A typed number is kept
// between 0 and the top.
(function () {
    function parts(box) {
        var input = box.querySelector('input');
        var max = parseInt(input.max, 10) || 20;
        return { input: input, max: max, value: Math.max(0, Math.min(max, parseInt(input.value, 10) || 0)) };
    }
    function show(box) {
        var p = parts(box);
        box.querySelectorAll('[data-step]').forEach(function (b) {
            b.disabled = b.getAttribute('data-step') < 0 ? p.value <= 0 : p.value >= p.max;
        });
        var unit = box.querySelector('.rp-unit');
        if (unit) unit.textContent = p.value === 1 ? 'verse' : 'verses';
    }
    addEventListener('click', function (e) {
        var b = e.target.closest && e.target.closest('.rp-stepper [data-step]');
        if (!b) return;
        var box = b.closest('.rp-stepper'), p = parts(box);
        p.input.value = Math.max(0, Math.min(p.max, p.value + parseInt(b.getAttribute('data-step'), 10)));
        p.input.dispatchEvent(new Event('input', { bubbles: true }));
        show(box);
    });
    addEventListener('input', function (e) {
        var box = e.target.closest && e.target.closest('.rp-stepper');
        if (box) show(box);
    });
    addEventListener('change', function (e) {
        var box = e.target.closest && e.target.closest('.rp-stepper');
        if (!box) return;
        var p = parts(box);
        p.input.value = p.value;
        show(box);
    });
    function all() { document.querySelectorAll('.rp-stepper').forEach(show); }
    addEventListener('pageshow', all);
    all();
})();
