#!/usr/bin/env python3
"""Screenshots JEI's recipe view for every item our machine recipes make, in the headless test client (see the client-test skill).

Start the client at 1920x1080 on a 1920x1080 Xvfb :99 (the client-test skill, "JEI recipe screenshots"), join a world, then:

    python3 tools/client-test/jei_shots.py [--out build/jei-shots] [--only carbon_paste,...]

For each item it sends `/vrphoto jei void_reclaimer:<item>` through run/debug/commands.txt (as `quick.sh cmd` does), so JEI opens
the recipes that make that exact item (a name search took JEI's first match, which was another item for three of 26), saves one PNG
per item and writes index.html with all of them, so the recipes can be looked at one by one. A recipe that needs several pages shows
only its first. The window is 1920x1080; --center is where it clicks once to focus the game.
"""
import argparse
import html
import json
import os
import subprocess
import sys
import time

REPO = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'))
XT = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'xt.py')
RECIPES = os.path.join(REPO, 'src', 'generated', 'resources', 'data', 'void_reclaimer', 'recipe')
LANG = os.path.join(REPO, 'src', 'generated', 'resources', 'assets', 'void_reclaimer', 'lang', 'en_us.json')


def xt(*args):
    subprocess.run([sys.executable, '-I', XT, *map(str, args)], check=True)


GAME_LOG = os.path.join(REPO, 'run', 'logs', 'latest.log')


def jei_said(mark):
    """The game log's `[jei]` line since byte `mark`: "showing ..." when JEI opened, else why not."""
    try:
        with open(GAME_LOG, 'rb') as f:
            f.seek(mark)
            text = f.read().decode('utf-8', 'replace')
    except OSError:
        return ''
    lines = [line.split('[jei] ', 1)[1] for line in text.splitlines() if '[jei] ' in line]
    return lines[-1] if lines else ''


def log_size():
    return os.path.getsize(GAME_LOG) if os.path.exists(GAME_LOG) else 0


def command(line):
    """Sends one command as `quick.sh cmd` does, and waits until the game has taken it."""
    folder = os.path.join(REPO, 'run', 'debug')
    os.makedirs(folder, exist_ok=True)
    path = os.path.join(folder, 'commands.txt')
    with open(path, 'a', encoding='utf-8') as f:
        f.write(line + '\n')
    for _ in range(50):
        if not os.path.exists(path):
            return
        time.sleep(0.1)
    sys.exit('the game took no command: is it running, and in a world?')


def shot(path):
    subprocess.run(['import', '-window', 'root', path], check=True, env=dict(os.environ, DISPLAY=':99'))


def outputs():
    """item name (path) -> the recipes that make it, from the machine recipe files (not the Replicator's)."""
    found = {}
    for folder in ('create', 'freezing'):
        root = os.path.join(RECIPES, folder)
        for base, _, files in os.walk(root):
            for name in sorted(files):
                if not name.endswith('.json'):
                    continue
                with open(os.path.join(base, name), encoding='utf-8') as f:
                    recipe = json.load(f)
                for result in recipe.get('results', []):
                    if isinstance(result, dict) and 'amount' not in result and str(result.get('id', '')).startswith('void_reclaimer:'):
                        item = result['id'].split(':', 1)[1]
                        found.setdefault(item, []).append(os.path.relpath(os.path.join(base, name), root).replace('\\', '/'))
    return found


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument('--out', default=os.path.join(REPO, 'build', 'jei-shots'))
    p.add_argument('--only', help='comma-separated item names (carbon_paste,...)')
    p.add_argument('--center', default='960,540', help='x,y to click once to focus the game window')
    a = p.parse_args()
    with open(LANG, encoding='utf-8') as f:
        lang = json.load(f)
    items = outputs()
    if a.only:
        items = {k: v for k, v in items.items() if k in set(a.only.split(','))}
    os.makedirs(a.out, exist_ok=True)
    cx, cy = map(int, a.center.split(','))
    xt('click', cx, cy)
    time.sleep(1)
    rows = []
    for item in sorted(items):
        name = lang.get('item.void_reclaimer.' + item, item.replace('_', ' '))
        mark = log_size()
        command('/vrphoto jei void_reclaimer:' + item)
        time.sleep(2.5)
        said = jei_said(mark)
        if not said.startswith('showing'):
            # Nothing opened, so no shot and no Escape (it would open the pause menu): the index says why.
            print('%s: %s' % (item, said or 'the game said nothing'))
            rows.append((item, name, ['no shot: ' + (said or 'the game said nothing')]))
            continue
        path = os.path.join(a.out, item + '.png')
        shot(path)
        rows.append((item, name, items[item]))
        print('%s: %s' % (item, ', '.join(items[item])))
        xt('key', 'Escape')  # JEI closes, back to the game
        time.sleep(1.5)
    with open(os.path.join(a.out, 'index.html'), 'w', encoding='utf-8') as f:
        f.write('<!doctype html><meta charset="utf-8"><title>JEI recipe screenshots</title>'
                '<style>body{background:#111;color:#ddd;font:14px sans-serif}figure{margin:16px 0}img{max-width:100%}</style>')
        for item, name, recipes in rows:
            shown = not recipes[0].startswith('no shot: ')
            f.write('<figure><figcaption><b>%s</b> (%s): %s</figcaption>%s</figure>'
                    % (html.escape(name), item, html.escape(', '.join(recipes)), '<img src="%s.png">' % item if shown else ''))
    print('%d screenshots in %s' % (sum(1 for row in rows if not row[2][0].startswith('no shot: ')), a.out))


if __name__ == '__main__':
    main()
