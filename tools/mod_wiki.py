#!/usr/bin/env python3
"""mod_wiki.py: Reclaimer's Handbook, the players' wiki, read from the repo (docs/wiki/README.md is the plan).

  python3 tools/mod_wiki.py               the counts: entries, with a picture, with a recipe, hidden, per section
  python3 tools/mod_wiki.py --check       fail when a block or item in the lang has no entry and no line in docs/wiki/hidden.txt,
                                          when a required or optional mod in neoforge.mods.toml has no entry in docs/wiki/mods.md
                                          (or mods.md names one that is not there, or says required for an optional one),
                                          when a section has no intro in docs/wiki/ or its intro is still a "Placeholder:" line,
                                          when a hidden.txt line gives no reason, when an entry shows no way to get it and has no line
                                          in docs/wiki/sources.txt or hidden.txt, when sources.txt names an id with no entry,
                                          or when story reaches the page: a hidden key's text, or a hidden.txt story word in an intro,
                                          mods.md, sources.txt or the page
  python3 tools/mod_wiki.py --html OUT    one self-contained HTML page (every picture in one inlined sprite sheet), outside the repo or under build/

Every block and item in the lang file gets an entry: its picture, its name, its tooltip, how to get it, the milestone that opens it
and what it is used in. The recipes come from tools/progression.py's model. Everything is sorted, so the same repo gives the same page.
"""
import argparse
import base64
import glob
import html
import io
import json
import os
import re
import sys
from collections import defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import cc_wiki  # noqa: E402
import progression as prog  # noqa: E402

ROOT = prog.ROOT
DATA = prog.DATA
NS = 'void_reclaimer'
WIKI = os.path.join(ROOT, 'docs/wiki')
ASSETS = ('src/main/resources/assets', 'src/generated/resources/assets')
CC_WIKI_URL = 'https://claude.ai/artifact/Kh4UXunmr61ANo7dHSibZS'
TITLE = "Reclaimer's Handbook"
# The sections in the order of play: id, title, intro file in docs/wiki/.
SECTIONS = [('start', 'Getting started', 'start.md'), ('progression', 'Progression', 'progression.md'),
            ('body', 'Body and parts', 'body.md'), ('replicator', 'Replicator and tools', 'replicator.md'),
            ('machines', 'Machines and materials', 'machines.md'), ('ships', 'Ships and stations', 'ships.md'),
            ('hud', 'The HUD and waypoints', 'hud.md'), ('computers', 'Computers', 'computers.md'),
            ('mods', 'The other mods', 'mods.md'), ('index', 'Index A-Z', 'index.md')]
SHIP_WORDS = ('hull', 'helm', 'dock', 'hatch', 'door', 'viewport', 'station', 'vessel', 'thruster', 'clamp', 'deck_grating', 'airship',
              'railgun', 'relay', 'anchor', 'jump_drive', 'plating', 'cargo', 'lamp', 'light_strip', 'nav_light', 'gyro', 'portal', 'launch', 'probe')
TEXTURE_KEYS = ('layer0', 'front', 'face', 'all', 'side', 'panel', 'end', 'pane', 'cross', 'top', 'particle')
STATIONS = {'crafting_shaped': 'Crafting table', 'crafting_shapeless': 'Crafting table', 'stonecutting': 'Stonecutter', 'fabricating': 'Fabricator'}
# A section intro that still starts with this is unwritten; --check refuses it.
PLACEHOLDER = 'Placeholder:'
# The mod list: the generated neoforge.mods.toml is this template with the versions filled in, so its modIds and types are read here,
# where they are literal and always current. Minecraft and NeoForge are the game itself, not other mods.
MODS_TOML = os.path.join(ROOT, 'src/main/templates/META-INF/neoforge.mods.toml')
PLATFORM = ('minecraft', 'neoforge')
CELL = 32  # a picture's size on the page, in pixels
SHEET_COLUMNS = 32
WORD = 'word:'  # a hidden.txt line that names a story word
# A hidden key's text this long is story wherever it is found; a shorter one (a codex title such as "Helm") is only a name, and
# the story words catch a short one that is story. A left-out block or item's name counts at any length.
LEAK_WORDS = 3
# Progression ends here when the milestones past the Atmospheric Portal are hidden: the endgame is this one line.
BEYOND = ('The Atmospheric Portal', 'It leads somewhere new.')
LOOT = {'asteroid': 'asteroid ice-cave caches', 'black_hole': 'black holes', 'relic': 'wrecks', 'tribute': 'tributes'}


