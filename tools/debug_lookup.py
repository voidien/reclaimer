#!/usr/bin/env python3
"""Finds the debug tool for a task in docs/debug-commands.md, so an agent reads a few rows and not the whole 200 KB list (the owner,
2026-12-02: "a lookup tool that each agent has to use, that will easily find debug tools that they need").

    python3 tools/debug_lookup.py WORDS...          the best few tools for what you want to do, in plain words
    python3 tools/debug_lookup.py --top N WORDS...  N of them (8 by default)
    python3 tools/debug_lookup.py --line N          the list's line N whole, under its section
    python3 tools/debug_lookup.py --names           every tool's name with its line number, by section: the overview
    python3 tools/debug_lookup.py --section TEXT    the names in the sections whose path holds TEXT
    --file PATH, --backlog PATH, --words PATH       other files than docs/debug-commands.md, docs/debug-tools-backlog.md and
                                                    tools/debug_lookup_words.txt (for the tests)

The list is read into entries: every table row (its first column is the command, the rest what it does) and every paragraph or bullet
of 60 characters or more, each with the headings above it. A section's prefix ("All start with `/void_reclaimer`." under its heading,
or a heading ending in a backticked command) is put in front of its rows' commands. The table under "## Find a tool by task" is not an
entry: each of its rows gives its task's words, as tags, to the rows whose command it names (the same command, or one that starts with it).

Ranking: a word of the question found in a row's command or tags counts most, then in its section's names, then in its text (less for a
long text, and less for a word that many rows have). Words are stemmed lightly (a plural, -ing, -ed, a last e) and widened by the
synonyms in tools/debug_lookup_words.txt ("word: synonym synonym", one a line; anyone may add to it), a synonym counting less than the
word. A row that matches more of the question's words ranks higher. A command keeps its own short words (debug use, body get), and
a question's stop word counts a little, in a row's command only, so `debug use` finds its row; quick is no word of a question (it would
pull every quick.sh row).

When docs/debug-tools-backlog.md exists (approved tools not built yet), its matching entries follow under their own heading, so an agent
knows a planned tool before writing throwaway code. Exit status 0, also for no match (a reading aid); 2 for a bad argument.
"""
import argparse
import datetime
import math
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
LIST = os.path.join(ROOT, 'docs', 'debug-commands.md')
BACKLOG = os.path.join(ROOT, 'docs', 'debug-tools-backlog.md')
WORDS = os.path.join(HERE, 'debug_lookup_words.txt')
INDEX_HEADING = 'Find a tool by task'


def shared_root(root):
    """The main checkout, so the misses of every worktree land in one file: a worktree's .git is a file naming
    <main>/.git/worktrees/<name>."""
    dot_git = os.path.join(root, '.git')
    if os.path.isfile(dot_git):
        with open(dot_git, encoding='utf-8') as handle:
            line = handle.read().strip()
        if line.startswith('gitdir:'):
            gitdir = line[len('gitdir:'):].strip()
            parts = os.path.normpath(gitdir).split(os.sep)
            if len(parts) >= 3 and parts[-2] == 'worktrees' and parts[-3] == '.git':
                return os.sep.join(parts[:-3]) or os.sep
    return root


# Questions with no good match, one a line (date, score of the best row, the question), for synonyms and index rows (n1202j-lookup-misses).
MISSES = os.environ.get('VR_LOOKUP_MISSES') or os.path.join(shared_root(ROOT), 'build', 'lookup-misses.txt')

# Weights of the places a word is found in.
COMMAND_WEIGHT = 4.0
TAG_WEIGHT = 4.0
SECTION_WEIGHT = 1.5
TEXT_WEIGHT = 1.0
SYNONYM_WEIGHT = 0.6
# A word inside a command's joined word (ship in shipspeed, shot in screenshot) counts this much of a whole one.
PARTIAL = 0.5
# Below this the best row is "no good match".
GOOD_SCORE = 2.5
SNIPPET = 220
# A planned tool is shown at this share of the best planned one's score or more (and at GOOD_SCORE at least).
BACKLOG_NEAR = 0.75

