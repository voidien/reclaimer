#!/usr/bin/env python3
"""cc_wiki.py: the CC: Tweaked wiki, read from the code. It reads every @LuaFunction in compat/cc, the events CCEventBridge queues,
the bundled Lua in CC's ROM and docs/CC_PERIPHERALS.md, and gives:

  python3 tools/cc_wiki.py --index        every function by peripheral type, with its Lua arguments and returns, and each block's events
  python3 tools/cc_wiki.py --used         which bundled programs and modules call each function
  python3 tools/cc_wiki.py --coverage     blocks with a peripheral, blocks with none and why, turtle and pocket upgrades, the counts
  python3 tools/cc_wiki.py --check        the ships guide (docs/cc/ships-guide.md) names only functions and events that exist
  python3 tools/cc_wiki.py --html OUT     one self-contained HTML page: the guide, the reference, the index and the coverage

The page goes outside the repo, or under an ignored folder such as build/. Everything is sorted, so the same code gives the same page.
"""
import argparse
import html
import json
import os
import re
import subprocess
import sys
from collections import defaultdict

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAVA = 'src/main/java'
CC = JAVA + '/com/voidreclaimer/compat/cc'
LUA = 'src/main/resources/data/computercraft/lua/rom'
UPGRADES = 'src/main/resources/data/void_reclaimer/computercraft'
PAGE = 'docs/CC_PERIPHERALS.md'
GUIDE = 'docs/cc/ships-guide.md'
LANG = 'src/generated/resources/assets/void_reclaimer/lang/en_us.json'
NS = 'void_reclaimer:'

# The parameters CC fills in itself: never a Lua argument.
CONTEXT = {'IComputerAccess', 'ILuaContext'}
LUA_TYPES = {
    'int': 'number', 'long': 'number', 'short': 'number', 'byte': 'number', 'double': 'number', 'float': 'number',
    'Integer': 'number', 'Long': 'number', 'Double': 'number', 'Float': 'number', 'Number': 'number',
    'boolean': 'boolean', 'Boolean': 'boolean', 'String': 'string', 'Object': 'any', 'void': '',
    'Object[]': 'values', 'MethodResult': 'values',
}
# Names a Lua code block may call that are CC's or Lua's own, not ours: the receivers, then bare functions.
LUA_LIBS = {'os', 'term', 'string', 'table', 'math', 'peripheral', 'redstone', 'rs', 'parallel', 'textutils', 'fs', 'shell', 'turtle',
            'rednet', 'colors', 'colours', 'io', 'http', 'settings', 'gps', 'keys', 'window', 'vector', 'coroutine', 'utf8', 'bit32',
            'paintutils', 'multishell', 'help', 'disk', 'commands', 'pocket'}
# Functions CC gives our blocks besides ours: its inventory and fluid methods (the Station Core's chest, tanks).
CC_GENERIC = {'list', 'size', 'getItemDetail', 'getItemLimit', 'pushItems', 'pullItems', 'tanks', 'pushFluid', 'pullFluid', 'getName',
              'getType', 'hasType'}
LUA_BUILTINS = {'print', 'printError', 'write', 'read', 'sleep', 'ipairs', 'pairs', 'tostring', 'tonumber', 'require', 'error', 'pcall',
                'type', 'select', 'next', 'assert', 'unpack', 'setmetatable', 'getmetatable', 'rawget', 'rawset', 'load', 'loadstring',
                'function', 'if', 'while', 'and', 'or', 'not', 'return', 'until', 'elseif'}


def slurp(path):
    with open(path, encoding='utf-8') as f:
        return f.read()


def read(rel):
    return slurp(os.path.join(ROOT, rel))


def java_files(rel):
    out = []
    for base, _, names in os.walk(os.path.join(ROOT, rel)):
        out += [os.path.join(base, n) for n in names if n.endswith('.java')]
    return sorted(out)


LITERAL = re.compile(r'//[^\n]*|/\*.*?\*/|"""(?:.|\n)*?"""|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])*\'', re.S)


def blank(text):
    """The text with comments and string literals blanked to spaces (newlines kept), so braces and keywords are code's own."""
    return LITERAL.sub(lambda m: re.sub(r'[^\n]', ' ', m.group(0)), text)


DECL = re.compile(r'\b(class|interface|record|enum)\s+(\w+)')


def classes(text):
    """[(name, start, end, header)] for every class in a Java file, by brace matching on the blanked text; header is what stands
    between the name and its opening brace (extends, implements)."""
    code = blank(text)
    close, stack = {}, []
    for brace in re.finditer(r'[{}]', code):
        if brace.group(0) == '{':
            stack.append(brace.start())
        elif stack:
            close[stack.pop()] = brace.start()
    out = []
    for m in DECL.finditer(code):
        open_at = code.find('{', m.end())
        if open_at >= 0:
            out.append((m.group(2), m.start(), close.get(open_at, len(code)), code[m.end():open_at]))
    return out


def simple(name):
    return re.sub(r'<.*', '', name.strip()).split('.')[-1]


def parents(header):
    names = []
    for word in ('extends', 'implements'):
        m = re.search(r'\b' + word + r'\s+(.*?)(?:\bimplements\b|\bpermits\b|$)', header, re.S)
        if m:
            names += [simple(p) for p in split_params(m.group(1)) if p.strip()]
    return names


def split_params(text):
    parts, depth, cur = [], 0, ''
    for ch in text:
        if ch == '<':
            depth += 1
        elif ch == '>':
            depth -= 1
        if ch == ',' and depth == 0:
            parts.append(cur)
            cur = ''
        else:
            cur += ch
    if cur.strip():
        parts.append(cur)
    return parts


