#!/usr/bin/env python3
"""Builds docs/known-issues.md from docs/known-issues/, one file per known issue, so two branches that each fix or add an issue never
edit the same lines (the owner, 2026-11-28: every sweep branch edited the one list, and each ship after the first stopped on a merge).

    python3 tools/known_issues.py            write docs/known-issues.md
    python3 tools/known_issues.py --check    fail if docs/known-issues.md is not what the files make (tools/verify.sh runs this)
    python3 tools/known_issues.py --new SLUG "AREA" "TEXT" [--status WORD] [--waits "WHAT"] [--checked YYYY-MM-DD] [--reachable WORD]
                                             write a new issue's file and the list again (the owner's idea n1128f-ki-new), with
                                             any of the four fields (ki-new-fields)
    python3 tools/known_issues.py --stale [--names-only] [AREA]
                                             read-only: the names an issue gives that are gone, and the commits since its date
                                             that touched the files it names, most-moved first (n1201c, n1130g, t1123b)
    python3 tools/known_issues.py --sweep [--fixable] [AREA]
                                             read-only: the open issues to work next, never-checked first, then oldest-checked,
                                             with an age in days; status blocked or answered is skipped (n1130y-ki-waits-line);
                                             --fixable also skips one with a "waits:" field or naming an owner's row that is not
                                             in docs/history/running-decisions-answered.md yet (n1217q-idea-sweep-fixable)
    python3 tools/known_issues.py --land TREE
                                             for tools/land.sh: prints the git tree TREE with its list built from its own files (the
                                             same id when it was right already), touching no checkout. Two branches that each fix an
                                             issue merge without a conflict into a list whose count is one too high (2026-12-21)

An issue's file may carry four optional fields, each a line right under the area line, in any order: "status: " and one of open,
narrowing, blocked, answered (open when left out); "waits: " and what it waits on (an owner's row id, a mod update, another issue);
"checked: " and the day it was last checked, YYYY-MM-DD; "reachable: " and yes, no or unchecked, whether a player can reach it in play
(the owner's Build it on n1213a-idea-known-issue-reachable: an issue a test found by calling code directly, past the game's own rules,
says so before it becomes a build). A bad status word or day, an empty or doubled field is refused with the file
named. They are not part of the issue's text: the build puts them after it as a short tail, "(blocked; waits: X; checked DAY)", and a
file without them builds the line it always did. --stale reads a "checked:" day as the issue's date when it is the newest.

--new writes docs/known-issues/SLUG.md (SLUG-2.md and on when that is taken): the area line, a blank line and TEXT ending with
(`SLUG`, today's date), then builds the list. SLUG is the PR's slug; AREA must be one of the open headings of _layout.md with a
"<!-- issues -->" line, not one under "Fixed since" (a wrong one is refused with the list of open ones). It prints the file's path.
--status, --waits, --checked and --reachable write those fields under the area line, so a new issue starts with them and --sweep reads it right
with no pass to fill them in later; a bad value is refused as in any file, and the file is not kept.

An issue's file is docs/known-issues/NAME.md: a first line "area: " and the heading of its area as docs/known-issues/_layout.md has it,
a blank line, then the issue, one paragraph (its lines are joined). The issues that were lines of the list when it was split are
named for their line, L17.md and so on; a new one is named for the slug of the PR that adds it (two in one PR: SLUG-2.md). A PR that
fixes an issue deletes its file; one that narrows it edits the file. docs/known-issues/_layout.md holds the rest of the page: its
header, its headings in order and their opening lines, each heading's issues going where its "<!-- issues -->" line is. In an area the
L files come first by number, then the others by name. Never edit docs/known-issues.md itself: the next build writes over it, and
tools/ship.sh builds it again after merging main.

--stale builds and writes nothing. For each open issue (those under "Fixed since" are kept records and skipped; AREA, any part of an
area's heading, narrows it) it takes the issue's date (the newest YYYY-MM-DD in its text: the "(`SLUG`, date)" ending, or a later
"Checked DATE"; "no date" otherwise) and its backticked names: a path (space/hold/Holds.java, tools/fault.py, space/hold), a class
(Holds), a member (Holds.holds, Holds#holds, GravityFields.poseOf), a method or test name (holds(), aFieldOnAVessel...), a class by its folder (ship/MagClamps, link/ClipsFreed.freedIn).
A one-part folder, build/ or run/ and a folded docs/progress/ note are not followed. A folder naming more than WIDE (100)
files (client/, docs/) is not followed; an area folder such as space/hold (45) is. An issue's area line is not read. A class is ours
when a tracked src/ file is named for it; its member is gone when the word is no longer in that file: those, and a path no tracked file
has, are the "names of ours gone". A class, method or test name that is no word of a src/ Java file or a tools/ script is counted apart,
"not in src/ or tools/ (another mod's, or gone)" (a restart test's NAME is found as NAMEBeforeRestart); a class used in src/ but not
ours (vanilla, Create, Sable) is not checked further. A word is followed to the files that hold it (SPREAD, three, at most), leaving
out a datagen provider when another file holds it too.
Slugs, commands, snippets and lower-case words are not names. Then, from one "git log --first-parent -p" for all the issues (about 3 s
on the whole list): the commits on HEAD after the end of the issue's day that touched the files its names resolve to, and of those the
ones that changed a line holding the name of one of its members, methods or tests that is ours (marked "*", shown first; a bare
class name is on too many lines to count), five shown with the counts. The issues with the most
commits naming them come first, then by commits; the untouched ones, those naming no file, those whose only names were too wide to
follow (with their counts) and those with no date are summed up in a line each. --names-only prints only the gone names and runs no
git log.
"""
import datetime
import io
import os
import re
import subprocess
import sys
import tarfile
import tempfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FOLDER = os.path.join(ROOT, 'docs', 'known-issues')
LAYOUT = os.path.join(FOLDER, '_layout.md')
OUT = os.path.join(ROOT, 'docs', 'known-issues.md')
MARK = '<!-- issues -->'
# Where the build writes how many issues are open now (the owner's answer n1201a-p-ki-tidy: the header's "189 open" was the 11-18
# triage's count and went stale).
COUNT = '<!-- count -->'
HEADING = re.compile(r'^(#{2,3}) (.+)$')
NAME = re.compile(r'^[A-Za-z0-9][A-Za-z0-9_.-]*\.md$')