STOP = set('''a an the and or of to in on at by for from with without into onto off up as is are was were be been being it its this that
these those i me my we our you your do does did done can could how what which who whom whose when where there here than then so not no
nor but if any all some each every get got make made want need use using one two let lets just more most much very about over under
show shows tell tells sh py tools tool python3 void_reclaimer'''.split())
# A command's own words are never dropped (debug use, body get, hint show, showcase what), only these joins of a script's name.
COMMAND_STOP = set('sh py tools python3 void_reclaimer'.split())
# Dropped from a question whatever it holds: quick is only a part of quick.sh, and "a quick look" is no call for every quick.sh row.
QUESTION_STOP = COMMAND_STOP | {'tool', 'quick', 'quickly'}
# A question's stop word that a command holds (use in debug use) counts this much of a command word, in a command only, and is not
# one of the question's words a row must match.
WEAK = 0.35

TOKEN = re.compile(r'[a-z0-9]+(?:[._-][a-z0-9]+)*')
CODE = re.compile(r'`([^`]+)`')
ID = re.compile(r'\b([a-z]\d{3,4}[a-z]?(?:-[a-z0-9]+)+|i\d{3})\b')


def stem(word):
    """A light stem: a plural, -ing, -ed and a last e go, so move, moves, moving and moved meet. What is left keeps a vowel (string
    stays string) and -eed stays (speed)."""
    if '.' in word or '/' in word:
        return word
    original = word
    if len(word) > 5 and word.endswith('ing'):
        word = word[:-3]
    elif len(word) > 4 and word.endswith('ied'):
        word = word[:-3] + 'y'
    elif len(word) > 4 and word.endswith('ed') and not word.endswith('eed'):
        word = word[:-2]
    elif len(word) > 4 and word.endswith('ies'):
        word = word[:-3] + 'y'
    elif len(word) > 4 and word.endswith(('ches', 'shes', 'sses', 'xes')):
        word = word[:-2]
    elif len(word) > 3 and word.endswith('s') and not word.endswith(('ss', 'us', 'is')):
        word = word[:-1]
    if not re.search(r'[aeiouy]', word):
        return original
    if len(word) > 3 and word.endswith('e') and not word.endswith('ee'):
        word = word[:-1]
    if len(word) > 3 and word[-1] == word[-2] and word[-1] not in 'aeiouls':
        word = word[:-1]
    return word


def words(text, stop=STOP):
    """The stemmed words of a text, a joined word (quick.sh, sub-level, tools/fault.py) kept whole beside its parts, less the stop
    words (a command's words go with COMMAND_STOP only)."""
    out = []
    for token in TOKEN.findall(text.lower()):
        parts = re.split(r'[._-]', token)
        if len(parts) > 1:
            out.append(token)
        for part in parts:
            if len(part) > 1 and part not in stop:
                out.append(stem(part))
    return out


STOP_STEMS = {stem(word) for word in STOP}


def part_of(word, token):
    """Whether a word sits inside a command's joined word, or the other way round: tick in tickcost, shot in screenshot."""
    if word == token or len(token) < 4:
        return False
    return word in token or token in word


def unescape(text):
    return text.replace('\\|', '|')


def cells(line):
    """A Markdown table row's cells, an escaped bar kept inside its cell."""
    inner = line.strip()
    inner = inner[1:] if inner.startswith('|') else inner
    inner = inner[:-1] if inner.endswith('|') and not inner.endswith('\\|') else inner
    return [unescape(cell.strip()) for cell in re.split(r'(?<!\\)\|', inner)]


def canonical(code):
    """A command's comparable form: no leading slash, no /void_reclaimer, quick.sh without its folder, spaces collapsed."""
    code = ' '.join(unescape(code).split())
    code = code.lstrip('/')
    for lead in ('void_reclaimer ', 'tools/client-test/'):
        if code.startswith(lead):
            code = code[len(lead):]
    return code