def javadoc_text(doc):
    doc = re.sub(r'^\s*/\*\*|\*/\s*$', '', doc)
    doc = re.sub(r'(?m)^\s*\* ?', '', doc)
    doc = re.sub(r'\{@(?:code|literal) ([^{}]*(?:\{[^{}]*\}[^{}]*)*)\}', r'`\1`', doc)
    doc = re.sub(r'\{@link(?:plain)? #?([\w.#()]+)(?: ([^}]*))?\}', lambda m: m.group(2) or '`' + m.group(1).lstrip('#') + '`', doc)
    doc = re.sub(r'@\w+.*', '', doc, flags=re.S)
    return ' '.join(doc.split())


def lua_type(java):
    java = re.sub(r'@\w+\s*', '', java).replace('final ', '').strip()
    base = re.sub(r'<.*', '', java)
    if base == 'Optional':
        return lua_type(re.search(r'<(.*)>', java).group(1))
    if base in LUA_TYPES:
        return LUA_TYPES[base]
    if base in ('Map', 'LinkedHashMap', 'HashMap', 'TreeMap'):
        return 'table'
    if base in ('List', 'Collection', 'Set', 'ArrayList'):
        return 'list'
    return 'table' if base[:1].isupper() else base


FUNCTION = re.compile(r'@LuaFunction(\([^)]*\))?\s*(?:@\w+\s*)*public\s+((?:(?:final|static|synchronized)\s+)*)(.+?)\s+(\w+)\s*\((.*?)\)\s*'
                      r'(?:throws\s+[\w.,\s]+)?\{', re.S)


def parse_java():
    """Every class of the whole source tree as name -> (parents, file), and every @LuaFunction of compat/cc."""
    tree, funcs = {}, []
    for path in java_files(JAVA):
        text = slurp(path)
        rel = os.path.relpath(path, ROOT)
        spans = classes(text)
        for name, start, end, header in spans:
            tree.setdefault(name, (parents(header), rel, text[start:end], start))
        if not rel.startswith(CC + '/'):
            continue
        for m in FUNCTION.finditer(text):
            owner = min((s for s in spans if s[1] < m.start() < s[2]), key=lambda s: s[2] - s[1])
            before = text[:m.start()]
            doc_at = before.rfind('/**')
            doc = ''
            if doc_at >= 0 and re.fullmatch(r'\s*(?:@\w+(?:\([^)]*\))?\s*)*', before[before.find('*/', doc_at) + 2:]):
                doc = javadoc_text(before[doc_at:before.find('*/', doc_at) + 2])
            # The annotations between the member before (or the Javadoc) and @LuaFunction, and those after it.
            lead = before[max(before.rfind('*/'), before.rfind(';'), before.rfind('}')) + 1:]
            nullable = '@Nullable' in lead or '@Nullable' in m.group(0)
            params = []
            for p in split_params(m.group(5)):
                p = re.sub(r'@\w+\s*', '', p).replace('final ', '').strip()
                if p:
                    t, n = p.rsplit(None, 1)
                    params.append((t.strip(), n))
            funcs.append({'file': rel, 'cls': owner[0] if rel.endswith('/' + owner[0] + '.java') else os.path.basename(rel)[:-5] + '.' + owner[0], 'body': text[owner[1]:owner[2]], 'parents': parents(owner[3]), 'name': m.group(4), 'ret': m.group(3).strip(), 'params': params,
                          'main_thread': 'mainThread = true' in (m.group(1) or ''), 'nullable': nullable, 'doc': doc,
                          'line': text.count('\n', 0, m.start()) + 1})
    return tree, funcs


def descendants(tree, name):
    out, todo = set(), [name]
    children = defaultdict(set)
    for child, (ps, *_rest) in tree.items():
        for p in ps:
            children[p].add(child)
    while todo:
        for child in children.get(todo.pop(), ()):
            if child not in out:
                out.add(child)
                todo.append(child)
    return out


def block_entities():
    """block entity class simple name -> [(type id, [block ids])], from ModBlockEntities and ModBlocks."""
    ids = dict(re.findall(r'(\w+)\s*=\s*BLOCKS\.register\w*\(\s*"([a-z0-9_]+)"', read(JAVA + '/com/voidreclaimer/registry/ModBlocks.java')))
    out = defaultdict(list)
    for m in re.finditer(r'register\("([a-z0-9_]+)",\s*\(\)\s*->\s*BlockEntityType\.Builder\.of\(([\w.]+)::new,(.*?)\.build\(null\)',
                         read(JAVA + '/com/voidreclaimer/registry/ModBlockEntities.java'), re.S):
        out[simple(m.group(2))].append((m.group(1), [ids.get(b, b.lower()) for b in re.findall(r'ModBlocks\.([A-Z0-9_]+)', m.group(3))]))
    return out, ids


