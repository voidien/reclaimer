"""Which key and whether Shift, for each character `xt.py type` types; no X here, so tools/test_xt_keys.py runs without a display.

`type` once knew only the characters of a hand-written table and stopped at the first other one ('%', '+'), after typing half the line, so a
Return pressed next sent the half (2026-12-15, a Lua line in the perf check). Now every printable ASCII character is its own keysym (X11's
keysyms 0x20 to 0x7e are the ASCII codes, and Latin-1's are too), the keyboard map says whether it needs Shift, and the whole text is checked
before the first key goes down.
"""

# Characters whose keysym is not their code.
NAMED = {'\n': 0xFF0D, '\t': 0xFF09}  # Return, Tab


def keysym_of(ch):
    """The X keysym for one character: Return and Tab by name, Latin-1 by its code, anything else by X's Unicode keysyms."""
    if ch in NAMED:
        return NAMED[ch]
    code = ord(ch)
    return code if 0x20 <= code <= 0x7E or 0xA0 <= code <= 0xFF else 0x1000000 + code


def plan(text, shift_of):
    """Each character of text as (keysym, needs_shift). shift_of(keysym) says False (the key alone), True (with Shift) or None (no key
    types it on this keyboard). Raises ValueError naming every character that cannot be typed, before any is."""
    steps, bad = [], []
    for ch in text:
        ks = keysym_of(ch)
        shift = shift_of(ks)
        if shift is None:
            bad.append(ch)
        else:
            steps.append((ks, shift))
    if bad:
        raise ValueError('xt.py: cannot type ' + ', '.join(sorted({repr(c) for c in bad})) + ' on this keyboard; nothing was typed')
    return steps