class Entry:
    def __init__(self, line, path, command, text, prefix, kind='row'):
        self.kind = kind
        self.line = line
        self.path = path
        self.command = command
        self.text = text
        self.prefix = prefix
        self.codes = [self.full(code) for code in CODE.findall(command)]
        self.tags = []

    def full(self, code):
        code = unescape(code)
        if not self.prefix or code.startswith(('/', 'tools/', 'python3', './', '-', 'VR_')):
            return code
        if code.split(' ', 1)[0].endswith(('.sh', '.py')):
            return code
        head = self.prefix.split()[0]
        if code.startswith(head.lstrip('/')) or code.startswith(head.split('/')[-1]):
            return code
        return self.prefix + ' ' + code

    def shown(self, limit=170):
        if self.kind != 'row':
            out = re.sub(r'[*`]', '', self.command).strip(' :')
        elif self.codes:
            out = ', '.join(self.codes)
        else:
            out = re.sub(r'\*\*', '', self.command)
        return out if len(out) <= limit else out[:limit - 3] + '...'

    def name(self, limit=60):
        if self.kind != 'row' or not self.codes:
            out = re.sub(r'[*`]', '', self.command).strip(' :')
        else:
            out = canonical(self.codes[0])
        out = out if len(out) <= limit else out[:limit - 3] + '...'
        if self.kind == 'row' and len(self.codes) > 1:
            out += ' (+%d)' % (len(self.codes) - 1)
        return out


def prefix_of(heading, intro):
    """The command prefix a section gives its rows: "All start with `X`" in its intro, or a heading ending in a backticked command."""
    match = re.search(r'All start(?: with)? `([^`]+)`', intro or '')
    if match:
        return match.group(1)
    match = re.search(r':\s*`([^`]+)`\s*$', heading)
    if match:
        code = match.group(1)
        return code.split('/')[-1] if code.startswith('tools/client-test/') else code
    return ''


def lead_of(text):
    """What a paragraph or bullet names: its bold lead, or its words up to the first colon, cut short."""
    body = re.sub(r'^\s*[-*]\s+', '', text)
    bold = re.match(r'\*\*(.+?)\*\*', body)
    if bold:
        lead = bold.group(1).rstrip(' :')
        rest = body[bold.end():].lstrip(' :')
        if not CODE.search(lead):
            code = re.match(r'`[^`]+`', rest)
            if code:
                lead += ' ' + code.group(0)
        return lead
    cut = re.search(r':\s', body)
    if cut and cut.start() < 140:
        return body[:cut.start()]
    lead = body[:120]
    if lead.count('`') % 2:
        # The cut fell inside a command: keep the command whole, or a long one stops naming its row (check-held-spin's [--spin DEG]).
        close = body.find('`', 120)
        lead = body[:close + 1] if close >= 0 else lead
    return lead


def parse(text):
    """The list's entries, and the task index's rows as (tags, codes)."""
    entries, index = [], []
    headings = {}
    prefixes = {}
    pending_prefix_for = None
    in_index = False
    for number, raw in enumerate(text.split('\n'), 1):
        line = raw.rstrip()
        heading = re.match(r'^(#{1,6})\s+(.*)$', line)
        if heading:
            level = len(heading.group(1))
            title = heading.group(2).strip()
            for deeper in [key for key in headings if key >= level]:
                del headings[deeper]
                prefixes.pop(deeper, None)
            headings[level] = title
            prefixes[level] = prefix_of(title, '')
            pending_prefix_for = level
            in_index = title.lower() == INDEX_HEADING.lower()
            continue
        if not line.strip():
            continue
        if pending_prefix_for is not None and not line.startswith('|'):
            found = prefix_of('', line)
            if found:
                prefixes[pending_prefix_for] = found
        pending_prefix_for = None
        if not any(key > 1 for key in headings):
            continue  # the intro, before the first section
        path = ' > '.join(headings[key] for key in sorted(headings) if key > 1)
        prefix = ' '.join(prefixes[key] for key in sorted(prefixes) if prefixes[key])
        if in_index:
            if line.startswith('|'):
                row = cells(line)
                if len(row) >= 2 and not re.match(r'^:?-+:?$', row[0]) and row[0].lower() not in ('task', 'what you want'):
                    index.append((row[0], [canonical(code) for code in CODE.findall(row[1])], number))
            continue
        if line.startswith('|'):
            row = cells(line)
            if len(row) < 2 or re.match(r'^:?-+:?$', row[0]) or row[0] in ('Command', 'Script', 'Key'):
                continue
            entries.append(Entry(number, path, row[0], ' | '.join(row[1:]), prefix))
        elif len(line.strip()) >= 60:
            lead = lead_of(line)
            entries.append(Entry(number, path, lead, line.strip(), prefix, 'text'))
    return entries, index


