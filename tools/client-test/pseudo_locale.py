#!/usr/bin/env python3
"""A pseudo-language for the test client: every line of ours 40% longer, to see the screens that cannot hold a longer word.

docs/design/ui.md says every string has 40% room to grow (a translation is often that much longer), but a look only sees English. This builds
a resource pack that defines a language, `vr_long`, whose lines are the English ones with extra letters in every word (the `%s` marks and
every other format mark stay as they are, so a line still takes its numbers), and switches the test client's options to it. With it on,
`/vrphoto screen NAME` for each screen and `quick.sh hud` show at once every line that is cut, wrapped over another line or run into a widget.

    tools/client-test/quick.sh pseudo on|off|status     what the test client's `pseudo` does: stop the game first, since the language is read at start
    python3 tools/client-test/pseudo_locale.py on|off|status [--root DIR]

`on` writes the pack to run/resourcepacks/vr_pseudo_locale and sets `lang:vr_long` and the pack in run/options.txt; `off` takes both away and
puts `lang:en_us` back (the test client's own language). A language the game does not know falls back to English, so a wrong option never
leaves the game with no text. Lines of other mods are not in the pack and stay English.
"""
import argparse
import json
import math
import os
import re
import sys

GROW = 0.4
CODE = 'vr_long'
PACK = 'vr_pseudo_locale'
PACK_ID = 'file/' + PACK
# Minecraft 1.21.1's resource pack format.
PACK_FORMAT = 34
DEFAULT_LANG = 'en_us'

# A Java format mark, as the game's translatable text reads it: %s, %d, %%, %1$s, %-5.2f. The marks stay as they are.
FORMAT = re.compile(r'%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[a-zA-Z%]')