class Bad(Exception):
    """A file the list can't be built from, with what is wrong with it."""


# Optional fields, each a line right under the area line (n1130y-ki-waits-line, n1201c-ki-status-line, n1130y-ki-checked-age): what an
# issue waits on, its triage status and the day it was last checked. They stay out of the issue's text; the build shows them as a tail.
FIELDS = ('status', 'waits', 'checked', 'reachable')
# The status words: open (the default: work it), narrowing (part fixed or being cut down; work it), blocked (it waits on something
# outside the code: an owner's row, another mod, a repeat) and answered (the owner gave it an answer such as Later or Keep). A sweep
# (--sweep) skips the last two.
STATUSES = ('open', 'narrowing', 'blocked', 'answered')
SKIPPED = ('blocked', 'answered')
# Whether a player can reach the issue in play (n1213a-idea-known-issue-reachable): yes, no (only a test or a command gets there), or
# unchecked.
REACHABLE = ('yes', 'no', 'unchecked')
FIELD = re.compile(r'^([a-z]+): ?(.*)$')


def read_issue(path):
    """(area, text, fields) of one issue's file; fields is {name: value} of the optional lines under the area line."""
    where = os.path.relpath(path, ROOT)
    with open(path, encoding='utf-8-sig') as f:
        lines = f.read().replace('\r\n', '\n').split('\n')
    if not lines or not lines[0].startswith('area: '):
        raise Bad(f'{where}: the first line is not "area: " and its area')
    area = lines[0][len('area: '):].strip()
    rest = lines[1:]
    fields = {}
    while rest and rest[0].strip():
        field = FIELD.match(rest[0].strip())
        if not field or field.group(1) not in FIELDS:
            if fields:
                raise Bad(f'{where}: "{rest[0].strip()[:40]}" is no field ({", ".join(FIELDS)}) and no blank line ends them')
            raise Bad(f'{where}: no blank line after the area line')
        key, value = field.group(1), field.group(2).strip()
        if key in fields:
            raise Bad(f'{where}: the field "{key}:" is there twice')
        if not value:
            raise Bad(f'{where}: the field "{key}:" is empty')
        if key == 'status' and value not in STATUSES:
            raise Bad(f'{where}: "status: {value}" is not one of {", ".join(STATUSES)}')
        if key == 'reachable' and value not in REACHABLE:
            raise Bad(f'{where}: "reachable: {value}" is not one of {", ".join(REACHABLE)}')
        if key == 'checked':
            try:
                if not re.match(r'^\d{4}-\d\d-\d\d$', value):
                    raise ValueError
                datetime.date.fromisoformat(value)
            except ValueError:
                raise Bad(f'{where}: "checked: {value}" is not a day as YYYY-MM-DD') from None
        fields[key] = value
        rest = rest[1:]
    body = [line.strip() for line in rest]
    while body and not body[-1]:
        body.pop()
    while body and not body[0]:
        body.pop(0)
    if '' in body:
        raise Bad(f'{where}: a second paragraph; an issue is one paragraph, one line of the list')
    text = ' '.join(body)
    if not text:
        raise Bad(f'{where}: no issue after the area line')
    if text.startswith('- '):
        raise Bad(f'{where}: the issue starts with "- "; the list adds that')
    return area, text, fields