def tag(entries, index):
    """Gives each task index row's words to the rows it names; returns the index's codes that name no row."""
    unmatched = []
    for task, codes, number in index:
        for code in codes:
            exact = [entry for entry in entries if any(canonical(own) == code for own in entry.codes)]
            hits = exact or [entry for entry in entries if any(canonical(own).startswith(code + ' ') for own in entry.codes)]
            if not hits:
                unmatched.append((number, code))
            for entry in hits:
                entry.tags.append(task)
    return unmatched


def read_synonyms(path):
    table = {}
    if not os.path.exists(path):
        return table
    with open(path, encoding='utf-8') as handle:
        for raw in handle:
            line = raw.split('#', 1)[0].strip()
            if ':' not in line:
                continue
            key, _, rest = line.partition(':')
            keys = words(key, COMMAND_STOP)
            for word in keys[:1] if len(keys) > 1 and keys[0] == key.strip().lower() else keys:
                table.setdefault(word, [])
                for synonym in rest.replace(',', ' ').split():
                    for each in words(synonym, COMMAND_STOP):
                        if each != word and each not in table[word]:
                            table[word].append(each)
    return table


class Index:
    def __init__(self, entries):
        self.entries = entries
        self.fields = []
        counts = {}
        for entry in entries:
            # A row's command keeps its own words; a paragraph's lead is prose and drops the stop words.
            stop = COMMAND_STOP if entry.kind == 'row' else STOP
            command = set(words(entry.command + ' ' + ' '.join(entry.codes), stop))
            tags = set(words(' '.join(entry.tags)))
            section = set(words(entry.path + ' ' + entry.prefix))
            text = words(entry.text)
            freq = {}
            for word in text:
                freq[word] = freq.get(word, 0) + 1
            self.fields.append((command, tags, section, freq, len(text)))
            for word in command | tags | section | set(freq):
                counts[word] = counts.get(word, 0) + 1
        total = max(1, len(entries))
        self.idf = {word: math.log(1 + total / count) for word, count in counts.items()}
        self.rare = math.log(1 + total)

    def term(self, i, word, partial=True, weak=False):
        command, tags, section, freq, length = self.fields[i]
        idf = self.idf.get(word, self.rare)
        if weak:
            return idf * COMMAND_WEIGHT * WEAK if word in command else 0.0
        score = 0.0
        if word in command:
            score += COMMAND_WEIGHT
        elif partial and len(word) >= 4 and any(part_of(word, token) for token in command):
            score += COMMAND_WEIGHT * PARTIAL
        if word in tags:
            score += TAG_WEIGHT
        if word in section:
            score += SECTION_WEIGHT
        if word in freq:
            score += TEXT_WEIGHT * (1 + math.log(freq[word])) / (1 + length / 300.0)
        return idf * score

    def matched(self, i, concepts):
        """How many of the question's words (each or one of its synonyms) a row has."""
        return sum(1 for word, synonyms, weak in concepts if not weak and
                   (self.term(i, word) > 0 or any(self.term(i, synonym, partial=False) > 0 for synonym in synonyms)))

    def rank(self, concepts):
        ranked = []
        strong = max(1, sum(1 for concept in concepts if not concept[2]))
        for i in range(len(self.entries)):
            total, matched = 0.0, 0
            for word, synonyms, weak in concepts:
                if weak:
                    total += self.term(i, word, weak=True)
                    continue
                best = self.term(i, word)
                for synonym in synonyms:
                    best = max(best, SYNONYM_WEIGHT * self.term(i, synonym, partial=False))
                if best > 0:
                    matched += 1
                    total += best
            if total > 0:
                total *= (0.4 + 0.6 * matched / strong)
                ranked.append((total, i))
        ranked.sort(key=lambda pair: (-pair[0], self.entries[pair[1]].line))
        return ranked


def concepts_of(query, synonyms):
    """The question's words as (word, synonyms, weak): a stop word is weak, looked for in commands only (use in debug use)."""
    out, seen = [], set()
    for word in words(query, QUESTION_STOP):
        if word in seen:
            continue
        seen.add(word)
        weak = word in STOP_STEMS
        out.append((word, [] if weak else synonyms.get(word, []), weak))
    return out


def snippet(text, limit=SNIPPET):
    text = ' '.join(text.split())
    return text if len(text) <= limit else text[:limit].rsplit(' ', 1)[0] + ' ...'


