// Rocker gestures, as in Opera and Vivaldi: hold the right button and click the left to go back; hold the left
// button and click the right to go forward. The right-click menu and the left click (which could follow a link)
// that would otherwise come with the gesture are swallowed.
(function () {
    var LEFT = 1, RIGHT = 2;      // bits of MouseEvent.buttons
    var rightPressedHere = false; // a right press began on this page (so its menu is one the user asked for)
    var skipMenu = false, skipClick = false;

    addEventListener('pageshow', function () { rightPressedHere = skipMenu = skipClick = false; });

    addEventListener('mousedown', function (e) {
        if (e.button === 2) rightPressedHere = true;
        var back = e.button === 0 && (e.buttons & RIGHT);
        var forward = e.button === 2 && (e.buttons & LEFT);
        if (!back && !forward) return;
        e.preventDefault();       // no text selection or focus change from the second press
        skipMenu = skipClick = true;
        if (back) history.back(); else history.forward();
    }, true);

    // Releasing the buttons after a gesture: swallow the click and the menu it would bring.
    addEventListener('click', function (e) {
        if (skipClick && e.button === 0) { skipClick = false; e.preventDefault(); e.stopPropagation(); }
    }, true);
    addEventListener('contextmenu', function (e) {
        // A right release with no right press on this page is the end of a gesture made on the page before.
        if (skipMenu || (e.button === 2 && !rightPressedHere)) { e.preventDefault(); e.stopPropagation(); }
        skipMenu = false;
        rightPressedHere = false;
    }, true);
    // If the release lands somewhere that fires no click or menu, don't let the next real one be swallowed.
    addEventListener('mouseup', function (e) {
        if (e.button === 0 && skipClick) setTimeout(function () { skipClick = false; }, 0);
        if (e.button === 2 && skipMenu) setTimeout(function () { skipMenu = false; }, 0);
    }, true);
})();