def model():
    """Everything the outputs are built from, as one dict."""
    tree, funcs = parse_java()
    bes, block_ids = block_entities()
    compat = read(CC + '/CCCompat.java')
    def between(start, end):
        at = compat.find(start)
        return compat[at:compat.find(end, at)]
    sources = set(re.findall(r'new\s+([\w.]+)\s*\(', between('GenericSource> all()', 'static void registerCapabilities')))
    sources = {simple(s) for s in sources}
    capability = between('PeripheralCapability.get();', 'static void registerUpgradeTypes')
    at_blocks = {}
    for m in re.finditer(r'new\s+([\w.]+)\(level, pos\),\s*(.*?)\);', capability, re.S):
        at_blocks[simple(m.group(1))] = sorted(block_ids.get(b, b.lower()) for b in re.findall(r'ModBlocks\.([A-Z0-9_]+)', m.group(2)))

    def class_types(cls, body=None):
        """The peripheral types of a non-generic class: its getType literal, its super(level, pos, "x") or its subclasses'."""
        body = body or tree.get(cls, ((), '', '', 0))[2]
        literal = re.search(r'String getType\(\)\s*\{\s*return\s+"([^"]+)"', body)
        if literal:
            return [(literal.group(1), [])]
        sup = re.search(r'super\(level, pos, "([a-z0-9_]+)"', body)
        if sup:
            return [(NS + sup.group(1), at_blocks.get(cls, []))]
        out = []
        for child in sorted(descendants(tree, cls)):
            if tree[child][1].startswith(CC + '/'):
                out += class_types(child)
        return out

    def generic_types(cls, target):
        extra = re.search(r'PeripheralType\.of(Additional|Type)\(\s*(?:"(\w+)",\s*)?id\(\)\)', tree[cls][2])
        own = re.search(r'VoidReclaimer\.id\("(\w+)"\)', tree[cls][2])
        out = []
        for be in sorted({target} | descendants(tree, target)):
            # CC names a generic peripheral by its block entity's type, not by the block (GenericPeripheralBuilder).
            out += [(NS + type_id, blocks) for type_id, blocks in bes.get(be, [])]
        if extra and own:
            out.append((NS + own.group(1), []))
            if extra.group(2):
                out.append((extra.group(2), []))
        return out

    methods, type_blocks = [], defaultdict(set)
    for f in funcs:
        generic = 'GenericPeripheral' in f['parents'] and f['cls'] in sources
        params = f['params']
        target = None
        if generic and params:
            target, params = simple(params[0][0]), params[1:]
        types = generic_types(f['cls'], target) if generic else class_types(f['cls'], f['body'])
        args = []
        for t, n in params:
            if simple(t) in CONTEXT:
                continue
            if simple(t) == 'IArguments':
                args.append('...')
            elif t.startswith('Optional'):
                args.append('[' + n + ': ' + lua_type(t) + ']')
            else:
                args.append(n + ': ' + lua_type(t))
        ret = lua_type(f['ret'])
        if f['nullable'] and ret:
            ret += ' or nil'
        for t, blocks in types:
            type_blocks[t].update(blocks)
        methods.append(dict(f, target=target, generic=generic, types=sorted(set(t for t, _ in types)),
                            blocks=sorted({b for _, bs in types for b in bs}), args=args, lua_ret=ret))

    events = []
    bridge = read(CC + '/CCEventBridge.java')
    for m in re.finditer(r'(/\*\*(?:(?!\*/).)*\*/)\s*public static final String (\w+) = "(vr_\w+)";', bridge, re.S):
        events.append({'const': m.group(2), 'name': m.group(3), 'doc': javadoc_text(m.group(1))})
    page = read(PAGE)
    sections = re.split(r'(?m)^## ', page)
    for e in events:
        e['told_at'] = sorted({s.split('\n', 1)[0].strip() for s in sections[1:] if re.search(r'(?m)^\| `' + e['name'] + '`', s)})

    names = json.loads(read(LANG)) if os.path.exists(os.path.join(ROOT, LANG)) else {}
    return {'methods': methods, 'type_blocks': type_blocks, 'events': events, 'tree': tree, 'bes': bes, 'block_ids': block_ids, 'sources': sources,
            'at_blocks': at_blocks, 'names': names, 'page': page, 'lua': lua_usage(methods)}


def display(m, block):
    return m['names'].get('block.void_reclaimer.' + block, block.replace('_', ' ').title())


def by_type(methods):
    out = defaultdict(list)
    for meth in methods:
        for t in meth['types'] or ['(no type)']:
            out[t].append(meth)
    return {t: sorted(ms, key=lambda x: x['name']) for t, ms in sorted(out.items())}


BIND = re.compile(r'(?:local\s+)?(\w+)\s*=\s*((?:peripheral\.(?:find|wrap)\([^)]*\)(?:\s+or\s+)?)+)')
# A call, or a function handed to pcall: pcall(sensor.scan) calls scan.
CALL = re.compile(r'\b(\w+)\s*[.:]\s*(\w+)\s*\(|\bpcall\(\s*(\w+)\.(\w+)')


def calls(code):
    return [(m.group(1) or m.group(3), m.group(2) or m.group(4)) for m in CALL.finditer(code)]


def bindings(code):
    """Variable -> the peripheral types it was found by: a set of types; 'any' for peripheral.wrap(side) with no type; None for
    a variable bound to another mod's peripheral (a monitor, a modem), whose calls are not ours to check."""
    out = {}
    for m in BIND.finditer(code):
        found = re.findall(r'peripheral\.find\(\s*"([^"]+)"', m.group(2))
        if not found:
            out[m.group(1)] = 'any'
        else:
            ours = {t for t in found if t.startswith(NS)}
            out[m.group(1)] = ours or None
    return out


def lua_files():
    out = []
    for base, _, names in os.walk(os.path.join(ROOT, LUA)):
        out += [os.path.relpath(os.path.join(base, n), ROOT) for n in names if n.endswith('.lua')]
    return sorted(out)


def lua_usage(methods):
    """(type, function) -> the bundled Lua files that call it, by the variable a peripheral.find bound."""
    types = by_type(methods)
    used = defaultdict(set)
    for rel in lua_files():
        code = re.sub(r'--[^\n]*', '', read(rel))
        bound = bindings(code)
        for recv, name in calls(code):
            kinds = bound.get(recv)
            if not kinds:
                continue
            for t in (types if kinds == 'any' else kinds):
                if any(x['name'] == name for x in types.get(t, [])):
                    used[(t, name)].add(rel.replace(LUA + '/', ''))
    return {k: sorted(v) for k, v in used.items()}