def tail(fields):
    """The short tail the built list puts after an issue's text: "(blocked; waits: X; checked 2026-12-10)", or "" with no fields."""
    parts = ([fields['status']] if 'status' in fields else []) + ([f'waits: {fields["waits"]}'] if 'waits' in fields else []) \
        + ([f'checked {fields["checked"]}'] if 'checked' in fields else []) \
        + ([f'reachable in play: {fields["reachable"]}'] if 'reachable' in fields else [])
    return f' ({"; ".join(parts)})' if parts else ''


def order(name):
    """L files by number first, then the rest by name."""
    found = re.match(r'^L(\d+)\.md$', name)
    return (0, int(found.group(1)), name) if found else (1, 0, name)


def issues():
    """{area: [(name, text, fields)]} from the folder, each area in its order."""
    out = {}
    for name in sorted(os.listdir(FOLDER), key=order):
        # _layout.md and other notes start with "_"; a dotfile or an editor's backup is no one's issue. Any other name must be NAME, so
        # an issue saved as SLUG.MD or SLUG.txt is refused rather than left out of the list without a word.
        if name.startswith(('_', '.')) or name.endswith('~'):
            continue
        if not NAME.match(name):
            raise Bad(f'docs/known-issues/{name}: an issue\'s file is NAME.md, the name only letters, digits, "-", "_" and "."')
        area, text, fields = read_issue(os.path.join(FOLDER, name))
        out.setdefault(area, []).append((name[:-3], text, fields))
    return out


def build():
    """The text of docs/known-issues.md."""
    with open(LAYOUT, encoding='utf-8-sig') as f:
        layout = f.read().replace('\r\n', '\n').split('\n')
    found = issues()
    areas = []
    marked = set()
    out = []
    area = None
    fixed = False
    counted = {'open': 0, 'look': 0, 'fixed': 0}
    count_at = None
    for line in layout:
        if line.strip() == COUNT:
            if count_at is not None:
                raise Bad(f'docs/known-issues/_layout.md: two "{COUNT}" lines')
            count_at = len(out)
            out.append(line)
            continue
        heading = HEADING.match(line)
        if heading:
            area = (heading.group(2) or "").strip()
            if area in areas:
                raise Bad(f'docs/known-issues/_layout.md: the heading "{area}" is there twice')
            areas.append(area)
            if heading.group(1) == '##':
                fixed = area.startswith('Fixed since')
        if line.strip() == MARK:
            if area is None:
                raise Bad(f'docs/known-issues/_layout.md: a "{MARK}" line before any heading')
            if area in marked:
                raise Bad(f'docs/known-issues/_layout.md: two "{MARK}" lines under "{area}"')
            marked.add(area)
            listed = found.pop(area, [])
            counted['fixed' if fixed else 'look' if area.startswith('Still to look at') else 'open'] += len(listed)
            for name, text, fields in listed:
                # What was fixed by the split's day is kept as it was; a fix since deletes its issue's file, so nothing new goes there.
                if fixed and not re.match(r'^L\d+$', name):
                    raise Bad(f'docs/known-issues/{name}.md: its area "{area}" is under "Fixed since", the record kept from the split; '
                              'a fix deletes its issue\'s file instead, and a new issue goes under an open area')
                out.append(f'- {text}{tail(fields)} ([{name}](known-issues/{name}.md))')
            continue
        out.append(line)
    if found:
        names = ', '.join(f'{name} ("{area}")' for area, listed in found.items() for name, _, _ in listed)
        raise Bad(f'no heading of docs/known-issues/_layout.md with a "{MARK}" line is the area of: {names}. The areas are: '
                  + '; '.join(areas))
    if count_at is not None:
        out[count_at] = (f"**{counted['open'] + counted['look']} open now** (written by the build): {counted['open']} issues, and "
                         f"{counted['look']} things still to look at in a running game; {counted['fixed']} fixed ones are kept as a "
                         "record at the end.")
    return '\n'.join(out)


def landed(tree):
    """The id of git tree `tree` with docs/known-issues.md built from the tree's own files: `tree` itself when that is what it holds."""
    global FOLDER, LAYOUT
    def run(*args, env=None, data=None):
        return subprocess.run(['git', *args], cwd=ROOT, capture_output=True, check=True, env=env, input=data).stdout
    if not run('ls-tree', tree, 'docs/known-issues/_layout.md'):
        return tree
    kept = FOLDER, LAYOUT
    with tempfile.TemporaryDirectory() as spare:
        with tarfile.open(fileobj=io.BytesIO(run('archive', tree, 'docs/known-issues'))) as files:
            files.extractall(spare, filter='data')
        FOLDER = os.path.join(spare, 'docs', 'known-issues')
        LAYOUT = os.path.join(FOLDER, '_layout.md')
        try:
            text = build().encode('utf-8')
        finally:
            FOLDER, LAYOUT = kept
        blob = run('hash-object', '-w', '--stdin', data=text).decode().strip()
        env = dict(os.environ, GIT_INDEX_FILE=os.path.join(spare, 'index'))
        run('read-tree', tree, env=env)
        run('update-index', '--add', '--cacheinfo', f'100644,{blob},docs/known-issues.md', env=env)
        return run('write-tree', env=env).decode().strip()