def lang_ids(lang):
    """Every block and item of ours in the lang: id -> 'item' or 'block'."""
    out = {}
    for key in lang:
        parts = key.split('.')
        if len(parts) == 3 and parts[0] in ('item', 'block') and parts[1] == NS:
            out[parts[2]] = parts[0]
    return dict(sorted(out.items()))


def load_hidden(path=None):
    """docs/wiki/hidden.txt: one lang key prefix or id a line, then '# why'. Returns [(what, why)]."""
    path = path or os.path.join(WIKI, 'hidden.txt')
    rows = []
    if os.path.exists(path):
        with open(path) as file:
            for line in file:
                if line.strip() and not line.lstrip().startswith('#'):
                    what, _, why = line.partition('#')
                    rows.append((what.strip(), why.strip()))
    return rows


def load_sources(path=None):
    """docs/wiki/sources.txt: 'namespace:id  how to get it' a line, for what no recipe or loot table makes. Returns {id: text}."""
    path = path or os.path.join(WIKI, 'sources.txt')
    rows = {}
    if os.path.exists(path):
        with open(path) as file:
            for line in file:
                if line.strip() and not line.lstrip().startswith('#'):
                    what, _, text = line.strip().partition(' ')
                    rows[what.removeprefix(NS + ':')] = text.strip()
    return rows


def mod_dependencies(path=None):
    """The other mods in neoforge.mods.toml's dependencies: modId -> 'required' or 'optional' (Minecraft and NeoForge left out)."""
    with open(path or MODS_TOML) as file:
        text = file.read()
    out = {}
    for block in re.split(r'^\[\[dependencies\.', text, flags=re.M)[1:]:
        mod = re.search(r'^\s*modId\s*=\s*"([^"]+)"', block, re.M)
        kind = re.search(r'^\s*type\s*=\s*"([^"]+)"', block, re.M)
        if mod and kind and mod.group(1) not in PLATFORM and kind.group(1) in ('required', 'optional'):
            out[mod.group(1)] = kind.group(1)
    return dict(sorted(out.items()))


def load_mods(path=None):
    """docs/wiki/mods.md: the intro, then one '## Display name' a mod with 'id:', 'needed:' and an optional 'link:' line, then its
    text. Returns (intro markdown, [dict(name, id, needed, link, text)])."""
    path = path or os.path.join(WIKI, 'mods.md')
    if not os.path.exists(path):
        return '', []
    with open(path) as file:
        chunks = re.split(r'^## ', file.read(), flags=re.M)
    mods = []
    for chunk in chunks[1:]:
        name, _, rest = chunk.partition('\n')
        mod, text = dict(name=name.strip(), id=None, needed=None, link=None), []
        for line in rest.splitlines():
            field = re.match(r'(id|needed|link):\s*(\S+)\s*$', line)
            if field and not text:
                mod[field.group(1)] = field.group(2)
            elif line.strip():
                text.append(line.strip())
        mods.append(dict(mod, text=' '.join(text)))
    return chunks[0], mods


def mods_html(mods):
    out = []
    for mod in mods:
        page = (f'<p>Its own page: <a href="{html.escape(mod["link"])}">{html.escape(mod["link"])}</a></p>' if mod['link']
                else '<p class="muted">No link: search for it by name on CurseForge or Modrinth.</p>')
        out.append(f'<section class="s e" id="mod-{html.escape(mod["id"] or "")}"><h3>{html.escape(mod["name"])} '
                   f'<span class="muted">{html.escape(mod["needed"] or "")}</span></h3><p>{html.escape(mod["text"])}</p>{page}</section>')
    return ''.join(out)


