"""Builds the art-needs page from docs/art/assets.csv: python3 tools/art/art_page.py OUT.html

The page lists every art row by section, with the Retro Diffusion commands that make a section's rows, what they cost and how
the results come into the mod. The commands are built here, in `commands`, and the page only prints them (it adds the
--model-style flag the reader picked). `selection` reads a command the way rd_generate.py does, so `check` can run every command
the page prints through the tool's own row filter and see that it picks exactly the rows the page counts for it. `render` runs
that check first, so a page whose command would pick too many or too few rows is never written; test_art_page.py runs it too.

Rebuild the page whenever docs/art/assets.csv changes (python3 tools/art/asset_list.py writes it), then publish the page.
"""
import argparse
import collections
import html
import json
import os
import re
import shlex
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import rd_generate as rd  # noqa: E402  (reads the CSV and gives each row its staging key)

TEMPLATE = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'art_page.html')
TEXTURES = 'src/main/resources/assets/void_reclaimer/textures/'
ASSETS = 'src/main/resources/assets/void_reclaimer/'

# The start of each row's prompt, which the page leaves out of the subject it shows.
ITEM = ('Minecraft item icon, 16x16 pixel art, transparent background, light from top-left, '
        'dark 1px outline, Create mod industrial style; ')
BLOCK = 'seamless tileable 16x16 Minecraft block texture, pixel art, Create mod style; '
BLOCK_FACE = '16x16 Minecraft block face texture, pixel art, Create mod style, not tiled; '

RG = 'python3 tools/art/rd_generate.py'
ONLY_NEEDED = ' --status placeholder --status missing'  # the rows still needing art: see needs()

# Per section: what it is, the output, how the result comes into the mod. (The commands are built by commands().)
META = {
    'Tools & modules': (
        'Item icons for tools, modules and parts you carry.',
        '16x16 PNG, transparent, in textures/item/',
        'Pick on the contact sheet, then <code>--promote ASSET=N</code>. Nothing else to do: the item model '
        'already points at the file.',
    ),
    'Body sections': (
        'Item icons for body sections (frames are built from these).',
        '16x16 PNG, transparent, in textures/item/',
        '<code>--promote ASSET=N</code>. The Shuttle and Titan sections are icons only: their 3D look is the '
        'whole model.',
    ),
    'Materials': (
        'Raw dusts, plates, ingots and other crafting materials.',
        '16x16 PNG, transparent, in textures/item/',
        '<code>--promote ASSET=N</code>.',
    ),
    'Unfinished (Sequenced Assembly)': (
        'Half-built items shown during Create sequenced assembly.',
        '16x16 PNG, transparent',
        'Generate from the finished icon so they match, then <code>--promote ASSET=N</code>.',
    ),
    'Fluid buckets': (
        'Bucket icons, one per fluid.',
        '16x16 PNG, vanilla bucket shape',
        '<code>--promote ASSET=N</code>. Only the contents change; the fluid tint is in code.',
    ),
    'Blocks': (
        'Block textures: tileable surfaces (rock, ores, hull plates) and single faces of machines.',
        "16x16 PNG; tileable rows use RD's tiling option",
        '<code>--promote ASSET=N</code>. Tileable rows must not show seams: check them in game on a wall of '
        'blocks.',
    ),
    'HUD & GUI': (
        'HUD bars, dust icons, GUI kit pieces, glyphs and the logo.',
        'Mixed sizes: each row gives its exact size',
        '<code>--promote ASSET=N</code>. Rows marked "code change needed" need a small change from me before they'
        ' show.',
    ),
    'Holo-displays': (
        'Surfaces the holo projector draws with.',
        '16x16 PNG, white and grey (tinted in code)',
        '<code>--promote ASSET=N</code>. The panel must keep its centre texel opaque white (a test checks it).',
    ),
    'Sky': (
        'The deep-space sun.',
        '64x64 PNG, transparent',
        '<code>--promote sun=N</code>, then a one-line code change from me.',
    ),
    'Body models (GeckoLib)': (
        '3D models of the body rigs, first-person rigs, sections and modules from art drop 1. Redo is optional.',
        '.bbmodel from RD 3D (Blocky or Blocky Lite), converted to GeckoLib',
        '<code>--promote KEY</code> (for example <code>drone_hull_section</code>) keeps our bone names and '
        'pivots, scales to fit and writes the texture with an empty accent mask.',
    ),
    'Body animations': (
        "The body rigs' animations: idle, thrust, brake, low power, tool work, rotor spin.",
        'Animations inside the RD .bbmodel',
        'By hand in Blockbench: keep the exact animation name and retarget to our bones (RD auto-rigs its own).',
    ),
    'Body skins (GeckoLib)': (
        'Base textures and accent masks for every body model.',
        'Same size as now (64x64, 128x128 for the Ship)',
        "Accent masks are painted in Blockbench: white where the player's accent colour shows.",
    ),
    'Missing module models': (
        'Modules that work but have no 3D model, so they are invisible on the body.',
        '.bbmodel, small (64x64 texture)',
        '<code>--promote ID_model</code> (for example <code>storm_scanner_model</code>). Bones: <code>ID</code> '
        'as root and <code>ID_mount</code> as the attach point. I check each in game.',
    ),
    'Entity and block models (GeckoLib)': (
        'Whole models drawn as one piece: the Titan, Shuttle, probe, launcher and placeholders.',
        '.bbmodel with its animations; texture size as listed',
        '<code>--promote-as entity/NAME --source art/rd/KEY/model.bbmodel</code> writes the model and converts '
        'its animations. Keep the listed animation names.',
    ),
    'Future phases': (
        'Art for blocks and effects not built yet.',
        'Per row',
        'Copied by hand once the block exists.',
    ),
}