def check_guide(m, text):
    """Problems in the ships guide: a function its Lua calls on one of our peripherals that the peripheral has not, a function named
    in its text that none of ours has, a type in its table of types and an event that are not ours. Empty when the guide is right."""
    types = by_type(m['methods'])
    known = {x['name'] for x in m['methods']} | CC_GENERIC
    events = {e['name'] for e in m['events']}
    lua_funcs = set(re.findall(r'function\s+(?:[\w.]+[.:])?(\w+)\s*\(', text))
    problems = []
    for block in re.findall(r'```lua\n(.*?)```', text, re.S):
        code = re.sub(r'--[^\n]*', '', block)
        bound = bindings(code)
        for recv, name in calls(code):
            kinds = bound.get(recv, 'any' if recv not in LUA_LIBS and recv not in ('vr', 'self') else None)
            if kinds is None or recv in LUA_LIBS:
                continue
            if kinds == 'any':
                if name not in known and name not in lua_funcs:
                    problems.append(f'Lua calls {recv}.{name}(), which no peripheral of ours has')
            elif not any(any(x['name'] == name for x in types.get(t, [])) for t in kinds) and name not in CC_GENERIC:
                problems.append(f'Lua calls {recv}.{name}() on {", ".join(sorted(kinds))}, which has no such function')
        for t in re.findall(r'peripheral\.find\(\s*"(' + NS + r'\w+)"', code):
            if t not in types:
                problems.append(f'Lua finds "{t}", which is no peripheral type of ours')
    prose = re.sub(r'```.*?```', '', text, flags=re.S)
    for span in re.findall(r'`([^`\n]+)`', prose):
        for recv, name in re.findall(r'(?:\b(\w+)[.:])?\b(\w+)\(', span):
            if recv in LUA_LIBS or name in LUA_BUILTINS or name in lua_funcs:
                continue
            if name not in known:
                problems.append(f'the text names {name}(), which no peripheral of ours has')
    # The table of types gives the namespace once a row: `void_reclaimer:ion_thruster`, `rcs_thruster`.
    for row in re.findall(r'(?m)^\|[^|\n]+\|\s*(`' + NS + r'[^|\n]+)\|', prose):
        for t in re.findall(r'`(?:' + NS + r')?(\w+)`', row):
            if NS + t not in types:
                problems.append(f'the table names the type {NS + t}, which is no peripheral type of ours')
    for name in sorted(set(re.findall(r'\bvr_\w+', text))):
        if name not in events:
            problems.append(f'the guide names the event {name}, which is not one of ours')
    return sorted(set(problems))


def coverage(m):
    tree, bes = m['tree'], m['bes']
    served = {x['target'] for x in m['methods'] if x['generic'] and x['target']}
    covered, missing = [], []
    for cls in sorted(bes):
        for type_id, blocks in bes[cls]:
            line = (type_id, cls, blocks)
            ancestors, todo = set(), [cls]
            while todo:
                c = todo.pop()
                if c not in ancestors:
                    ancestors.add(c)
                    todo += list(tree.get(c, ((),))[0])
            at = set(b for bs in m['at_blocks'].values() for b in bs)
            (covered if ancestors & served or (blocks and set(blocks) <= at) else missing).append(line)
    section = m['page'].split('\n## Blocks with no peripheral\n', 1)[1].split('\n## ', 1)[0]
    reasons = dict(re.findall(r'(?m)^- \*\*[^*]+\*\* \(`([a-z0-9_]+)`\): (.+)$', section))
    plain = sorted(b for bs in m['at_blocks'].values() for b in bs)
    upgrades = []
    for kind in ('turtle_upgrade', 'pocket_upgrade'):
        folder = os.path.join(ROOT, UPGRADES, kind)
        for name in sorted(os.listdir(folder)) if os.path.isdir(folder) else []:
            data = json.loads(read(os.path.join(UPGRADES, kind, name)))
            upgrades.append((kind.replace('_upgrade', ''), name[:-5], data.get('type', ''), data.get('item', '')))
    return {'covered': covered, 'missing': [(t, c, b, reasons.get(t, 'NO REASON ON THE PAGE')) for t, c, b in missing],
            'plain': plain, 'upgrades': upgrades}


def counts(m):
    used = {name for (_t, name) in m['lua']}
    cov = coverage(m)
    return {'peripheral types': len(by_type(m['methods'])), 'functions': len(m['methods']),
            'function names': len({x['name'] for x in m['methods']}), 'events': len(m['events']),
            'function names the bundled Lua calls': len(used), 'block entity types without a peripheral': len(cov['missing']),
            'turtle and pocket upgrades': len(cov['upgrades'])}


def signature(x):
    ret = (' -> ' + x['lua_ret']) if x['lua_ret'] else ''
    return f"{x['name']}({', '.join(x['args'])}){ret}"


def text_index(m):
    out = []
    events = defaultdict(list)
    for e in m['events']:
        for s in e['told_at']:
            events[s].append(e['name'])
    for t, ms in by_type(m['methods']).items():
        out.append(f'{t}  ({", ".join(sorted({x["cls"] for x in ms}))})')
        for x in ms:
            out.append(f'  {signature(x)}')
    out.append('')
    out.append('Events, by the page section that tells them:')
    for s in sorted(events):
        out.append(f'  {s}: {", ".join(sorted(events[s]))}')
    return '\n'.join(out)


def text_used(m):
    out = []
    for (t, name), files in sorted(m['lua'].items()):
        out.append(f'{t} {name}: {", ".join(files)}')
    return '\n'.join(out)


def text_coverage(m):
    cov = coverage(m)
    out = [f'{k}: {v}' for k, v in counts(m).items()]
    out.append(f'\nBlock entity types with a peripheral ({len(cov["covered"])}):')
    out += [f'  {t} ({c}): {", ".join(b)}' for t, c, b in cov['covered']]
    out.append(f'\nPlain blocks with a peripheral of their own ({len(cov["plain"])}): {", ".join(cov["plain"])}')
    out.append(f'\nBlock entity types without one ({len(cov["missing"])}):')
    out += [f'  {t} ({c}): {r}' for t, c, _b, r in cov['missing']]
    out.append('\nUpgrades:')
    out += [f'  {k} {n}: type {t}, item {i}' for k, n, t, i in cov['upgrades']]
    return '\n'.join(out)


# ---- HTML ------------------------------------------------------------------------------------------------------------------------