def check_mods(deps, mods):
    """The other mods: each dependency in neoforge.mods.toml has one entry in docs/wiki/mods.md, saying required or optional as the
    toml does, and mods.md names no mod outside it."""
    problems, named = [], {}
    for mod in mods:
        if not mod['id'] or not mod['needed'] or not mod['text']:
            problems.append(f'docs/wiki/mods.md: "{mod["name"]}" needs an "id:" line, a "needed:" line and a line on what it is for')
            continue
        if mod['id'] in named:
            problems.append(f'docs/wiki/mods.md: {mod["id"]} has two entries')
        named[mod['id']] = mod
        if mod['id'] not in deps:
            problems.append(f'docs/wiki/mods.md: {mod["id"]} is not a required or optional dependency in neoforge.mods.toml')
        elif mod['needed'] != deps[mod['id']]:
            problems.append(f'docs/wiki/mods.md: {mod["id"]} says {mod["needed"]}, neoforge.mods.toml says {deps[mod["id"]]}')
        if mod['link'] and not mod['link'].startswith(('https://', 'http://')):
            problems.append(f'docs/wiki/mods.md: {mod["id"]}\'s link is not a web address')
    problems += [f'{kind} mod {mod_id} in neoforge.mods.toml has no entry in docs/wiki/mods.md' for mod_id, kind in deps.items()
                 if mod_id not in named]
    return problems


def is_hidden(key, hidden):
    """A lang key is hidden when a hidden.txt line is a prefix of it, or names the id it belongs to (an id line, or a !id one)."""
    parts = key.split('.')
    return any(not what.startswith(WORD) and (key.startswith(what) or (len(parts) >= 3 and parts[1] == NS and parts[2] == what.lstrip('!')))
               for what, _ in hidden)


def left_out(hidden):
    """The ids a '!id' line leaves out whole: no entry, no name, no recipe that makes or takes them."""
    return {what[1:] for what, _ in hidden if what.startswith('!')}


def story_words(hidden):
    """The 'word: X' lines: words no intro, mods.md, sources.txt or page may hold."""
    return [what[len(WORD):].strip() for what, _ in hidden if what.startswith(WORD)]


def milestone_shown(milestone, hidden):
    return not is_hidden(f'milestone.{NS}.{milestone}', hidden)


def tags():
    """Item tags of every namespace in the generated data, one level deep: '#ns:path' -> [ids]."""
    out = defaultdict(list)
    for path in sorted(glob.glob(os.path.join(ROOT, 'src/generated/resources/data/*/tags/item/**/*.json'), recursive=True)):
        rel = os.path.relpath(path, os.path.join(ROOT, 'src/generated/resources/data')).split(os.sep)
        name = '#' + rel[0] + ':' + '/'.join(rel[3:])[:-5]
        with open(path) as file:
            for value in json.load(file).get('values', []):
                value = value.get('id') if isinstance(value, dict) else value
                if value and not value.startswith('#'):
                    out[name].append(value)
    return out