def open_areas():
    """The headings of _layout.md a new issue can go under: those with a "<!-- issues -->" line, not under "Fixed since"."""
    with open(LAYOUT, encoding='utf-8-sig') as f:
        layout = f.read().replace('\r\n', '\n').split('\n')
    out = []
    area = None
    fixed = False
    for line in layout:
        heading = HEADING.match(line)
        if heading:
            area = heading.group(2).strip()
            if heading.group(1) == '##':
                fixed = area.startswith('Fixed since')
        elif line.strip() == MARK and area is not None and not fixed:
            out.append(area)
    return out


def new(slug, area, text, fields=None):
    """Writes a new issue's file for the PR slug, under area, with any of FIELDS from fields, and the list; returns 0 with its path
    printed, else 1 or 2."""
    if not re.match(r'^[a-z0-9][a-z0-9-]*$', slug):
        print(f'known_issues: "{slug}" is not a PR slug (lower-case letters, digits and "-")', file=sys.stderr)
        return 2
    areas = open_areas()
    if area not in areas:
        print(f'known_issues: "{area}" is not an open area of docs/known-issues/_layout.md. The open ones: ' + '; '.join(areas), file=sys.stderr)
        return 2
    text = ' '.join(text.split())
    if not text:
        print('known_issues: no issue to write', file=sys.stderr)
        return 2
    if text.startswith('- '):
        print('known_issues: the issue starts with "- "; the list adds that', file=sys.stderr)
        return 2
    name = f'{slug}.md'
    n = 1
    while os.path.exists(os.path.join(FOLDER, name)):
        n += 1
        name = f'{slug}-{n}.md'
    today = os.environ.get('VR_TODAY') or datetime.date.today().isoformat()
    path = os.path.join(FOLDER, name)
    with open(path, 'w', encoding='utf-8') as f:
        lines = ''.join(f'{key}: {" ".join(str(fields[key]).split())}\n' for key in FIELDS if fields and key in fields)
        f.write(f'area: {area}\n{lines}\n{text} (`{slug}`, {today})\n')
    try:
        listed = build()
    except Bad as bad:
        os.remove(path)
        print(f'known_issues: {bad}; {name} was not kept', file=sys.stderr)
        return 1
    with open(OUT, 'w', encoding='utf-8') as f:
        f.write(listed)
    print(os.path.relpath(path, ROOT))
    return 0


def area_kinds():
    """{area heading: True when it is under "Fixed since"} from _layout.md."""
    with open(LAYOUT, encoding='utf-8-sig') as f:
        layout = f.read().replace('\r\n', '\n').split('\n')
    out = {}
    fixed = False
    for line in layout:
        heading = HEADING.match(line)
        if heading:
            area = heading.group(2).strip()
            if heading.group(1) == '##':
                fixed = area.startswith('Fixed since')
            out[area] = fixed
    return out


DATE = re.compile(r'\b(20\d\d-[01]\d-[0-3]\d)\b')
TICKED = re.compile(r'`([^`\n]+)`')
WORD = re.compile(r'[A-Za-z_][A-Za-z0-9_]*')
IDENT = r'[A-Za-z_][A-Za-z0-9_]*'
CLASS = re.compile(r'^[A-Z][A-Za-z0-9_]*[a-z][A-Za-z0-9_]*$')  # Holds, GravityFields; not AFTER_SKY
MEMBER = re.compile(rf'^({IDENT}(?:[.#]{IDENT})+)(?:\(.*\))?$')
CALL = re.compile(rf'^({IDENT})\(.*\)$')
CAMEL = re.compile(r'^[a-z][a-z0-9]*[A-Z][A-Za-z0-9_]*$')  # poseOf, aFieldOnAVessel...
NOT_OURS = "not in src/ or tools/: another mod's, or gone"
UNTRACKED = {'build', 'run', 'runs', '.gradle', 'out'}  # paths in these hold no tracked file
WIDE = 100  # a path naming more files than this is not followed: client/ (410), docs/ (377); an area such as space/hold (45) is
SPREAD = 3  # a method or test name found in more files than this is not followed
FILE = re.compile(r'^[\w.-]+\.(java|py|sh|json|toml|md|lua|txt|png|mcfunction|nbt|js|kt|gradle)$')


def issue_date(text):
    """The newest date in an issue's text, or None."""
    found = DATE.findall(text)
    return max(found) if found else None