def inline(text):
    parts = re.split(r'(`[^`]*`)', text)
    out = []
    for p in parts:
        if p.startswith('`') and p.endswith('`') and len(p) > 1:
            out.append('<code>' + html.escape(p[1:-1]) + '</code>')
        else:
            p = html.escape(p, quote=False)
            p = re.sub(r'\*\*(.+?)\*\*', r'<b>\1</b>', p)
            p = re.sub(r'\[([^\]]+)\]\(([^)\s]+)\)', r'<a href="\2">\1</a>', p)
            out.append(p)
    return ''.join(out)


def slug(text):
    return re.sub(r'[^a-z0-9]+', '-', text.lower()).strip('-')


def markdown(text, prefix):
    """A small Markdown renderer for our docs: headings, paragraphs, lists, tables and fenced code. Each '## ' section is a searchable
    <section>; its id is prefix plus the heading's slug."""
    lines = text.split('\n')
    out, para, i, open_section = [], [], 0, False

    def flush():
        if para:
            out.append('<p>' + inline(' '.join(para)) + '</p>')
            para.clear()
    while i < len(lines):
        line = lines[i]
        if line.startswith('```'):
            flush()
            j = i + 1
            while j < len(lines) and not lines[j].startswith('```'):
                j += 1
            out.append('<pre><code>' + html.escape('\n'.join(lines[i + 1:j])) + '</code></pre>')
            i = j + 1
            continue
        h = re.match(r'(#{1,4}) (.*)', line)
        if h:
            flush()
            level = len(h.group(1))
            if level == 2:
                if open_section:
                    out.append('</section>')
                out.append(f'<section class="s" id="{prefix}{slug(h.group(2))}">')
                open_section = True
            out.append(f'<h{level + 1}>{inline(h.group(2))}</h{level + 1}>')
        elif line.startswith('|'):
            flush()
            rows = []
            while i < len(lines) and lines[i].startswith('|'):
                rows.append([c.strip() for c in re.split(r'(?<!\\)\|', lines[i].strip())[1:-1]])
                i += 1
            body = [r for r in rows[1:] if not all(re.fullmatch(r':?-+:?', c) for c in r)]
            out.append('<table><tr>' + ''.join(f'<th>{inline(c)}</th>' for c in rows[0]) + '</tr>' +
                       ''.join('<tr>' + ''.join(f'<td>{inline(c)}</td>' for c in r) + '</tr>' for r in body) + '</table>')
            continue
        elif re.match(r'\s*(?:[-*]|\d+\.) ', line):
            flush()
            items = []
            while i < len(lines) and (re.match(r'\s*(?:[-*]|\d+\.) ', lines[i]) or (items and lines[i].startswith('  ') and lines[i].strip())):
                if re.match(r'\s*(?:[-*]|\d+\.) ', lines[i]):
                    items.append(re.sub(r'\s*(?:[-*]|\d+\.) ', '', lines[i], count=1))
                else:
                    items[-1] += ' ' + lines[i].strip()
                i += 1
            out.append('<ul>' + ''.join(f'<li>{inline(x)}</li>' for x in items) + '</ul>')
            continue
        elif not line.strip():
            flush()
        else:
            para.append(line.strip())
        i += 1
    flush()
    if open_section:
        out.append('</section>')
    return '\n'.join(out)


STYLE = """
body{margin:0;font:15px/1.5 system-ui,sans-serif;color:#1d1d1f;background:#fafafa;-webkit-text-size-adjust:100%}
[hidden]{display:none!important}
nav{position:fixed;top:0;left:0;bottom:0;width:260px;overflow:auto;background:#20232a;color:#ddd;padding:12px;box-sizing:border-box}
nav a{color:#cfd8ff;text-decoration:none;display:block;padding:1px 0}nav a.sub{padding-left:12px;font-size:13px;color:#aab}
nav input{width:100%;box-sizing:border-box;padding:6px;margin-bottom:10px;border-radius:4px;border:0}
#menu{display:none}.bar{display:flex;flex-wrap:wrap;gap:0 8px;align-items:center}.bar b{flex:1 0 100%;margin-bottom:6px}
main{margin-left:260px;padding:16px 32px;max-width:1100px}
code{background:#eef;padding:0 3px;border-radius:3px;font-size:13px;overflow-wrap:anywhere}
pre{background:#1e1e2e;color:#e6e6f0;padding:10px;overflow:auto;border-radius:4px}
pre code{background:none;color:inherit;overflow-wrap:normal}.scroll{overflow-x:auto}table{border-collapse:collapse;margin:8px 0;width:100%}
td,th{border:1px solid #ccd;padding:3px 6px;vertical-align:top;text-align:left;font-size:14px}th{background:#e8e8f4}
h2{border-bottom:2px solid #446;padding-top:16px}.muted{color:#667}
@media(max-width:800px){
html{scroll-padding-top:64px}body{font-size:16px}
nav{position:sticky;bottom:auto;width:auto;z-index:2;padding:8px 12px;overflow:visible}
.bar{flex-wrap:nowrap}.bar b{display:none}nav input{flex:1;width:auto;min-width:0;margin:0;padding:10px;font-size:16px}
#menu{display:block;flex:none;min-height:44px;padding:0 14px;border:0;border-radius:4px;background:#3a4060;color:#fff;font:inherit}
#links{display:none;max-height:70vh;overflow:auto;margin-top:6px}nav.open #links{display:block}
nav a{padding:10px 0}nav a.sub{padding:8px 0 8px 14px;font-size:14px}
main{margin-left:0;padding:8px 16px 32px}h1{font-size:26px;line-height:1.15}
.stack tr.h{display:none}.stack tr{display:grid;padding-block:8px;border-bottom:1px solid #ccd}
.stack td{display:flow-root;border:0;padding:2px 0 2px 6.5em}
.stack td::before{content:attr(data-l);float:left;width:6em;margin-left:-6.5em;color:#667;font-size:13px}.stack td:empty{display:none}
}
"""
SCRIPT = """
var q=document.getElementById('q'),nav=document.querySelector('nav'),menu=document.getElementById('menu');
q.addEventListener('input',function(){var t=q.value.trim().toLowerCase();
document.querySelectorAll('.s').forEach(function(e){e.hidden=t!==''&&e.textContent.toLowerCase().indexOf(t)<0;});
document.querySelectorAll('nav a.sub').forEach(function(a){var s=document.getElementById(a.getAttribute('href').slice(1));
a.hidden=!!(s&&s.hidden);});});
menu.addEventListener('click',function(){var o=nav.classList.toggle('open');menu.setAttribute('aria-expanded',o);});
document.getElementById('links').addEventListener('click',function(e){if(e.target.closest('a')){nav.classList.remove('open');menu.setAttribute('aria-expanded','false');}});
document.querySelectorAll('table.stack').forEach(function(t){var h=t.rows[0].cells;
for(var r=1;r<t.rows.length;r++)for(var i=0;i<t.rows[r].cells.length;i++)if(h[i])t.rows[r].cells[i].dataset.l=h[i].textContent;});
"""
SEARCH = ('A searchable reference for the CC: Tweaked computers in the Void Reclaimer mod: every peripheral with its Lua methods and '
          'events, the bundled programs, coverage, and a guide to coding ships. A dark contents menu beside plain documentation '
          'with tables and code samples, like a mod\'s API docs.')