KEEP = {
    'drone': 'idle, thrust, rotor_spin', 'mech': 'idle, thrust, module_work', 'ship': 'idle, thrust, brake',
    'titan (entity)': 'warp_cruise, bay_open', 'shuttle (entity)': 'engines_firing, hatch_open',
    'mining_probe (entity)': 'idle, thrust', 'mass_driver (entity)': 'idle, then launch when the launch gets its look',
    'station (entity)': 'none until it is used', 'mech_suit (entity)': 'trim to 3 when it becomes a body',
    'starship (entity)': 'ignite_prep, gear_cycle (test only)', 'spire_tower (entity)': 'idle, pulse (the Genesis Pulse)',
    'helm (block)': 'turn_180',
}

# A section the page gives no command: its rows are not run (the reason is shown instead).
NOTES = {
    'Body skins (GeckoLib)': 'no command: the base texture comes with each RD 3D model',
    'Future phases': 'No command yet: each row gets its target file when its block or entity is built, so run it then.',
}


def needs(status):
    """A row that still needs art: a placeholder, or missing (also when it says what it is missing)."""
    return status == 'placeholder' or status.startswith('missing')


def shell_quote(word):
    """A word the way the page prints it: bare when it is plain, otherwise in double quotes (q() in the template)."""
    return word if re.fullmatch(r'[A-Za-z0-9_./-]+', word) else '"' + re.sub(r'(["\\$`])', r'\\\1', word) + '"'


def commands(group=None):
    """The two commands the page prints for the whole list, or for one section: (every row, only the rows still needing art)."""
    every = RG + (' --group ' + shell_quote(group) if group else '')
    return every, every + ONLY_NEEDED


def pick_command(kind, keys):
    """The command the page builds for rows a reader ticked, one per kind (an icon and its model share an asset name)."""
    return RG + ' --method ' + kind + ''.join(' --asset ' + shell_quote(k) for k in keys)


def selection(rows, command):
    """The keys of the rows that `command` (an rd_generate.py command line) would run, by the tool's own filter."""
    words = shlex.split(command)
    if words[:2] != shlex.split(RG):
        raise ValueError('not an rd_generate.py command: ' + command)
    parser = argparse.ArgumentParser(add_help=False, exit_on_error=False)
    for flag in ('--status', '--group', '--asset', '--phase', '--method'):
        parser.add_argument(flag, action='append')
    parser.add_argument('--model-style')  # changes the price, not the rows
    parser.add_argument('--dry-run', action='store_true')
    try:
        args, rest = parser.parse_known_args(words[2:])
    except argparse.ArgumentError as e:
        raise ValueError('%s in: %s' % (e, command))
    if rest:
        raise ValueError('a flag the check does not know (%s) in: %s' % (' '.join(rest), command))
    args.limit = None
    return {r['key'] for r in rd.selected(rows, args)}


def priced(row, style, limits):
    """(offline price, job kinds) of a row as rd_generate would run it with defaults; (None, []) for hand work."""
    m = row['method']
    kinds = [k for k, v in {'image': m.startswith('RD image'), '3d': '3D blocky' in m, 'anim': m == 'RD 3D animate'}.items() if v]
    if not kinds:
        return None, []
    args = argparse.Namespace(image_tier='plus', no_style=False, variants=4, model_variants=1, model_size=None,
                              model_style=style, restyle=False, tile_variation=False)
    jobs = rd.jobs_for(row, args, limits)
    for j in jobs:  # the tool prices animations at Lite's rate when --model-style blocky_lite is given
        if j['kind'] == 'animate' and style == 'blocky_lite':
            j['style'] = rd.MODEL_STYLES['blocky_lite']
    return round(sum(rd.offline_price(j) for j in jobs), 2), kinds


def table(rows):
    """One record per row for the page: group, asset, key, status, phase, method, size, tileable, file, prompt, notes, prices, kinds."""
    limits = dict(rd.STYLE_LIMITS)
    data = []
    for r in rows:
        p = r['prompt']
        for pre in (ITEM, BLOCK, BLOCK_FACE):
            p = p.replace(pre, '')
        f = r['file'].replace(TEXTURES, '') or r['model'].replace(ASSETS, '')
        c, kinds = priced(r, 'blocky', limits)
        cl, _ = priced(r, 'blocky_lite', limits)
        data.append(dict(g=r['group'], a=r['asset'], k=r['key'], s=r['status'], ph=r['phase'], m=r['method'], z=r['size'],
                         t=r['tileable'], f=f, p=p, n=r['notes'], c=c, cl=cl, kd=kinds))
    return data