def names_of(text):
    """The backticked names of an issue that can be looked for, as (kind, name) in order, each once."""
    out = []
    for raw in TICKED.findall(text):
        token = raw.strip()
        if not token or ' ' in token or token.startswith(('/', '-', '.')) or '://' in token:
            continue
        if '/' in token:
            token = token.rstrip('/')
            last = token.rsplit('/', 1)[-1]
            # A one-part folder (client/, schematics/) is too vague to follow; build/ and run/ hold no tracked file; a progress note is
            # folded into PROGRESS.md and deleted, so its path is gone by design.
            if ('/' not in token or not re.match(r'^[\w./#-]+(\(.*\))?$', token) or token.split('/')[0] in UNTRACKED
                    or token.startswith('docs/progress/')):
                continue
            pointed = re.match(rf'^([A-Z][A-Za-z0-9_]*)(?:[.#]({IDENT}))?(?:\(.*\))?$', last)
            if FILE.match(last) or not pointed:
                kind = ('path', token)
            else:  # ship/MagClamps or link/ClipsFreed.freedIn: a class by its folder, and maybe its member
                folder = token.rsplit('/', 1)[0]
                kind = ('member' if pointed.group(2) else 'class',
                        f'{folder}/{pointed.group(1)}' + (f'.{pointed.group(2)}' if pointed.group(2) else ''))
        elif FILE.match(token):
            kind = ('file', token)
        elif MEMBER.match(token) and CLASS.match(re.split(r'[.#]', token)[0]):
            kind = ('member', MEMBER.match(token).group(1).replace('#', '.'))
        elif CLASS.match(token):
            kind = ('class', token)
        elif CALL.match(token):
            kind = ('word', CALL.match(token).group(1))
        elif CAMEL.match(token):
            kind = ('word', token)
        else:
            continue
        if kind not in out:
            out.append(kind)
    return out


def git(*args):
    done = subprocess.run(['git', *args], cwd=ROOT, capture_output=True, text=True)
    if done.returncode != 0:
        raise Bad(f'git {" ".join(args)} failed: {done.stderr.strip()}')
    return done.stdout


class Tree:
    """The tracked files of the work tree, and which src/ Java file holds which of the words asked for."""

    def __init__(self, wanted):
        self.files = [f for f in git('ls-files', '-z').split('\0') if f]
        self.java = [f for f in self.files if f.startswith('src/') and f.endswith('.java')]
        searched = self.java + [f for f in self.files if f.startswith('tools/') and f.endswith(('.py', '.sh', '.js', '.html', '.lua'))]
        self.by_class = {}
        for f in self.java:
            self.by_class.setdefault(os.path.basename(f)[:-5], []).append(f)
        self.where = {word: [] for word in wanted}
        self.words = {}
        for f in searched:
            try:
                with open(os.path.join(ROOT, f), encoding='utf-8', errors='replace') as h:
                    found = set(WORD.findall(h.read()))
            except OSError:
                continue
            # A restart test is a pair, NAMEBeforeRestart and NAMEAfterRestart; an issue names it NAME.
            found |= {w[:-len(end)] for w in found for end in ('BeforeRestart', 'AfterRestart') if w.endswith(end)}
            self.words[f] = found
            for word in found & wanted:
                self.where[word].append(f)

    def paths(self, token):
        """Tracked files a path names: the file itself, a file it is the end of, or the files of a folder it names."""
        token = token.lstrip('./')
        exact = [f for f in self.files if f == token or f.endswith('/' + token)]
        if exact:
            return exact
        return [f for f in self.files if f.startswith(token + '/') or ('/' + token + '/') in f]

    def resolve(self, kind, name):
        """(files the name stands for, why it is gone or None, how many files it named when too many to follow, else 0). A name not
        ours but used in src/ gives no files and no why; one not in src/ or tools/ at all gives NOT_OURS."""
        if kind in ('path', 'file'):
            found = self.paths(name) if kind == 'path' else [f for f in self.files if os.path.basename(f) == name]
            # A wide folder (client/, docs/) names hundreds of files: every merge touches one, which says nothing of the issue.
            if len(found) > WIDE:
                return [], None, len(found)
            return found, (None if found else 'no such file'), 0
        if kind == 'class':
            ours = self.classes(name)
            if ours or '/' in name:
                return ours, (None if ours else 'no such file'), 0
            return [], (None if self.where.get(name) else NOT_OURS), 0
        if kind == 'member':
            parts = name.split('.')
            ours = self.classes(parts[0])
            if not ours:
                if '/' in parts[0]:
                    return [], 'no such file', 0
                return [], (None if self.where.get(parts[0]) else NOT_OURS), 0
            # The member is the part after the last class part: Holds.Entry.read is read in Holds.java.
            member = named_word(kind, name)
            if any(member in self.words.get(f, ()) for f in ours):
                return ours, None, 0
            # Gone, but its class is ours: its files are still followed, so the commit that renamed or removed it is listed.
            return ours, f'no {member} in {", ".join(os.path.basename(f) for f in ours)}', 0
        held = self.where.get(name, [])
        # A lang key or recipe word is also in a datagen provider that most content merges touch; the file that uses it is the one meant.
        held = [f for f in held if '/datagen/' not in f] or held
        # A word in many files (a common method) says little about which ones the issue means.
        if len(held) > SPREAD:
            return [], None, len(held)
        return held, (None if held else NOT_OURS), 0

    def classes(self, name):
        """The src/ Java files of a class: Holds, or space/hold/Holds by its folder."""
        if '/' not in name:
            return self.by_class.get(name, [])
        folder, simple = name.rsplit('/', 1)
        return [f for f in self.by_class.get(simple, []) if f.endswith(f'/{folder}/{simple}.java')]