def wrap_tables(body):
    """Each table in its own sideways scroller; one with a header row also stacks its cells on a phone, each labelled."""
    body = body.replace('<table><tr><th>', '<table class="stack"><tr class="h"><th>')
    body = re.sub(r'<table( class="stack")?>', lambda t: f'<div class="scroll"><table{t.group(1) or ""}>', body)
    return body.replace('</table>', '</table></div>')


def html_page(m):
    nav, parts = [], []
    cov = coverage(m)
    intro, rest = m['page'].split('\n## Events\n', 1)
    events_text, reference = rest.split('\n## ', 1)
    reference = '## ' + reference

    def part(pid, title, body, subs=()):
        nav.append(f'<a href="#{pid}">{html.escape(title)}</a>')
        nav.extend(f'<a class="sub" href="#{sid}">{html.escape(st)}</a>' for sid, st in subs)
        parts.append(f'<h2 id="{pid}">{html.escape(title)}</h2>\n{body}')

    c = counts(m)
    start = markdown(re.sub(r'^# .*\n', '', intro), 'start-') + '<p>' + ', '.join(f'{v} {k}' for k, v in c.items()) + '.</p>'
    start += ('<p>Find a block with <code>peripheral.find("void_reclaimer:helm")</code> (the type is the block\'s id), or wrap the side '
              'it is on. Run <code>vr</code> on any computer for the bundled programs, and <code>help dock</code> for one of them.</p>')
    part('start', 'Getting started', start)
    guide = read(GUIDE) if os.path.exists(os.path.join(ROOT, GUIDE)) else ''
    part('guide', 'Coding a ship', markdown(re.sub(r'^# .*\n', '', guide), 'guide-'),
         [('guide-' + slug(h), h) for h in re.findall(r'(?m)^## (.*)', guide)])
    rows = ''.join(f'<tr class="s"><td><code>{e["name"]}</code></td><td>{inline(e["doc"])}</td><td>{html.escape(", ".join(e["told_at"]))}</td></tr>'
                   for e in sorted(m['events'], key=lambda e: e['name']))
    part('events', 'Events', markdown(events_text, 'ev-') + f'<table><tr><th>Event</th><th>Values (from the code)</th><th>Told at</th></tr>{rows}</table>')
    progs = []
    for rel in lua_files():
        name = os.path.basename(rel)[:-4]
        helpfile = os.path.join(LUA, 'help', name + '.txt')
        helptext = read(helpfile) if os.path.exists(os.path.join(ROOT, helpfile)) else ''
        calls = sorted({f'{t}.{n}' for (t, n), files in m['lua'].items() if rel.replace(LUA + '/', '') in files})
        header = '\n'.join(l[3:] for l in read(rel).split('\n') if l.startswith('-- ')).split('\n\n')[0]
        progs.append(f'<section class="s" id="prog-{slug(rel)}"><h3><code>{html.escape(rel.replace(LUA + "/", ""))}</code></h3>'
                     f'<p>{inline(" ".join(header.split()))}</p>' + (f'<pre>{html.escape(helptext)}</pre>' if helptext else '') +
                     f'<p class="muted">Calls: {html.escape(", ".join(calls) or "none of ours")}</p></section>')
    part('programs', 'Bundled programs', ''.join(progs))
    part('reference', 'Per-block reference', markdown(reference, 'ref-'),
         [('ref-' + slug(h), re.sub(r' \(`.*', '', h)) for h in re.findall(r'(?m)^## (.*)', reference)])
    idx = []
    for t, ms in by_type(m['methods']).items():
        names = ', '.join(display(m, b) for b in sorted(m['type_blocks'].get(t, ()))) or '-'
        rows = ''.join(f'<tr class="s"><td><code>{html.escape(signature(x))}</code></td><td>{inline(x["doc"])}</td>'
                       f'<td>{html.escape(", ".join(m["lua"].get((t, x["name"]), [])))}</td>'
                       f'<td class="muted">{x["cls"]}</td></tr>' for x in ms)
        idx.append(f'<section class="s" id="idx-{slug(t)}"><h3><code>{t}</code> <span class="muted">{html.escape(names)}</span></h3>'
                   f'<table><tr><th>Function</th><th>What it does (Javadoc)</th><th>Used by</th><th>Class</th></tr>{rows}</table></section>')
    part('index', 'Method index', ''.join(idx))
    cov_html = '<table><tr><th>Block entity</th><th>Blocks</th><th>Class</th></tr>' + ''.join(
        f'<tr class="s"><td><code>{t}</code></td><td>{html.escape(", ".join(b))}</td><td>{cl}</td></tr>' for t, cl, b in cov['covered']) + '</table>'
    cov_html += f'<p>Plain blocks with their own peripheral: {html.escape(", ".join(cov["plain"]))}.</p><h3>Without a peripheral</h3><table>' + ''.join(
        f'<tr class="s"><td><code>{t}</code></td><td>{inline(r)}</td></tr>' for t, _c, _b, r in cov['missing']) + '</table><h3>Upgrades</h3><table>' + ''.join(
        f'<tr class="s"><td>{k}</td><td><code>{n}</code></td><td><code>{t}</code></td><td><code>{i}</code></td></tr>' for k, n, t, i in cov['upgrades']) + '</table>'
    part('coverage', 'Coverage', cov_html)
    return ('<!DOCTYPE html>\n<html lang="en"><head><meta charset="utf-8"><title>Void Reclaimer: CC: Tweaked wiki</title>'
            f'<meta name="claude:search" content="{html.escape(SEARCH)}">'
            '<meta name="viewport" content="width=device-width, initial-scale=1">'
            f'<style>{STYLE}</style></head><body><nav><div class="bar"><b>Void Reclaimer CC wiki</b>'
            '<input id="q" placeholder="Search" type="search" aria-label="Search">'
            '<button id="menu" type="button" aria-expanded="false" aria-controls="links">Contents</button></div><div id="links">'
            + '\n'.join(nav) + '</div></nav><main><h1>Void Reclaimer: CC: Tweaked wiki</h1>' + wrap_tables('\n'.join(parts)) +
            f'</main><script>{SCRIPT}</script></body></html>\n')