def stretch(chunk, grow=GROW):
    """A run of words with no format mark, longer by at least `grow`: letters spread along it are doubled, or more than doubled for a short one.

    Letters, so the words stay as wide as real ones and wrap where words wrap. A run with no letter in it (the `/` between two numbers, the
    `: ` before one) doubles its own marks and spaces instead, so no character is added that the line did not have: a `~` there read as
    "about" in the first look (the Omen, 2026-11-22, "Queue 0/~5"). Only a run of digits and `%` alone, which cannot be doubled without
    changing a number, gets tildes."""
    extra = math.ceil(len(chunk) * grow)
    if extra == 0:
        return chunk
    letters = [i for i, c in enumerate(chunk) if c.isalpha()]
    if not letters:
        letters = [i for i, c in enumerate(chunk) if not c.isdigit() and c != '%']
    if not letters:
        return chunk + '~' * extra
    repeats = {}
    for k in range(extra):
        at = letters[k * len(letters) // extra]
        repeats[at] = repeats.get(at, 0) + 1
    return ''.join(c * (1 + repeats.get(i, 0)) for i, c in enumerate(chunk))


def lengthen(text, grow=GROW):
    """One line of the language file, made longer: each run of text between the format marks grows, the marks do not change."""
    out = []
    last = 0
    for mark in FORMAT.finditer(text):
        out.append(stretch(text[last:mark.start()], grow))
        out.append(mark.group(0))
        last = mark.end()
    out.append(stretch(text[last:], grow))
    return ''.join(out)


def sources(root):
    """The English files of the mod, by namespace: the generated lang and any hand-written one, the generated one first."""
    found = {}
    for base in ('src/generated/resources', 'src/main/resources'):
        assets = os.path.join(root, base, 'assets')
        if not os.path.isdir(assets):
            continue
        for namespace in sorted(os.listdir(assets)):
            path = os.path.join(assets, namespace, 'lang', DEFAULT_LANG + '.json')
            if os.path.isfile(path):
                with open(path, encoding='utf-8') as source:
                    found.setdefault(namespace, {}).update(json.load(source))
    return found


def build(root, pack_dir):
    """Writes the pack: pack.mcmeta with the language, and a lengthened file for each namespace that has English lines. Returns the number of lines."""
    languages = sources(root)
    if not languages:
        raise SystemExit('no %s.json under %s/src: run it from the mod\'s checkout' % (DEFAULT_LANG, root))
    count = 0
    for namespace, lines in languages.items():
        folder = os.path.join(pack_dir, 'assets', namespace, 'lang')
        os.makedirs(folder, exist_ok=True)
        with open(os.path.join(folder, CODE + '.json'), 'w', encoding='utf-8') as out:
            json.dump({key: lengthen(value) if isinstance(value, str) else value for key, value in lines.items()}, out, ensure_ascii=False, indent=2)
            out.write('\n')
        count += len(lines)
    meta = {
        'pack': {'description': 'Void Reclaimer: every line 40% longer (tools/client-test/pseudo_locale.py)', 'pack_format': PACK_FORMAT},
        'language': {CODE: {'name': 'Long English (+40%)', 'region': 'Test', 'bidirectional': False}},
    }
    with open(os.path.join(pack_dir, 'pack.mcmeta'), 'w', encoding='utf-8') as out:
        json.dump(meta, out, indent=2)
        out.write('\n')
    return count


def option(lines, key):
    """The index of the `key:` line of options.txt, or None."""
    for i, line in enumerate(lines):
        if line.startswith(key + ':'):
            return i
    return None


def switch(options, on):
    """The text of options.txt with the language and the pack switched on or off. Nothing else in it changes."""
    lines = options.split('\n')
    trailing = lines and lines[-1] == ''
    if trailing:
        lines.pop()
    at = option(lines, 'resourcePacks')
    packs = []
    if at is not None:
        try:
            packs = json.loads(lines[at].split(':', 1)[1])
        except ValueError:
            packs = []
    packs = [p for p in packs if p != PACK_ID]
    if on:
        packs.append(PACK_ID)
    packs_line = 'resourcePacks:' + json.dumps(packs, separators=(',', ':'))
    if at is not None:
        lines[at] = packs_line
    elif on:
        lines.append(packs_line)
    at = option(lines, 'lang')
    if on:
        if at is not None:
            lines[at] = 'lang:' + CODE
        else:
            lines.append('lang:' + CODE)
    elif at is not None and lines[at] == 'lang:' + CODE:
        lines[at] = 'lang:' + DEFAULT_LANG
    return '\n'.join(lines) + ('\n' if trailing else '')


def is_on(options):
    lines = options.split('\n')
    at = option(lines, 'lang')
    return at is not None and lines[at] == 'lang:' + CODE


def main(argv):
    parser = argparse.ArgumentParser(description=(__doc__ or '').split('\n')[0])
    parser.add_argument('action', choices=['on', 'off', 'status'])
    parser.add_argument('--root', default=os.getcwd(), help='the mod\'s checkout (the current directory)')
    args = parser.parse_args(argv)
    root = os.path.abspath(args.root)
    options_path = os.path.join(root, 'run', 'options.txt')
    pack_dir = os.path.join(root, 'run', 'resourcepacks', PACK)
    if not os.path.isfile(options_path):
        print('no run/options.txt: start the test client once (tools/client-test/quick.sh start) so it has options', file=sys.stderr)
        return 1
    with open(options_path, encoding='utf-8') as source:
        options = source.read()
    if args.action == 'status':
        print('pseudo-language %s: %s' % (CODE, 'on' if is_on(options) else 'off'))
        return 0
    if args.action == 'on':
        count = build(root, pack_dir)
        text = switch(options, True)
        print('on: %d lines, each 40%% longer, in %s; run/options.txt has lang:%s. Start the client.' % (count, os.path.relpath(pack_dir, root), CODE))
    else:
        text = switch(options, False)
        print('off: run/options.txt has lang:%s and no pack. The pack stays in %s, unused.' % (DEFAULT_LANG, os.path.relpath(pack_dir, root)))
    if text != options:
        with open(options_path, 'w', encoding='utf-8') as out:
            out.write(text)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