def wanted_words(names):
    out = set()
    for kind, name in names:
        if kind in ('class', 'word'):
            out.add(name.rsplit('/', 1)[-1])
        elif kind == 'member':
            out.add(name.split('.')[0].rsplit('/', 1)[-1])
    return out


def named_word(kind, name):
    """The word a commit's changed line must hold to name this name: a member's or method's or test's own name (release, LIFT_GAP,
    aFieldOnAVessel...), or None for a path or a bare class, whose name is on too many lines of the files that use it."""
    if kind == 'member':
        parts = name.split('.')
        return next((p for p in reversed(parts[1:]) if not CLASS.match(p)), parts[-1])
    return name if kind == 'word' else None


def history(since, files, words):
    """The commits of HEAD's first parents after the end of day `since` that touched any of files, each as (day, line, {file: the
    words of `words` on the lines it changed there}), newest first: one git log with patches for every issue at once."""
    if not files:
        return []
    out = git('log', '--first-parent', '--diff-merges=first-parent', '-p', '--unified=0', '--no-color', '--no-ext-diff',
              '--date=format-local:%Y-%m-%d', '--format=\x01%cd %h %s', f'--since={since}T23:59:59', 'HEAD', '--', *sorted(files))
    commits = []
    current = None
    # A file's header (diff --git, index, --- a/F, +++ b/F) runs to its first @@ hunk; in a hunk, "--- x" is a removed line "-- x" (a
    # Lua comment), so the ---/+++ lines are skipped only in the header.
    header = False
    for line in out.split('\n'):
        if line.startswith('\x01'):
            day, rest = line[1:].split(' ', 1)
            current = (day, rest, {})
            commits.append(current)
            header = False
        elif current is None:
            continue
        elif line.startswith('diff --git '):
            touched = line.split(' b/', 1)[-1]
            changed = current[2].setdefault(touched, set())
            header = True
        elif header:
            header = not line.startswith('@@')
        elif line[:1] in '+-' and current[2]:
            changed |= set(WORD.findall(line)) & words
    return commits