def kept_out(path):
    """Whether a path is outside the repo, or ignored by it (build/ is)."""
    path = os.path.abspath(path)
    if os.path.relpath(path, ROOT).startswith('..'):
        return True
    return subprocess.run(['git', '-C', ROOT, 'check-ignore', '-q', path]).returncode == 0


# The pages in the computers' ROM (the assist prototype, PR 1; the owner's go of 2026-12-14): `help vr/index` lists every function with
# a line on what it does, `help vr/<topic>` gives one section of docs/CC_PERIPHERALS.md. CC's help renders .md (headings, `code`), and a
# folder under rom/help is a path, not a topic, so `help` lists none of these. Written by --rom; --check fails when they are stale.
ROM_HELP = 'src/main/resources/data/computercraft/lua/rom/help/vr'
# CC: Tweaked's own API in short, in our words (docs/cc/cc-api-sheet.md): `help vr/cc-api`, and the assist program sends it to Haiku in
# the cached prefix of every request (the owner's go of 2026-12-15).
CC_SHEET = 'docs/cc/cc-api-sheet.md'
SUMMARY = 72  # characters of a function's line in the index
# A parenthesis that dates a change or names the owner's answer ("(since 2026-11-16)", "(the owner's answers of ..., `n1214e-q-*`)").
HISTORY = re.compile(r"\s*\([^()]*(?:20\d\d-\d\d-\d\d|the owner)[^()]*\)")
# Sections that stay out of the ROM, with why: the story (the Handbook's spoiler list, docs/wiki/hidden.txt, leaves out the blocks of
# a section whose every block it leaves out whole), and these.
ROM_LEFT_OUT = {
    'Data cores and log shards as disks': 'names the story logs and holds a program the player mends',
    'Blocks with no peripheral': 'nothing a script can call',
    'Coming next': 'nothing a script can call yet',
}


def hidden_list():
    """The Handbook's docs/wiki/hidden.txt: (the ids it leaves out whole, its story words and those ids' names)."""
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import mod_wiki
    hidden = mod_wiki.load_hidden()
    out_ids = mod_wiki.left_out(hidden)
    lang = mod_wiki.prog.load_lang()
    names = [lang.get(f'{kind}.{mod_wiki.NS}.{i}') for i in sorted(out_ids) for kind in ('block', 'item')]
    return out_ids, mod_wiki.story_words(hidden) + [n for n in names if n]


def story_hit(text, words):
    return any(re.search(r'\b' + re.escape(w), text, re.I) for w in words)


def scrub(text, words):
    """Leaves the story out: a list item or table row that names a story word or a left-out block goes whole; in a paragraph, only
    its sentences that do."""
    out = []
    for line in text.split('\n'):
        if not story_hit(line, words):
            out.append(line)
        elif not line.lstrip().startswith(('- ', '#')):
            kept = [s for s in re.split(r'(?<=[.!?])\s+', line) if not story_hit(s, words)]
            if kept:
                out.append(' '.join(kept))
    return '\n'.join(out)


def rom_sections(m, out_ids):
    """[(heading, body)] of the page's '## ' sections that go in the ROM, and {class: topic}."""
    blocks = defaultdict(set)
    for x in m['methods']:
        blocks[x['cls']].update(x['blocks'] or ())
    parts = m['page'].split('\n## ')
    kept, topics = [], {}
    for part in parts[1:]:
        heading, _, body = part.partition('\n')
        name = heading.split(' (`')[0].strip()
        if name in ROM_LEFT_OUT or name == 'Events':
            continue
        named = [c for c in re.findall(r'`(\w+)`', heading) if blocks.get(c)]
        if named and all(blocks[c] <= out_ids for c in named):
            continue
        topic = re.sub(r'^the-', '', slug(re.sub(r'`', '', name)))
        kept.append((topic, name, body.strip('\n')))
        for c in re.findall(r'`(\w+)`', heading):
            topics[c] = topic
    return kept, topics