def sections(data):
    """The sections in list order, each with the two commands the page prints for it (none when it is not run)."""
    groups = []
    for g in dict.fromkeys(d['g'] for d in data):
        jobs = [d for d in data if d['g'] == g and d['kd']]
        run = bool(jobs) and g not in NOTES
        every, only_needed = commands(g) if run else ('', '')
        groups.append(dict(name=g, what=META[g][0], out=META[g][1], imp=META[g][2], note=NOTES.get(g, ''), run=run,
                           all=every, need=only_needed))
    return groups


def mismatches(rows, data, groups):
    """What is wrong with the commands the page prints: one line for each that picks other rows than the page counts for it."""
    problems = []

    def expect(label, command, want):
        got = selection(rows, command)
        if got != want:
            problems.append('%s: `%s` picks %d rows, the page counts %d (extra: %s; missing: %s)' % (
                label, command, len(got), len(want), ', '.join(sorted(got - want)[:5]) or 'none',
                ', '.join(sorted(want - got)[:5]) or 'none'))

    jobs = [d for d in data if d['kd']]
    every, only_needed = commands()
    expect('whole list', every, {d['k'] for d in jobs})
    expect('whole list, still needing art', only_needed, {d['k'] for d in jobs if needs(d['s'])})
    for g in groups:
        if not g['run']:
            continue
        mine = [d for d in jobs if d['g'] == g['name']]
        if (g['all'], g['need']) != commands(g['name']):
            problems.append('%s: the commands in the page data are not commands(%r)' % (g['name'], g['name']))
        expect(g['name'], g['all'], {d['k'] for d in mine})
        expect(g['name'] + ', still needing art', g['need'], {d['k'] for d in mine if needs(d['s'])})
        for d in mine:  # a ticked row: its kind and its key pick it and nothing else
            for kind in d['kd']:
                expect('row ' + d['k'] + ' (' + kind + ')', pick_command(kind, [d['k']]), {d['k']})
    return problems


def check(rows, data, groups):
    problems = mismatches(rows, data, groups)
    if problems:
        raise ValueError('the art page would print commands that pick the wrong rows:\n  ' + '\n  '.join(problems))


def dumps(value):
    return json.dumps(value, separators=(',', ':')).replace('</', '<\\/')


def animations(rows):
    """The table of what each model has now and the few it should keep, as <tr> lines."""
    body = collections.OrderedDict()
    for r in rows:
        if r['group'] == 'Body animations':
            rig = os.path.basename(r['model']).split('.')[0]
            body.setdefault(rig, []).append(r['asset'].split('.')[-1])
    ent = collections.OrderedDict()
    for r in rows:
        if r['group'] == 'Entity and block models (GeckoLib)':
            names = r['notes'].split('Animations: ')[-1].rstrip('.')
            ent[r['asset']] = [] if names == 'none' else names.split(', ')
    trs = []
    for name, has in list((k + ' (body rig)', v) for k, v in body.items()) + list(ent.items()):
        key = name.replace(' (body rig)', '')
        trs.append('<tr><td>%s</td><td>%s</td><td>%s</td></tr>' % (
            html.escape(name), html.escape(', '.join(has) or 'none'), html.escape(KEEP.get(key, 'none'))))
    trs.append('<tr><td>Modules (28 missing models)</td><td>none</td><td>none: modules are static parts</td></tr>')
    trs.append('<tr><td>Helper drone (own model, later)</td><td>uses the probe&#39;s</td><td>fly, carry</td></tr>')
    return '\n'.join(trs)


def render(rows):
    """(the page, a summary line) for the rows of the list; raises ValueError when a command would pick the wrong rows."""
    data = table(rows)
    groups = sections(data)
    check(rows, data, groups)
    every, only_needed = commands()
    with open(TEMPLATE) as f:
        page = f.read()
    page = page.replace('__DATA__', dumps(data)).replace('__GROUPS__', dumps(groups))
    page = page.replace('__COMMANDS__', dumps(dict(all=every, need=only_needed))).replace('__TOTAL__', str(len(data)))
    page = page.replace('__ANIMS__', animations(rows))
    counts = collections.Counter(d['s'] for d in data)
    return page, '%d %s all blocky $%.2f lite $%.2f' % (
        len(data), dict(counts), sum(d['c'] or 0 for d in data), sum(d['cl'] or 0 for d in data))


def main(argv):
    if len(argv) != 1:
        print('usage: python3 tools/art/art_page.py OUT.html')
        return 2
    try:
        page, summary = render(rd.load_rows())
    except ValueError as e:
        print(e)
        return 1
    with open(argv[0], 'w') as f:
        f.write(page)
    print(summary)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