# Backlog sections that hold no planned tool: what the review found built already, or left out.
NOT_PLANNED = re.compile(r'already built|left out|not a tool', re.I)


def read_backlog(path):
    """The backlog's planned tools as (ids, title, text, state): each table row or bullet holding an id such as n1202j-some-tool,
    outside the sections of tools built already or left out. The ids are those before its title (two ideas built as one carry both);
    the title is its bold lead, else a table row's cell after the id, else its words after the ids. The state is "being built" under
    a heading that starts so, else "not built yet"."""
    if not os.path.exists(path):
        return None
    out = []
    heading = ''
    with open(path, encoding='utf-8') as handle:
        for raw in handle:
            line = raw.strip()
            if line.startswith('#'):
                heading = line.lstrip('#').strip()
                continue
            if NOT_PLANNED.search(heading):
                continue
            if not (line.startswith('|') or re.match(r'^[-*]\s', line)):
                continue
            body = re.sub(r'^[-*]\s+', '', line)
            bold = re.search(r'\*\*(.+?)\*\*', body)
            if line.startswith('|'):
                row = [cell for cell in cells(line) if cell]
                where = next((k for k, cell in enumerate(row) if ID.search(cell)), None)
                if where is None:
                    continue
                ids = ID.findall(row[where])
                title = row[where + 1] if where + 1 < len(row) else ID.sub('', row[where])
            else:
                cut = bold.start() if bold else (re.search(r':\s', body).start() if re.search(r':\s', body) else len(body))
                ids = ID.findall(body[:cut])
                if not ids:
                    continue
                title = bold.group(1) if bold else body[cut:]
            title = snippet(re.sub(r'[*`]', '', title).strip(' :-|.'), 100)
            state = 'being built' if heading.lower().startswith('being built') else 'not built yet'
            out.append((' + '.join(dict.fromkeys(ids)), title, line, state))
    return out


def backlog_matches(path, concepts, top=3):
    """The planned tools that fit the question: near the best one's score, and with two thirds of its words at least (a backlog row
    is long and names many things, so a single shared word is no match)."""
    items = read_backlog(path)
    if not items:
        return []
    entries = [Entry(0, '', ids + ' ' + title, text, '') for ids, title, text, state in items]
    index = Index(entries)
    ranked = index.rank(concepts)
    if not ranked:
        return []
    floor = max(GOOD_SCORE, BACKLOG_NEAR * ranked[0][0])
    need = math.ceil(sum(1 for concept in concepts if not concept[2]) * 2 / 3)
    return [items[i] for score, i in ranked[:top] if score >= floor and index.matched(i, concepts) >= need]


def rel(path):
    try:
        return os.path.relpath(path, ROOT) if os.path.isabs(path) and path.startswith(ROOT) else path
    except ValueError:
        return path


def show_names(entries, section=None):
    groups = {}
    order = []
    for entry in entries:
        if section and section.lower() not in entry.path.lower():
            continue
        if entry.path not in groups:
            groups[entry.path] = []
            order.append(entry.path)
        groups[entry.path].append(entry)
    if not order:
        print('No section matches %r. Sections: %s' % (section, '; '.join(sorted({entry.path for entry in entries}))))
        return
    for path in order:
        print('## ' + path)
        if section:
            for entry in groups[path]:
                print('%5d  %s' % (entry.line, entry.shown(110)))
            continue
        line = ''
        for entry in groups[path]:
            item = '%d %s' % (entry.line, entry.name(48))
            if line and len(line) + len(item) + 3 > 150:
                print('  ' + line)
                line = ''
            line = item if not line else line + ' · ' + item
        if line:
            print('  ' + line)


def show_line(text, entries, number, list_path):
    lines = text.split('\n')
    if number < 1 or number > len(lines):
        print('Line %d is outside %s (%d lines).' % (number, rel(list_path), len(lines)))
        return 2
    path = next((entry.path for entry in entries if entry.line == number), None)
    if path is None:
        above = [entry for entry in entries if entry.line <= number]
        path = above[-1].path if above else ''
    if path:
        print('[%s]' % path)
    print('%d: %s' % (number, lines[number - 1]))
    return 0