def rom_text(body):
    """Our Markdown as CC's help shows it: tables become lists (a 51-column screen), links their text, no bold."""
    out = []
    lines = body.split('\n')
    rule = re.compile(r'^\|[-| :]+\|$')
    for at, line in enumerate(lines):
        if rule.match(line) or (line.startswith('|') and at + 1 < len(lines) and rule.match(lines[at + 1])):
            continue  # a table's rule, and the header row above it
        if line.startswith('|'):
            cells = [c.strip() for c in line.strip('|').split('|')]
            line = '- ' + cells[0] + ': ' + '; '.join(c for c in cells[1:] if c)
        line = re.sub(r'\[([^\]]+)\]\([^)]*\)', r'\1', line).replace('**', '')
        line = HISTORY.sub('', line)  # a note of when and whose answer: nothing a script needs
        line = line.replace('### ', '## ')
        out.append(line.replace('`', '') if line.startswith('#') else line)  # CC's help draws a heading's `code` twice
    return '\n'.join(out).strip() + '\n'


def summary(doc):
    first = re.split(r'(?<=[.!?:])\s', (doc or '').strip(), maxsplit=1)[0].rstrip('.:')
    first = re.sub(r'\{@\w+ ([^}]*)\}', r'\1', first)
    return first if len(first) <= SUMMARY else first[:SUMMARY].rsplit(' ', 1)[0] + '...'


def rom_pages(m, hidden=None):
    """{file name: text} for ROM_HELP."""
    out_ids, words = hidden if hidden is not None else hidden_list()
    kept, topics = rom_sections(m, out_ids)
    shown = {topic for topic, _, _ in kept}
    pages = {}
    for topic, name, body in kept:
        pages[topic + '.md'] = f'# {name.replace("`", "")}\n\n' + rom_text(body)
    intro, _, rest = m['page'].partition('\n## Events\n')
    pages['events.md'] = '# Events\n\n' + rom_text(rest.split('\n## ', 1)[0])
    index = ['# Void Reclaimer: CC functions', '',
             'A line a function; `help vr/<page>` for the page. Events: `help vr/events`. CC\'s own API in short: `help vr/cc-api`.', '']
    by_topic = defaultdict(list)
    for x in m['methods']:
        topic = topics.get(x['cls'])
        if topic in shown:
            by_topic[topic].append(x)
        elif topic is None and not (x['blocks'] and set(x['blocks']) <= out_ids):
            by_topic['(not on a page)'].append(x)
    events = defaultdict(list)
    for e in m['events']:
        for s in e['told_at']:
            t = re.sub(r'^the-', '', slug(re.sub(r'`', '', s.split(' (`')[0].strip())))
            if t in shown:
                events[t].append(e['name'])
    for topic, name, _ in kept:
        types = sorted({t for x in by_topic.get(topic, []) for t in x['types']})
        index.append(f'## {topic}: {name.replace("`", "")}' + (f' ({", ".join(types)})' if types else ''))
        seen = set()
        for x in sorted(by_topic.get(topic, []), key=lambda x: x['name']):
            line = f'- {signature(x)}: {summary(x["doc"])}' if summary(x['doc']) else f'- {signature(x)}'
            if line not in seen:
                seen.add(line)
                index.append(line)
        if events.get(topic):
            index.append('- events: ' + ', '.join(sorted(set(events[topic]))))
        index.append('')
    pages['index.md'] = '\n'.join(index).rstrip() + '\n'
    pages['cc-api.md'] = read(CC_SHEET)
    return {name: scrub(text, words) for name, text in sorted(pages.items())}


def rom_stale(m, root=ROOT):
    """The ROM files that differ from what rom_pages makes, are missing, or should go."""
    want = rom_pages(m)
    folder = os.path.join(root, ROM_HELP)
    have = set(os.listdir(folder)) if os.path.isdir(folder) else set()
    bad = sorted(name for name in want if name not in have or slurp(os.path.join(folder, name)) != want[name])
    return bad + sorted(have - set(want))


def write_rom(m, root=ROOT):
    want = rom_pages(m)
    folder = os.path.join(root, ROM_HELP)
    os.makedirs(folder, exist_ok=True)
    for name in set(os.listdir(folder)) - set(want):
        os.remove(os.path.join(folder, name))
    for name, text in want.items():
        with open(os.path.join(folder, name), 'w', encoding='utf-8') as f:
            f.write(text)
    return want


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    parser.add_argument('--index', action='store_true')
    parser.add_argument('--used', action='store_true')
    parser.add_argument('--coverage', action='store_true')
    parser.add_argument('--check', action='store_true')
    parser.add_argument('--html', metavar='OUT')
    parser.add_argument('--rom', action='store_true', help='write the ROM help pages (' + ROM_HELP + ')')
    args = parser.parse_args(argv)
    m = model()
    if args.index:
        print(text_index(m))
    if args.used:
        print(text_used(m))
    if args.coverage:
        print(text_coverage(m))
    if args.check:
        if not os.path.exists(os.path.join(ROOT, GUIDE)):
            print(f'{GUIDE}: no guide yet')
            return 0
        problems = check_guide(m, read(GUIDE))
        for p in problems:
            print(f'{GUIDE}: {p}')
        stale = rom_stale(m)
        for name in stale:
            print(f'{ROM_HELP}/{name}: stale; run python3 tools/cc_wiki.py --rom')
        if problems or stale:
            return 1
        print(f'{GUIDE}: every function and event it names exists; the ROM help pages are current')
    if args.html:
        if not kept_out(args.html):
            print(f'{args.html} is in the repo and not ignored: write the page outside it, or under build/', file=sys.stderr)
            return 2
        os.makedirs(os.path.dirname(os.path.abspath(args.html)), exist_ok=True)
        with open(args.html, 'w', encoding='utf-8') as f:
            f.write(html_page(m))
        print(f'wrote {args.html}')
    if args.rom:
        print(f'wrote {len(write_rom(m))} pages to {ROM_HELP}')
    if not any((args.index, args.used, args.coverage, args.check, args.html, args.rom)):
        print('\n'.join(f'{k}: {v}' for k, v in counts(m).items()))
    return 0


if __name__ == '__main__':
    sys.exit(main())