def stale(argv):
    """--stale [--names-only] [AREA]: prints what moved under each open issue; returns 0, or 2 for a wrong argument."""
    names_only = '--names-only' in argv
    rest = [a for a in argv if a != '--names-only']
    if len(rest) > 1 or any(a.startswith('-') for a in rest):
        print('known_issues: --stale takes --names-only and one AREA at most', file=sys.stderr)
        return 2
    kinds = area_kinds()
    if rest:
        wanted_areas = {a for a in open_areas() if rest[0].lower() in a.lower()}
        if not wanted_areas:
            print(f'known_issues: no open area has "{rest[0]}" in its heading. The open ones: ' + '; '.join(open_areas()),
                  file=sys.stderr)
            return 2
    read = []
    for area, listed in issues().items():
        if kinds.get(area, False) or (rest and area not in wanted_areas):
            continue
        for name, text, fields in listed:
            # A "checked:" field is a later check like a "Checked DATE" in the text.
            read.append((name, area, issue_date(text + ' ' + fields.get('checked', '')), names_of(text)))
    tree = Tree(set().union(*(wanted_words(n) for _, _, _, n in read)) if read else set())
    rows = []
    for name, area, date, names in read:
        files = []
        gone = []
        others = []
        wide = []
        words = set()
        for kind, token in names:
            found, why, many = tree.resolve(kind, token)
            if why == NOT_OURS:
                others.append(f'`{token}`')
            elif why:
                gone.append(f'`{token}` ({why})')
            if many:
                wide.append(f'`{token}` {many} files')
            if found and named_word(kind, token):
                words.add(named_word(kind, token))
            for f in found:
                if f not in files:
                    files.append(f)
        rows.append([name, area, date, words, files, gone, [], [], others, wide])
    followed = [r for r in rows if r[2] and r[4]]
    if not names_only and followed:
        commits = history(min(r[2] for r in followed), set().union(*(r[4] for r in followed)),
                          set().union(*(r[3] for r in followed)))
        for row in followed:
            mine = set(row[4])
            for day, line, changed in commits:
                if day <= row[2] or not mine & changed.keys():
                    continue
                row[6].append(line)
                if any(changed[f] & row[3] for f in mine & changed.keys()):
                    row[7].append(line)
    rows.sort(key=lambda r: (-len(r[7]), -len(r[6]), -len(r[5]), order(r[0] + '.md')))
    where = f' under "{rest[0]}"' if rest else ''
    # Only a name that was ours (no such file, no MEMBER in FILE) counts as gone; one in no src/ or tools/ file at all is most often
    # another mod's or vanilla's, and is counted apart.
    counts = (f'{sum(len(r[5]) for r in rows)} names of ours gone, '
              f'{sum(len(r[8]) for r in rows)} not in src/ or tools/ (another mod\'s, or gone)')
    if names_only:
        shown = [r for r in rows if r[5] or r[8]]
        print(f'known issues{where}: {len(rows)} open read; {counts}; in {len(shown)} issue{"" if len(shown) == 1 else "s"}')
        for row in shown:
            print(f'{row[0]} ({row[1]}, {row[2] or "no date"}): ' + '; '.join(row[5] + [f'{o} ({NOT_OURS})' for o in row[8]]))
        return 0
    print(f'known issues{where}: {len(rows)} open read; {sum(1 for r in rows if r[6])} with commits since their date, '
          f'{sum(1 for r in rows if r[7])} of them changing lines that name it; {counts}')
    for name, area, date, _, files, gone, commits, naming, others, _ in rows:
        if not commits and not gone and not others:
            continue
        print(f'{name} ({area}, {date or "no date"}): {len(naming)} naming it, of {len(commits)} '
              f'commit{"" if len(commits) == 1 else "s"} since on its {len(files)} file{"" if len(files) == 1 else "s"}')
        if gone:
            print('  gone: ' + '; '.join(gone))
        if others:
            print("  not in src/ or tools/ (another mod's, or gone): " + ', '.join(others))
        # The commits that changed a line naming the issue first, marked "*", then the rest; five in all.
        shown = [f'* {line}' for line in naming] + [f'  {line}' for line in commits if line not in naming]
        for line in shown[:5]:
            print('  ' + line[:150])
        if len(shown) > 5:
            print(f'  ... and {len(shown) - 5} more')
    quiet = [r for r in rows if not r[6] and not r[5] and not r[8]]
    if quiet:
        undated = [r[0] for r in quiet if not r[2]]
        unnamed = [r[0] for r in quiet if r[2] and not r[4] and not r[9]]
        # An issue whose only names were a folder or a method too wide to follow (over WIDE files, or a word in over SPREAD) is told
        # apart from one that named no file, with what was dropped.
        too_wide = [f'{r[0]} ({", ".join(r[9])})' for r in quiet if r[2] and not r[4] and r[9]]
        still = [r[0] for r in quiet if r[2] and r[4]]
        print(f'untouched since their date ({len(still)}): ' + (', '.join(still) or '-'))
        print(f'no file named to follow ({len(unnamed)}): ' + (', '.join(unnamed) or '-'))
        print(f'named only names too wide to follow ({len(too_wide)}): ' + ('; '.join(too_wide) or '-'))
        print(f'no date ({len(undated)}): ' + (', '.join(undated) or '-'))
    return 0


# A page row's id as an issue names it (n1213a-idea-known-issue-reachable, t1123b-...); a trailing '-' or '*' cut is a prefix.
ROW_ID = re.compile(r'\b[nt]1[0-2][0-9]{2}[a-z]?-[a-z0-9-]*[a-z0-9]')
ANSWERED = os.path.join(ROOT, 'docs', 'history', 'running-decisions-answered.md')

def open_rows(text, answered):
    """The page rows TEXT names that the answered archive does not hold yet: the issue waits on the owner's answer to them."""
    return sorted({row for row in ROW_ID.findall(text) if row not in answered})