def log_miss(path, query, best):
    """Appends a question with no good match; a log that cannot be written never stops a lookup."""
    try:
        os.makedirs(os.path.dirname(path) or '.', exist_ok=True)
        with open(path, 'a', encoding='utf-8') as handle:
            handle.write('%s\t%.2f\t%s\n' % (datetime.date.today().isoformat(), best, ' '.join(query.split())))
    except OSError:
        pass


def show_misses(path):
    """The logged misses grouped by question, most asked first, with the last date and the best score seen."""
    if not os.path.exists(path):
        print('No misses logged yet (%s).' % path)
        return 0
    groups = {}
    with open(path, encoding='utf-8') as handle:
        for line in handle:
            fields = line.rstrip('\n').split('\t')
            if len(fields) != 3:
                continue
            date, score, query = fields
            key = query.lower()
            count, last, best, first = groups.get(key, (0, '', 0.0, query))
            try:
                value = float(score)
            except ValueError:
                value = 0.0
            groups[key] = (count + 1, max(last, date), max(best, value), first)
    if not groups:
        print('No misses logged yet (%s).' % path)
        return 0
    print('Questions with no good match (%s), most asked first: add a synonym to %s or a task row to "%s".'
          % (path, rel(WORDS), INDEX_HEADING))
    for count, last, best, query in sorted(groups.values(), key=lambda g: (-g[0], g[3].lower())):
        print('%4dx  %s  best %.2f  %s' % (count, last, best, query))
    return 0


def main(argv=None):
    parser = argparse.ArgumentParser(description='Finds the debug tool for a task in docs/debug-commands.md.')
    parser.add_argument('words', nargs='*', help='what you want to do, in plain words')
    parser.add_argument('--top', type=int, default=8)
    parser.add_argument('--line', type=int)
    parser.add_argument('--names', action='store_true')
    parser.add_argument('--section')
    parser.add_argument('--file', default=LIST)
    parser.add_argument('--backlog', default=BACKLOG)
    parser.add_argument('--words', dest='words_file', default=WORDS)
    parser.add_argument('--misses', action='store_true', help='print the logged questions with no good match, most asked first')
    parser.add_argument('--misses-file', default=MISSES)
    args = parser.parse_args(argv)
    if args.misses:
        return show_misses(args.misses_file)
    with open(args.file, encoding='utf-8') as handle:
        text = handle.read()
    entries, index = parse(text)
    tag(entries, index)
    list_name = rel(args.file)
    if args.line is not None:
        return show_line(text, entries, args.line, args.file)
    if args.names or args.section:
        show_names(entries, args.section)
        return 0
    if not args.words:
        parser.print_usage()
        print('Say what you want to do, such as: python3 tools/debug_lookup.py move a ship. Or --names for the whole list in short.')
        return 2
    query = ' '.join(args.words)
    concepts = concepts_of(query, read_synonyms(args.words_file))
    if not concepts:
        print('No words to look for in %r. Try --names for every tool in short.' % query)
        return 0
    ranked = Index(entries).rank(concepts)
    good = [pair for pair in ranked if pair[0] >= GOOD_SCORE]
    if not good:
        log_miss(args.misses_file, query, ranked[0][0] if ranked else 0.0)
        print('No good match for %r in %s.' % (query, list_name))
        if ranked:
            print('The closest, weakly:')
        shown = ranked[:3]
    else:
        print('Best matches for %r in %s:' % (query, list_name))
        shown = good[:max(1, args.top)]
    for score, i in shown:
        entry = entries[i]
        print('')
        print('%5d  %s' % (entry.line, entry.path))
        print('       %s' % entry.shown())
        print('       %s' % snippet(entry.text))
    planned = backlog_matches(args.backlog, concepts)
    if planned:
        print('')
        print('Planned, not built yet:')
        for ids, title, _, state in planned:
            print('  %s: %s %s (approved, see %s)' % (state, ids, title, rel(args.backlog)))
    print('')
    if shown:
        example = entries[shown[0][1]].line
        print("Read a row whole: python3 tools/debug_lookup.py --line N (or sed -n 'Np' %s), e.g. --line %d." % (list_name, example))
    if not good:
        print('Try other words, or python3 tools/debug_lookup.py --names for every tool in short (--section TEXT for one section).')
    return 0


if __name__ == '__main__':
    sys.exit(main())
