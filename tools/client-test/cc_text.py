#!/usr/bin/env python3
"""Prints a file a CC: Tweaked computer wrote as the text its screen showed, in UTF-8 (quick-ccrun's known issue).

CC writes its own bytes: 160 to 255 are ISO-8859-1, and 128 to 159 are its 2x3 drawing characters (the frame round an error's source
line), which a terminal would show as odd marks. Each drawing character becomes the Unicode sextant with the same cells lit (Symbols for
Legacy Computing, U+1FB00 on; the left half and the empty cell are the older block characters).

    python3 tools/client-test/cc_text.py FILE
"""
import sys

# A drawing character 128 + n lights its cells by n's bits: 1 top left, 2 top right, 4 middle left, 8 middle right, 16 bottom left;
# the bottom right cell is never lit (CC swaps the colours for that).
LEFT_HALF = 1 | 4 | 16


def drawing(n):
    """The Unicode character for CC's drawing character 128 + n (0 to 31)."""
    if n == 0:
        return ' '
    if n == LEFT_HALF:
        return '\u258c'
    # The sextants run through every lit pattern of six cells in order, skipping the two halves and the full block; of the patterns
    # here (bottom right off) only the left half is skipped.
    return chr(0x1FB00 + n - 1 - (1 if n > LEFT_HALF else 0))


def cc_text(data):
    """CC's bytes as the text its screen shows."""
    return ''.join(drawing(b - 128) if 128 <= b <= 159 else chr(b) for b in data)


def main(argv):
    if len(argv) != 2:
        sys.exit('usage: cc_text.py FILE')
    with open(argv[1], 'rb') as f:
        text = cc_text(f.read())
    sys.stdout.buffer.write(text.encode('utf-8'))


if __name__ == '__main__':
    main(sys.argv)