def sweep(argv):
    """--sweep [--fixable] [AREA]: the open issues to work next, never-checked first (oldest issue date first among them), then
    oldest-checked first, with an age column in days; those with status blocked or answered are skipped and counted. --fixable
    (n1217q-idea-sweep-fixable: a triage pass reads only these) also skips and counts those with a "waits:" field and those naming
    an owner's row not yet in the answered archive. Returns 0, or 2 for a wrong argument."""
    fixable = '--fixable' in argv
    argv = [a for a in argv if a != '--fixable']
    if len(argv) > 1 or any(a.startswith('-') for a in argv):
        print('known_issues: --sweep takes --fixable and one AREA at most', file=sys.stderr)
        return 2
    answered = ''
    if fixable and os.path.exists(ANSWERED):
        with open(ANSWERED, encoding='utf-8') as f:
            answered = f.read()
    kinds = area_kinds()
    if argv:
        wanted_areas = {a for a in open_areas() if argv[0].lower() in a.lower()}
        if not wanted_areas:
            print(f'known_issues: no open area has "{argv[0]}" in its heading. The open ones: ' + '; '.join(open_areas()),
                  file=sys.stderr)
            return 2
    today = datetime.date.fromisoformat(os.environ.get('VR_TODAY') or datetime.date.today().isoformat())
    rows = []
    skipped = {word: [] for word in SKIPPED + (('waiting', 'on an open row') if fixable else ())}
    for area, listed in issues().items():
        if kinds.get(area, False) or (argv and area not in wanted_areas):
            continue
        for name, text, fields in listed:
            status = fields.get('status', 'open')
            if status in SKIPPED:
                skipped[status].append(name)
                continue
            if fixable and fields.get('waits'):
                skipped['waiting'].append(name)
                continue
            if fixable and open_rows(text, answered):
                skipped['on an open row'].append(name)
                continue
            checked = fields.get('checked')
            rows.append((checked or '', issue_date(text) or '', order(name + '.md'), name, area, status, checked, fields.get('waits')))
    # A never-checked one ('' sorts first) before any checked one; among those, the oldest issue date first, then by name.
    rows.sort(key=lambda r: (r[0], r[1], r[2]))
    where = f' under "{argv[0]}"' if argv else ''
    never = sum(1 for r in rows if not r[6])
    print(f'known issues to sweep{where}: {len(rows)} {"fixable" if fixable else "open"}, {never} never checked; skipped: '
          + ', '.join(f'{len(names)} {w}' for w, names in skipped.items()))
    print(f'{"age":>5}  {"status":<9}  issue (area, its date): waits')
    for _, dated, _, name, area, status, checked, waits in rows:
        age = str((today - datetime.date.fromisoformat(checked)).days) if checked else 'never'
        print(f'{age:>5}  {status:<9}  {name} ({area}, {dated or "no date"})' + (f': waits: {waits}' if waits else ''))
    return 0

def main(argv):
    if len(argv) > 1 and argv[1] in ('-h', '--help'):
        print((__doc__ or "").strip())
        return 0
    if len(argv) > 1 and argv[1] == '--new':
        usage = 'known_issues: --new takes SLUG "AREA" "TEXT", then any of --status WORD, --waits "WHAT", --checked YYYY-MM-DD, --reachable WORD'
        rest = argv[5:]
        if len(argv) < 5 or len(rest) % 2:
            print(usage, file=sys.stderr)
            return 2
        fields = {}
        for flag, value in zip(rest[::2], rest[1::2]):
            key = flag[2:] if flag.startswith('--') else ''
            if key not in FIELDS or key in fields:
                print(usage + (f' (each once; "{flag}" is given twice)' if key in fields else f' ("{flag}" is none of them)'), file=sys.stderr)
                return 2
            fields[key] = value
        return new(argv[2], argv[3], argv[4], fields)
    if len(argv) > 1 and argv[1] == '--sweep':
        try:
            return sweep(argv[2:])
        except Bad as bad:
            print(f'known_issues: {bad}', file=sys.stderr)
            return 1
    if len(argv) > 1 and argv[1] == '--stale':
        try:
            return stale(argv[2:])
        except Bad as bad:
            print(f'known_issues: {bad}', file=sys.stderr)
            return 1
    if len(argv) == 3 and argv[1] == '--land':
        try:
            print(landed(argv[2]))
        except Bad as bad:
            print(f'known_issues: {bad}', file=sys.stderr)
            return 1
        except subprocess.CalledProcessError as failed:
            print(f'known_issues: git {failed.cmd[1]} failed: {failed.stderr.decode(errors="replace").strip()}', file=sys.stderr)
            return 1
        return 0
    if len(argv) > 2 or (len(argv) == 2 and argv[1] != '--check'):
        print('known_issues: takes no argument but --check, --land TREE, --new, --stale or --sweep (-h says how it works)', file=sys.stderr)
        return 2
    try:
        text = build()
    except Bad as bad:
        print(f'known_issues: {bad}', file=sys.stderr)
        return 1
    if len(argv) == 2:
        if not os.path.exists(OUT):
            print('known_issues: there is no docs/known-issues.md: run python3 tools/known_issues.py', file=sys.stderr)
            return 1
        with open(OUT, encoding='utf-8') as f:
            if f.read() != text:
                print('known_issues: docs/known-issues.md is not what docs/known-issues/ makes. Edit the files in docs/known-issues/, never '
                      'the list, then run python3 tools/known_issues.py', file=sys.stderr)
                return 1
        return 0
    with open(OUT, 'w', encoding='utf-8') as f:
        f.write(text)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv))