def recipes(lang):
    """Every recipe that makes or takes one of ours: dict(id, how, inp, out, count, ms, price, sec, heat). Create and the custom
    machines come from progression.machine_rows, the Replicator's price and milestone from progression.replicator_rows."""
    rows = [dict(id=r['id'], how=r['m'], inp=r['inp'], out=r['out'], count=1, ms=None, price=None, sec=None, heat=r['heat'])
            for r in prog.machine_rows()]
    priced = {r['id']: r for r in prog.replicator_rows(lang)}
    for folder in ('replicator', 'fabricator', 'hull'):
        for path in sorted(glob.glob(os.path.join(DATA, 'recipe', folder, '*.json'))):
            with open(path) as file:
                recipe = json.load(file)
            if any(c.get('key') == 'shellPrices' and c.get('value') != 'parts' for c in recipe.get('neoforge:conditions') or []):
                continue
            recipe_id, kind = os.path.basename(path)[:-5], recipe['type'].split(':')[1]
            inputs = []
            for field in ('inputs', 'ingredients', 'ingredient', 'key'):
                prog.walk(recipe.get(field), inputs)
            results = recipe.get('results') or [recipe['result']]
            row = dict(id=recipe_id, how='Replicator' if folder == 'replicator' else STATIONS.get(kind, prog.title(kind)),
                       inp=list(dict.fromkeys(inputs)), out=[r['id'] for r in results], count=results[0].get('count', 1),
                       ms=recipe['milestone'].split(':')[1] if 'milestone' in recipe else None, price=None, sec=None, heat=None)
            if folder == 'replicator' and recipe_id in priced:
                row.update(price=priced[recipe_id]['cost'], sec=priced[recipe_id]['sec'], cat=priced[recipe_id]['cat'])
            elif 'cost' in recipe:
                row.update(price=[int(recipe['cost'].get(NS + ':' + kind, 0)) for kind in prog.DUST], sec=recipe.get('ticks', 0) // 20)
            rows.append(row)
    return rows


def loot_sources():
    """Where each of our items drops, from the loot tables that are not a block's own: id -> sorted places."""
    out = defaultdict(set)
    for path in glob.glob(os.path.join(DATA, 'loot_table', '**', '*.json'), recursive=True):
        folder = os.path.relpath(path, os.path.join(DATA, 'loot_table')).split(os.sep)[0]
        if folder == 'blocks':
            continue
        with open(path) as file:
            for item in re.findall(r'"name":\s*"' + NS + r':([a-z0-9_]+)"', file.read()):
                out[item].add(LOOT.get(folder, prog.title(folder)))
    return {k: sorted(v) for k, v in out.items()}


def texture_path(model_ref, seen=None):
    """A model reference such as 'void_reclaimer:block/hull_plating' -> the PNG its item or block shows, or None."""
    seen = seen if seen is not None else set()
    if ':' not in model_ref or model_ref in seen:
        return None
    seen.add(model_ref)
    namespace, path = model_ref.split(':', 1)
    model = None
    for base in ASSETS:
        candidate = os.path.join(ROOT, base, namespace, 'models', path + '.json')
        if os.path.exists(candidate):
            with open(candidate) as file:
                model = json.load(file)
            break
    if model is None:
        return None
    textures = model.get('textures', {})
    for key in TEXTURE_KEYS:
        ref = textures.get(key)
        while ref and ref.startswith('#'):
            ref = textures.get(ref[1:])
        if ref:
            ref = ref if ':' in ref else 'minecraft:' + ref
            tns, tpath = ref.split(':', 1)
            for base in ASSETS:
                png = os.path.join(ROOT, base, tns, 'textures', tpath + '.png')
                if os.path.exists(png):
                    return png
    parent = model.get('parent')
    return texture_path(parent, seen) if parent and parent.startswith(NS + ':') else None


def picture(item_id):
    """The PNG of the entry's picture, or None: the item model's layer0, or its block model's face."""
    return texture_path(f'{NS}:item/{item_id}')


def cell(png):
    """One picture as a CELL x CELL image, drawn as the browser drew a lone <img> with object-fit:cover and object-position:top: the
    shorter side fills the cell, pixel for pixel (nearest), the top kept (an animated strip shows its first frame), the sides centred."""
    from PIL import Image
    with Image.open(png) as image:
        image = image.convert('RGBA')
    scale = CELL / min(image.size)
    width, height = max(CELL, round(image.width * scale)), max(CELL, round(image.height * scale))
    image = image.resize((width, height), Image.NEAREST)
    left = (width - CELL) // 2
    return image.crop((left, 0, left + CELL, CELL))


def sprite_sheet(pngs):
    """Every picture in one PNG, inlined once as a data URI, so the page stays one file with a handful of data URIs, not hundreds:
    returns (data URI or None, {png: (x, y)}), the same pictures giving the same sheet."""
    from PIL import Image
    pngs = sorted(set(pngs))
    if not pngs:
        return None, {}
    rows = (len(pngs) + SHEET_COLUMNS - 1) // SHEET_COLUMNS
    sheet = Image.new('RGBA', (CELL * min(len(pngs), SHEET_COLUMNS), CELL * rows), (0, 0, 0, 0))
    cells = {}
    for n, png in enumerate(pngs):
        cells[png] = (CELL * (n % SHEET_COLUMNS), CELL * (n // SHEET_COLUMNS))
        sheet.paste(cell(png), cells[png])
    data = io.BytesIO()
    sheet.save(data, 'PNG', optimize=True)
    return 'data:image/png;base64,' + base64.b64encode(data.getvalue()).decode(), cells


def section_of(item_id, kind, made, desc, facts):
    """Where an entry goes: the HUD, then body parts (the Replicator's parts and modules tabs, the part facts, shells), computers
    (a tooltip naming CC: Tweaked), ships (id words), the Replicator's other work; the rest is a machine or a material."""
    cats = {r.get('cat') for r in made if r['how'] == 'Replicator'}
    if 'hud' in item_id:
        return 'hud'
    if cats & {'parts', 'modules'} or item_id in facts or item_id.endswith('_shell') or item_id == 'body_blueprint':
        return 'body'
    if 'CC: Tweaked' in (desc or '') or (desc or '').startswith('For computers'):
        return 'computers'
    if any(word in item_id for word in SHIP_WORDS):
        return 'ships'
    if cats & {'tools', 'materials'} or (cats and kind == 'item'):
        return 'replicator'
    return 'machines'


def model(lang=None, hidden=None, sources=None):
    lang = lang or prog.load_lang()
    hidden = load_hidden() if hidden is None else hidden
    sources = load_sources() if sources is None else sources
    rows, drops, tagged, facts = recipes(lang), loot_sources(), tags(), prog.part_facts()
    ids, left = lang_ids(lang), left_out(hidden)
    gone = {NS + ':' + i for i in left} | {'fluid:' + NS + ':' + i for i in left}
    rows = [r for r in rows if not gone & set(r['inp'] + r['out'])]
    used = defaultdict(set)
    for row in rows:
        for item in row['inp']:
            for member in tagged.get(item, [item]):
                if member.startswith(NS + ':'):
                    used[member.split(':')[1]].update(o.replace('fluid:', '') for o in row['out'])
    fluids = defaultdict(list)
    for row in rows:
        for out in row['out']:
            if out.startswith('fluid:' + NS + ':'):
                fluids[out.split(':')[2]].append(row)
    entries = {}
    for item_id, kind in ids.items():
        if item_id in left:
            continue
        key = f'{kind}.{NS}.{item_id}'
        secret = is_hidden(key, hidden)
        made = [r for r in rows if NS + ':' + item_id in r['out']]
        desc = None if secret or is_hidden(key + '.tooltip', hidden) else lang.get(key + '.tooltip')
        other = []
        if item_id.endswith('_bucket') and item_id[:-7] in fluids:
            made += fluids[item_id[:-7]]
            other.append(f'Fill a bucket with {html.escape(prog.name_of(lang, NS + ":" + item_id[:-7]))}.')
        if item_id.startswith('incomplete_'):
            other.append(f'The half-made item in the Sequenced Assembly of {link(NS + ":" + item_id[11:], ids, lang)}.')
        if item_id in drops:
            other.append('Found in ' + ', '.join(drops[item_id]) + '.')
        if item_id.startswith(('asteroid_', 'rich_asteroid_')):
            other.append('Found on asteroids; mine it with a drill.')
        if item_id.startswith('wreck_'):
            other.append('Found in wrecks.')
        if item_id in sources:
            other.append(html.escape(sources[item_id]))
        entries[item_id] = dict(id=item_id, kind=kind, name=lang[key], desc=desc, hidden=secret, made=made, other=other,
                                ms=sorted({r['ms'] for r in made if r['ms'] and milestone_shown(r['ms'], hidden)},
                                          key=lambda m: prog.ORDER.index(m) if m in prog.ORDER else 99),
                                used=sorted(used.get(item_id, ())), section=section_of(item_id, kind, made, lang.get(key + '.tooltip'), facts),
                                pic=picture(item_id))
    sheet, cells = sprite_sheet(e['pic'] for e in entries.values() if e['pic'])
    return dict(lang=lang, entries=entries, ids=ids, hidden=hidden, rows=rows, sources=sources, deps=mod_dependencies(), sheet=sheet,
                cells=cells)


def link(item, ids, lang):
    item = item.replace('fluid:', '')
    name = html.escape(prog.name_of(lang, item))
    if item.startswith(NS + ':') and item.split(':')[1] in ids:
        return f'<a href="#e-{item.split(":")[1]}">{name}</a>'
    return name


def milestone_title(lang, milestone):
    return lang.get(f'milestone.{NS}.{milestone}') or prog.milestone_name(milestone)


def milestone_link(m, milestone):
    return f'<a href="#ms-{milestone}">{html.escape(milestone_title(m["lang"], milestone))}</a>'


def price(row):
    dust = ', '.join(f'{n} {kind.title()}' for n, kind in zip(row['price'] or [], prog.DUST) if n)
    return (dust + ' dust' if dust else '') + (f', {row["sec"]} s' if row['sec'] else '')


def source(m, row):
    takes = ', '.join(link(i, m['ids'], m['lang']) for i in row['inp'])
    parts = [f'<b>{html.escape(row["how"])}</b>']
    if row['count'] and row['count'] > 1:
        parts.append(f'makes {row["count"]}')
    if takes:
        parts.append('from ' + takes)
    if row['price']:
        parts.append(price(row))
    if row['heat']:
        parts.append(html.escape(row['heat']))
    return '; '.join(parts)


def entry_html(m, e):
    x, y = m['cells'].get(e['pic'], (None, None)) if e['pic'] else (None, None)
    pic = f'<i class="pic" style="background-position:-{x}px -{y}px"></i>' if x is not None else '<span class="nopic"></span>'
    out = [f'<section class="s e" id="e-{e["id"]}"><h3>{pic}{html.escape(e["name"])} <span class="muted">{e["kind"]}</span></h3>']
    if e['hidden']:
        return out[0] + '</section>'
    if e['desc']:
        out.append(f'<p>{html.escape(e["desc"])}</p>')
    got = [source(m, r) for r in e['made']] + e['other']
    out.append('<p><b>How to get it:</b> ' + ('</p><p class="ind">'.join(got) if got else 'no recipe makes it.') + '</p>')
    if e['ms']:
        out.append('<p><b>Opens at:</b> ' + ', '.join(milestone_link(m, ms) for ms in e['ms']) + '</p>')
    if e['used']:
        out.append('<p><b>Used in:</b> ' + ', '.join(link(i, m['ids'], m['lang']) for i in e['used']) + '</p>')
    return ''.join(out) + '</section>'


def intro(name, wiki=None):
    path = os.path.join(wiki or WIKI, name)
    if not os.path.exists(path):
        return ''
    if name == 'mods.md':
        text, mods = load_mods(path)
        return cc_wiki.markdown(re.sub(r'^# .*\n', '', text), 'in-') + mods_html(mods)
    with open(path) as file:
        return cc_wiki.markdown(re.sub(r'^# .*\n', '', file.read()), 'in-')


def progression_html(m):
    opens = defaultdict(list)
    for e in m['entries'].values():
        for ms in e['ms']:
            opens[ms].append(e)
    out = []
    for step, ms in enumerate(prog.ORDER, 1):
        if not milestone_shown(ms, m['hidden']):
            out.append(f'<section class="s" id="ms-beyond"><h3>{step}. {html.escape(BEYOND[0])}</h3>'
                       f'<p>{html.escape(BEYOND[1])}</p></section>')
            break
        hint_key = f'milestone.{NS}.{ms}.hint'
        hint = '' if is_hidden(hint_key, m['hidden']) else m['lang'].get(hint_key, '')
        names = ', '.join(f'<a href="#e-{e["id"]}">{html.escape(e["name"])}</a>' for e in sorted(opens[ms], key=lambda e: e['name']))
        out.append(f'<section class="s" id="ms-{ms}"><h3>{step}. {html.escape(milestone_title(m["lang"], ms))}'
                   f'{"" if ms in prog.REACHABLE else " <span class=muted>(not yet in survival)</span>"}</h3>'
                   + (f'<p>{html.escape(hint)}</p>' if hint else '') + (f'<p><b>Opens:</b> {names}</p>' if names else '') + '</section>')
    return ''.join(out)


STYLE = cc_wiki.STYLE + """
.e h3 .pic,.e h3 .nopic{width:32px;height:32px;image-rendering:pixelated;vertical-align:middle;margin-right:8px;display:inline-block}
.e h3 .pic{background-repeat:no-repeat}
.e p{margin:4px 0}.e p.ind{margin-left:1.5em}.az{columns:3 220px}.az li{break-inside:avoid}
"""
SEARCH = ("Reclaimer's Handbook: a searchable players' wiki for the Void Reclaimer Minecraft mod: every block and item with its picture, "
          'how to get it, the milestone that opens it and what it is used in, section by section in the order of play. '
          "A dark contents menu beside plain documentation, like a mod's wiki.")


def sheet_style(m):
    return f'.e h3 .pic{{background-image:url({m["sheet"]})}}' if m.get('sheet') else ''


def html_page(m, wiki=None):
    nav, parts = [], []
    by_section = defaultdict(list)
    for e in sorted(m['entries'].values(), key=lambda e: e['name'].lower()):
        by_section[e['section']].append(e)
    for sid, title, intro_file in SECTIONS:
        body = intro(intro_file, wiki)
        if sid == 'progression':
            body += progression_html(m)
        elif sid == 'computers':
            body += f'<p>Every computer function is in the <a href="{CC_WIKI_URL}">CC: Tweaked wiki</a>.</p>'
        elif sid == 'index':
            body += '<ul class="az">' + ''.join(f'<li class="s"><a href="#e-{e["id"]}">{html.escape(e["name"])}</a></li>'
                                                for e in sorted(m['entries'].values(), key=lambda e: e['name'].lower())) + '</ul>'
        body += ''.join(entry_html(m, e) for e in by_section.get(sid, []))
        nav.append(f'<a href="#{sid}">{html.escape(title)}</a>')
        parts.append(f'<h2 id="{sid}">{html.escape(title)}</h2>\n{body}')
    return ('<!DOCTYPE html>\n<html lang="en"><head><meta charset="utf-8">' f'<title>{html.escape(TITLE, quote=False)}</title>'
            f'<meta name="claude:search" content="{html.escape(SEARCH)}">'
            '<meta name="viewport" content="width=device-width, initial-scale=1">'
            f'<style>{STYLE}{sheet_style(m)}</style></head><body><nav><div class="bar"><b>{html.escape(TITLE, quote=False)}</b>'
            '<input id="q" placeholder="Search" type="search" aria-label="Search">'
            '<button id="menu" type="button" aria-expanded="false" aria-controls="links">Contents</button></div><div id="links">'
            + '\n'.join(nav) + f'</div></nav><main><h1>{html.escape(TITLE, quote=False)}</h1>' + cc_wiki.wrap_tables('\n'.join(parts)) +
            f'</main><script>{cc_wiki.SCRIPT}</script></body></html>\n')


def check(m, wiki=None):
    """What is wrong, as lines: an id with no entry and no hidden line, a section with no intro, a hidden line with no reason."""
    wiki = wiki or WIKI
    problems = [f'{kind} {NS}:{item_id} has no entry and no line in docs/wiki/hidden.txt'
                for item_id, kind in m['ids'].items() if item_id not in m['entries'] and item_id not in left_out(m['hidden'])]
    problems += [f'section "{title}" has no intro: write docs/wiki/{name}' for _sid, title, name in SECTIONS
                 if not os.path.exists(os.path.join(wiki, name))]
    for _sid, title, name in SECTIONS:
        path = os.path.join(wiki, name)
        if os.path.exists(path):
            with open(path) as file:
                if any(line.startswith(PLACEHOLDER) for line in file):
                    problems.append(f'section "{title}": docs/wiki/{name} is still a placeholder: write its intro')
    problems += [f'docs/wiki/hidden.txt: "{what}" gives no reason (add "# why")' for what, why in m['hidden'] if not why]
    problems += [f'{e["kind"]} {NS}:{e["id"]} shows no way to get it: add a line to docs/wiki/sources.txt (or hidden.txt)'
                 for e in m['entries'].values() if not e['made'] and not e['other'] and not e['hidden']]
    problems += [f'docs/wiki/sources.txt: {NS}:{item_id} has no entry' for item_id in m.get('sources', {}) if item_id not in m['entries']]
    problems += check_mods(m.get('deps', {}), load_mods(os.path.join(wiki, 'mods.md'))[1])
    problems += leaks(m, html_page(m, wiki), wiki)
    return problems


def page_text(page):
    """What a reader sees of the page: the text of <main>, tags dropped, entities read."""
    main = page[page.find('<main>'):page.find('</main>')]
    return html.unescape(re.sub(r'<[^>]+>', ' ', main))


def leaks(m, page, wiki=None):
    """Story on the page: the text of a hidden lang key (a shown entry's own name aside), or a story word in a hand-written file or on
    the page."""
    wiki, problems, text = wiki or WIKI, [], page_text(page)
    names = {f'{e["kind"]}.{NS}.{e["id"]}' for e in m['entries'].values()}
    out = left_out(m['hidden'])
    for key, value in sorted(m['lang'].items()):
        parts = key.split('.')
        story = is_hidden(key, m['hidden']) or (len(parts) >= 3 and parts[1] == NS and parts[2] in out)
        long_enough = len(value.split()) >= LEAK_WORDS or (len(parts) == 3 and parts[2] in out)
        if story and key not in names and long_enough and value.strip() in text:
            problems.append(f'the page holds the text of hidden key {key}: "{value.strip()[:60]}"')
    files = sorted(name for name in os.listdir(wiki) if name.endswith('.md') and name != 'README.md') + ['sources.txt']
    for word in story_words(m['hidden']):
        pattern = re.compile(r'(?<![A-Za-z])' + re.escape(word), re.I)
        for name in files:
            path = os.path.join(wiki, name)
            if os.path.exists(path):
                with open(path) as file:
                    if pattern.search(file.read()):
                        problems.append(f'docs/wiki/{name}: story word "{word}"')
        found = pattern.search(text)
        if found:
            problems.append(f'the page: story word "{word}" in "...{text[max(0, found.start() - 40):found.end() + 40].strip()}..."')
    return problems


def counts(m):
    entries = list(m['entries'].values())
    out = {'entries': len(entries), 'items': sum(e['kind'] == 'item' for e in entries), 'blocks': sum(e['kind'] == 'block' for e in entries),
           'with a picture': sum(bool(e['pic']) for e in entries), 'with a recipe': sum(bool(e['made']) for e in entries),
           'with no way to get it shown': sum(not e['made'] and not e['other'] for e in entries), 'hidden': sum(e['hidden'] for e in entries)}
    for sid, title, _ in SECTIONS:
        n = sum(e['section'] == sid for e in entries)
        if n:
            out[title] = n
    return out


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    parser.add_argument('--check', action='store_true')
    parser.add_argument('--html', metavar='OUT')
    args = parser.parse_args(argv)
    m = model()
    if args.check:
        problems = check(m)
        for p in problems:
            print(p)
        if problems:
            return 1
        print(f'docs/wiki: {len(m["entries"])} entries, every section has an intro, every entry a way to get it')
    if args.html:
        if not cc_wiki.kept_out(args.html):
            print(f'{args.html} is in the repo and not ignored: write the page outside it, or under build/', file=sys.stderr)
            return 2
        os.makedirs(os.path.dirname(os.path.abspath(args.html)), exist_ok=True)
        text = html_page(m)
        with open(args.html, 'w', encoding='utf-8') as f:
            f.write(text)
        print(f'wrote {args.html} ({len(text.encode()) // 1024} KB)')
    if not args.check and not args.html:
        print('\n'.join(f'{k}: {v}' for k, v in counts(m).items()))
    return 0


if __name__ == '__main__':
    sys.exit(main())
