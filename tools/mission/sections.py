#!/usr/bin/env python3
"""Mission Control's section map and its matcher (mission-sections-map, 2026-12-04). Pure functions over tools/mission/sections.json: no
file but the map is read (and the listing of the GameTest folders, to place a class that moved into one), no command runs, and nothing is
written, except the command line below, which reads git log of origin/main.

The map names the sections of the mod (ships, held bodies, body, ...) and, for each, the paths, area words, known-issue areas, idea
headings and keywords that place a merge, a known issue, an idea or a text in it. This module places things:

  strip_subject, title_plain, title_of   a merge subject made into the plain title the owner reads (never a slug, hash or path)
  area_word                              the words a title opens with, matched to a section, a kind word or nothing
  classify_merge, classify_issue, classify_heading, classify_text   which section a thing belongs to, and how sure that is
  load_map                               reads the map, reports its errors and never raises

Order of a merge's section (the owner's map, 2026-12-04): the area word of its title, then the game sections' paths by count, then a kind
word (Docs, Tools, Tests ...), then any other path, then a keyword of the title, else "other". A kind word never beats a game path.
Perf is a tag, never a primary section; `cc` is also a tag on any merge that touches compat/cc; a merge of pure renames is tagged `moves`.

    python3 tools/mission/sections.py [--merges N [--counts]] [--why SLUG] [--area-word TEXT] [--replay-titles N] [--map FILE]

Read only, at no model cost. --merges lists the last N merges of origin/main with their section; --counts sums them by section and by how
they were placed; --why SLUG says how that merge was placed, step by step; --area-word TEXT says what a title's opening names and the three
nearest area words; --replay-titles N says how many of the last N merge titles open with a word no section knows (the warning rate of
tools/ship.sh's area-word check).
"""
import difflib
import fnmatch
import json
import os
import re
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
DEFAULT_MAP = os.path.join(HERE, "sections.json")
SHORT_LIMIT = 70   # a short title is cut at a word boundary to at most this many characters, the ellipsis counted
HOWS = ("area", "paths", "kind", "any_path", "keyword", "other")
EXTENSIONS = "java|md|json|jsonl|py|sh|toml|yml|yaml|html|js|txt|png|cfg|log|lock|mcmeta|properties"
DANGLERS = {"seed", "commit", "hash", "sha", "on", "at", "for", "from", "of", "in", "to", "by", "with", "as", "after", "before", "into", "over", "since"}
MERGE = re.compile(r"^Merge ([\w.+-]+(?:/[\w.+-]+)*)(?::\s*(.*))?$")
SLUGGY = re.compile(r"^[a-z0-9][a-z0-9._]*(?:-[a-z0-9._]+)+$")
OWNER_ID = re.compile(r"^n\d{4}[a-z]+-[\w-]+$")   # the owner's row ids, n1201a-d-guard-pointers
SHORT_ID = re.compile(r"^[a-z]-[a-z0-9-]+$")      # the tail of a list of the owner's ids, k-github-remote
IDEA_ID = re.compile(r"^(?:i\d{3}|ap-[a-z0-9-]+)$")  # an approved idea's id (i089) or an action point's (ap-speed-cap)
IDEA_REF = re.compile(r"\(\s*(?:the\s+)?(?:approved\s+)?ideas?\s+i\d{3}\s*\)", re.I)   # '(approved idea i166)'
SNAKE = re.compile(r"^[a-z0-9]+(?:_[a-z0-9]+)+$")  # a code name, kept_unread
FLAG = re.compile(r"^--?[a-z][\w-]*$")             # a command's flag, --answers
PLACEHOLDER = re.compile(r"^[A-Z]{1,6}$")          # the word a flag takes, DIR
DOC_STEMS = ("approved-ideas", "known-issues", "running-decisions", "debug-commands")   # docs named bare in a title, read as words
HEX_RUN = re.compile(r"[0-9a-f]{7,}")
GAMETEST_ROOT_FILE = re.compile(r"^(src/(?:main|test)/java/com/voidreclaimer/)gametest/([^/]+\.java)$")
NUMBERED = re.compile(r"\b(?:PR|Phase|part|step|item|stage)\s*[0-9]+[a-z]?\b", re.I)
SIMPLE_KEYS = ("id", "label", "name", "group", "about", "paths", "area_words", "known_issue_areas", "idea_headings",
               "keywords", "cuts_across", "design_docs", "world")
GROUPS = ("game", "dev")
WORLDS = ("blocks", "bodies", "earth", "factory", "ships", "space", "none")


def norm(text):
    """Lower case, punctuation as a space, and each word without a plural s: 'Black holes' and 'black hole' are one word."""
    words = re.sub(r"[^a-z0-9]+", " ", str(text).lower()).split()
    return " ".join(w[:-1] if len(w) > 3 and w.endswith("s") and not w.endswith(("ss", "us", "is")) else w for w in words)


class SectionMap:
    """The loaded map: `sections` in the map's order, lookups made once, and `errors` (empty when the map is sound)."""

    def __init__(self, data=None, errors=None):
        self.errors = list(errors or [])
        self.sections = []
        self.by_id = {}
        self.order = []
        self.kind_words = {}        # normalised word -> (as written, section id)
        self.words = {}             # normalised area word, label, id, alias -> section id
        self.word_names = {}        # normalised word -> as written, for suggestions
        self.rules = []             # (pattern, section id, length) longest first, java roots expanded
        self.ignore = []
        self.words_longest_first = []
        self.openings = []          # normalised title openings: quiet for ship.sh's warning, never a section
        self.any_area = []
        self.gametest_tree = None   # {class file name: area folder}, read once by gametest_folders()
        self.data = data or {}
        if isinstance(data, dict):
            self._build(data)

    # -- building ---------------------------------------------------------------------------------------------------------------------
    def _err(self, text):
        self.errors.append(text)

    def _build(self, data):
        roots = data.get("java_roots", [])
        if not isinstance(roots, list) or not all(isinstance(r, str) for r in roots):
            self._err("java_roots must be a list of paths")
            roots = []
        raw = data.get("sections")
        if not isinstance(raw, list) or not raw:
            self._err("sections must be a list with at least one section")
            return
        for index, sec in enumerate(raw):
            if not isinstance(sec, dict):
                self._err("section %d is not an object" % index)
                continue
            sid = sec.get("id")
            if not isinstance(sid, str) or not sid:
                self._err("section %d has no id" % index)
                continue
            if sid in self.by_id:
                self._err("id %s is twice" % sid)
                continue
            for key in SIMPLE_KEYS:
                if key not in sec:
                    self._err("%s has no %s" % (sid, key))
            if "gametest_prefixes" in sec:
                self._err("%s: gametest_prefixes is gone: a GameTest class is placed by its folder, gametest/%s/" % (sid, sid))
            if sec.get("group") not in GROUPS:
                self._err("%s: group must be one of %s" % (sid, ", ".join(GROUPS)))
            if sec.get("world") not in WORLDS:
                self._err("%s: world must be one of %s" % (sid, ", ".join(WORLDS)))
            for key in ("paths", "area_words", "known_issue_areas", "idea_headings", "keywords", "design_docs"):
                value = sec.get(key, [])
                if not isinstance(value, list) or not all(isinstance(x, str) for x in value):
                    self._err("%s: %s must be a list of text" % (sid, key))
                    sec[key] = []
            self.by_id[sid] = sec
            self.sections.append(sec)
            self.order.append(sid)
        order = data.get("order")
        if isinstance(order, list) and order != self.order:
            self._err("order does not list the sections in the same order as sections do")
        for sec in self.sections:
            sid = sec["id"]
            for name in sec.get("area_words", []) + [sec.get("label", ""), sid]:
                if name:
                    self._word(name, sid)
            rules = []
            for path in sec.get("paths", []):
                rules.extend(self._expand(path, roots))
            for pattern in rules:
                self.rules.append((pattern, sid, len(pattern.replace("*", ""))))
        for rule_id in self.order:
            self.rules.append(("src/main/java/com/voidreclaimer/gametest/%s/" % rule_id, rule_id, 10 ** 3))
        # GameTest folders that are not a section id (debug/), each naming its section; GameTestPlacementTest reads the same names.
        extra = data.get("gametest_extra_folders", {})
        if not isinstance(extra, dict):
            self._err("gametest_extra_folders must be an object")
            extra = {}
        for folder, target in extra.items():
            if folder in self.by_id:
                self._err("gametest_extra_folders: %r is already a section id, so it needs no entry" % folder)
            elif target not in self.by_id:
                self._err("gametest_extra_folders: %r names the unknown section %r" % (folder, target))
            else:
                self.rules.append(("src/main/java/com/voidreclaimer/gametest/%s/" % folder, target, 10 ** 3))
        self.rules.sort(key=lambda rule: -rule[2])
        for table in ("aliases", "retired"):
            value = data.get(table, {})
            if not isinstance(value, dict):
                self._err("%s must be an object" % table)
                continue
            for word, target in value.items():
                if target not in self.by_id:
                    self._err("%s %r names the unknown section %r" % (table, word, target))
                else:
                    self._word(word, target)
        kinds = data.get("kind_words", {})
        if not isinstance(kinds, dict):
            self._err("kind_words must be an object")
            kinds = {}
        for word, target in kinds.items():
            if target not in self.by_id:
                self._err("kind word %r names the unknown section %r" % (word, target))
            else:
                self.kind_words[norm(word)] = (word, target)
        openings = data.get("title_openings", [])
        if not isinstance(openings, list):
            self._err("title_openings must be a list")
            openings = []
        for word in openings:
            key = norm(word) if isinstance(word, str) else ""
            if key in self.words:
                self._err("the title opening %r is also an area word of %s" % (word, self.words[key]))
            elif key:
                self.openings.append(key)
        ignore = data.get("ignore_paths", [])
        self.ignore = [p for p in ignore if isinstance(p, str)] if isinstance(ignore, list) else []
        any_area = data.get("any_area_issue_areas", [])
        self.any_area = [a for a in any_area if isinstance(a, str)] if isinstance(any_area, list) else []
        self.words_longest_first = sorted(self.words, key=lambda word: (-len(word), word))

    @staticmethod
    def _expand(path, roots):
        if path.startswith("@"):
            return [root + path[1:] for root in roots]
        return [path]

    def _word(self, word, sid):
        key = norm(word)
        if not key:
            return
        known = self.words.get(key)
        if known is not None and known != sid:
            self._err("the word %r names both %s and %s" % (word, known, sid))
            return
        self.words[key] = sid
        self.word_names.setdefault(key, word)

    # -- lookups ----------------------------------------------------------------------------------------------------------------------
    @property
    def ok(self):
        return not self.errors and bool(self.sections)

    def group_of(self, sid):
        return self.by_id.get(sid, {}).get("group")

    def cuts_across(self, sid):
        return bool(self.by_id.get(sid, {}).get("cuts_across"))

    def is_ignored(self, path):
        return any(path.startswith(prefix) for prefix in self.ignore)

    def link_words(self):
        """The words a link may name a section by (mission-section-aliases: '#perf', '#computercraft'): {id: [normalised word]}, each
        section's one-word area words and aliases, and every retired id whole (so '#black-holes' still finds a section whose id moved).
        The ids are left out (the page matches them first), and so are the words of more than one word: a typed link holds one word, and
        the slim snapshot carries the list on every refresh, so it stays small (about 600 bytes)."""
        retired = self.data.get("retired") if isinstance(self.data.get("retired"), dict) else {}
        whole = {norm(word) for word in retired}
        out = {}
        for key, sid in self.words.items():
            if key == sid or (" " in key and key not in whole):
                continue
            out.setdefault(sid, []).append(key)
        return {sid: sorted(out[sid]) for sid in self.order if sid in out}

    def gametest_folders(self):
        """{class file name: its area folder} for each GameTest class in an area folder of the checkout today (gametest/ships/X.java gives
        X.java: ships); a class at the root is not in it. Read once from the folder listing (no file is opened); a
        test sets `gametest_tree` itself. Empty when there is no source tree, so a path is then placed as written."""
        if self.gametest_tree is None:
            tree = {}
            for java_root in self.data.get("java_roots", []) if isinstance(self.data.get("java_roots"), list) else []:
                base = os.path.join(ROOT, java_root, "gametest")
                if not os.path.isdir(base):
                    continue
                for name in sorted(os.listdir(base)):
                    full = os.path.join(base, name)
                    if os.path.isdir(full):
                        for _dir, _dirs, files in os.walk(full):
                            for file in files:
                                tree.setdefault(file, name)
            self.gametest_tree = tree
        return self.gametest_tree

    def _moved_gametest(self, path):
        """A path at the root of gametest/ whose class sits in an area folder today (a merge from before the GameTest split, 2026-12-04:
        gametest/ShipPortalGameTests.java) is read at its folder today (gametest/ships/ShipPortalGameTests.java), so old merges keep their
        section. A class still at the root (the harness, GameTestPlacementTest.HARNESS) or gone from the tree stays as written."""
        match = GAMETEST_ROOT_FILE.match(path)
        if not match:
            return path
        folder = self.gametest_folders().get(match.group(2))
        return path if folder is None else "%sgametest/%s/%s" % (match.group(1), folder, match.group(2))

    def path_section(self, path):
        """The section whose longest matching path holds `path` (a cuts-across section included), or None."""
        path = self._moved_gametest(path)
        for pattern, sid, _length in self.rules:
            if _matches(path, pattern):
                return sid
        return None

    def path_sections(self, path):
        """Every section a path matches, the primary candidate first: the longest match of a section that does not cut across."""
        found = []
        path = self._moved_gametest(path)
        for pattern, sid, _length in self.rules:
            if _matches(path, pattern) and sid not in found:
                found.append(sid)
        return found


def _matches(path, pattern):
    """A path pattern is a prefix; a `*` in it is a glob."""
    if "*" in pattern:
        return fnmatch.fnmatchcase(path, pattern + "*")
    return path.startswith(pattern)


def load_map(path=None):
    """The section map from `path` (the one beside this file by default). It reports its errors in `.errors` and never raises: a map that
    cannot be read comes back empty with the reason, so a caller can carry on without sections."""
    path = path or DEFAULT_MAP
    try:
        with open(path, encoding="utf-8") as handle:
            data = json.load(handle)
    except (OSError, ValueError) as error:
        return SectionMap(None, ["cannot read %s: %s" % (os.path.basename(str(path)), error)])
    if not isinstance(data, dict):
        return SectionMap(None, ["%s is not an object" % os.path.basename(str(path))])
    try:
        return SectionMap(data)
    except Exception as error:  # a wrong shape the checks above missed: a report, never a crash
        return SectionMap(None, ["cannot use %s: %s" % (os.path.basename(str(path)), error)])


# -- titles ---------------------------------------------------------------------------------------------------------------------------
def slug_of(subject):
    """The slug a merge subject names ('Merge SLUG: ...'), or None."""
    match = MERGE.match(subject.strip())
    return match.group(1) if match else None


def strip_subject(subject):
    """'Merge SLUG: SLUG: Title' and 'Merge SLUG: Title' give Title; a subject with only a slug gives ''. A plain commit subject that begins
    with a hyphenated slug and a colon loses it too."""
    text = re.sub(r"^Merge:\s*", "", subject.strip())
    match = MERGE.match(text)
    if match:
        slug, rest = match.group(1), (match.group(2) or "").strip()
        if rest.startswith(slug + ":"):
            rest = rest[len(slug) + 1:].strip()
        elif rest == slug:
            rest = ""
        return rest
    first, sep, rest = text.partition(": ")
    if sep and SLUGGY.match(first):
        return rest.strip()
    return text


def _core(token):
    """The token without the punctuation around it: ('(', 'word', ')')."""
    match = re.match(r"^([^\w/~.]*)(.*?)([^\w/~]*)$", token, re.S)
    return match.group(1), match.group(2), match.group(3)


def title_plain(title, known_slugs=()):
    """A title as the owner reads it. Returns (short, full): `full` is the cleaned title, `short` the same cut at a word boundary to at
    most 70 characters with an ellipsis. The cleaning: code spans lose their backticks; a path or command becomes its last word without
    its extension ('tools/heavy.sh' is 'heavy', "land.sh's" is "land's"); a leading '/' of a chat command goes; a hex run of 7 or more
    (a commit) goes with the 'on' or 'of' before it; so does a word that is a known slug with a hyphen (a one-word slug such as
    'formation' is also a plain word, so it stays) and one of the owner's row ids (n1201a-d-x); braces and a
    '~' go; empty brackets that were left go."""
    slugs = set(known_slugs)
    text = str(title).replace("`", "")
    text = re.sub(r"HEAD~\d*", "HEAD", text)
    for _ in range(2):
        bare = re.sub(r"^[a-z0-9][a-z0-9._]*(?:-[a-z0-9._]+)+:\s+(?=\S)", "", text.strip())
        text = bare if bare else text
    text = IDEA_REF.sub("", text)
    text = text.replace("{", " ").replace("}", " ")
    out, flag = [], False
    for token in text.split():
        lead, core, tail = _core(token)
        if flag and PLACEHOLDER.match(core):   # the word a dropped flag took
            flag = False
            if tail.strip(")] ") and out:
                out[-1] += tail.strip(")] ")
            continue
        flag = False
        bare_token = token.strip("()[],;:.")
        if FLAG.match(bare_token) and len(bare_token) > 2:   # a flag reads as its word: --answers is 'answers'
            flag = True
            out.append(lead.replace("-", "") + core.replace("-", " ") + tail)
            continue
        if not core:
            out.append(token)
            continue
        named = "/" in core or bool(re.search(r"(?<=\w)\.(?:%s)\b" % EXTENSIONS, core))
        if "/" in core:
            parts = [part for part in core.split("/") if part]
            core = parts[-1] if parts else ""
        core = re.sub(r"(?<=\w)\.(?:%s)\b" % EXTENSIONS, "", core)
        core = core.replace("~", "")
        if not core:
            continue
        if re.match(r"^[a-z0-9_]+:[a-z0-9_]", core):   # a namespaced id, void_reclaimer:blueprint: its name only
            core = core.split(":", 1)[1]
        base = re.sub(r"['\u2019]s$", "", core)
        if IDEA_ID.match(base):
            if base != core:
                out.append(lead + "another idea's" + tail)
            elif out and tail.strip(")] "):
                out[-1] += tail.strip(")] ")
            continue
        if SNAKE.match(base) or base in DOC_STEMS or (named and SLUGGY.match(base) and not (base in slugs or OWNER_ID.match(base) or _has_commit(base))):
            core = core.replace("_", " ").replace("-", " ")   # a code name or a file's name reads as words: known_issues, approved-ideas
            out.append(lead + core + tail)
            continue
        if (base in slugs and SLUGGY.match(base)) or OWNER_ID.match(base) or SHORT_ID.match(base) or _has_commit(base):
            while out and out[-1].lower().strip(",;:") in DANGLERS:
                out.pop()
            if out and ")" in tail and sum(word.count("(") - word.count(")") for word in out) > 0:
                out[-1] += ")"
            if out and tail.strip(")] "):
                out[-1] += tail.strip(")] ")
            continue
        out.append(lead + core + tail)
    text = " ".join(word for word in out if word)
    text = re.sub(r"\(\s*\)|\[\s*\]", "", text)
    text = re.sub(r"\(\s*,\s*", "(", text)
    text = re.sub(r"[,;:]\s*\)", ")", text)
    text = re.sub(r"\s+([,;:.)])", r"\1", text)
    text = re.sub(r"([,;:])(?:\s*[,;:])+", r"\1", text)
    text = re.sub(r"\s{2,}", " ", text).strip(" ,;:-")
    return _short(text), text


def _has_commit(word):
    """A hex run of 7 or more with a digit in it, alone or as a part of a hyphenated word ('ci-record-b4c0891cc')."""
    return any(HEX_RUN.fullmatch(part) and re.search(r"\d", part) for part in re.split(r"[-_]", word))


def _short(text):
    if len(text) <= SHORT_LIMIT:
        return text
    cut = text[:SHORT_LIMIT - 1]
    space = cut.rfind(" ")
    if space >= SHORT_LIMIT // 2:
        cut = cut[:space]
    return cut.rstrip(" ,;:-(") + "…"


def opening(title):
    """The words a title opens with: up to the first colon or comma ('UI redo, vanilla ...' is 'UI redo')."""
    return re.split(r"[:,]", title.strip(), maxsplit=1)[0].strip()


def title_of(subject, smap=None, section=None, known_slugs=()):
    """The plain short title of a merge subject, for the page. A leading 'Area, ' that names `section` is dropped ('Ships, the helm ...'
    under Ships is 'the helm ...'). A subject with only a slug gives the slug's words ('hint-beside-crosshair' is 'hint beside crosshair')."""
    title = strip_subject(subject)
    if not title:
        slug = slug_of(subject) or subject
        title = slug.split("/")[-1].replace("-", " ").replace("_", " ")
    if smap is not None and section:
        match = re.match(r"^([^:,]*)[:,]\s*(.+)$", title, re.S)
        if match and _lookup(smap, match.group(1)) == ("area", section):
            title = match.group(2)
    return title_plain(title, known_slugs)[0]


# -- area words -----------------------------------------------------------------------------------------------------------------------
def _lookup(smap, text):
    """('kind', id) when the text is or opens with a kind word (Docs, Tools, Tests ...; a kind word comes first, so 'Tests' is a kind and not
    the area word of Tests), ('area', id) when it is or opens with a section's word, else (None, None). A leading 'the', 'a' or 'an' is let go
    for an area word ('the UI redo ...')."""
    key = norm(NUMBERED.sub(" ", str(text)))
    if not key:
        return None, None
    for word, (_written, sid) in sorted(smap.kind_words.items(), key=lambda item: -len(item[0])):
        if key == word or key.startswith(word + " "):
            return "kind", sid
    stripped = re.sub(r"^(?:the|a|an) ", "", key)
    for candidate in (key, stripped):
        if candidate in smap.words:
            return "area", smap.words[candidate]
        for word in smap.words_longest_first:
            if candidate.startswith(word + " "):
                return "area", smap.words[word]
    return None, None


def is_title_opening(smap, text):
    """True when the text is or opens with one of the map's title_openings ('queue', 'a parked ...'): words a title may start with that keep
    tools/ship.sh quiet but place nothing, so a merge so titled goes where its files say (review r3 of ship-area-word)."""
    key = norm(NUMBERED.sub(" ", str(text)))
    stripped = re.sub(r"^(?:the|a|an) ", "", key)
    return any(candidate == word or candidate.startswith(word + " ") for candidate in (key, stripped) for word in smap.openings if candidate)


def area_word(text, smap=None):
    """What a title's opening words name: (id, suggestions). `id` is a section id, 'kind' (Docs, Tools, Tests, a CI record ...), 'opening'
    (a title opening that names no section, is_title_opening) or None;
    `suggestions` are the three nearest area words, whatever the answer. 'PR 6', 'Phase 5', 'part 2', 'step 10' and 'item 2' are ignored."""
    smap = smap or load_map()
    kind, sid = _lookup(smap, text)
    key = norm(NUMBERED.sub(" ", str(text)))
    pool = dict(smap.word_names)
    for word, (written, _sid) in smap.kind_words.items():
        pool.setdefault(word, written)
    near = difflib.get_close_matches(key, list(pool), n=3, cutoff=0.0)
    suggestions = [pool[word] for word in near]
    if kind == "area":
        return sid, suggestions
    if kind == "kind":
        return "kind", suggestions
    if is_title_opening(smap, text):
        return "opening", suggestions
    return None, suggestions


def needs_area_word(title, smap):
    """True when a merge title opens with a word no section, no kind and no title opening knows (the warning of tools/ship.sh's area-word
    check). A title with no words at all is quiet."""
    if not title.strip():
        return False
    return _lookup(smap, opening(title))[0] is None and not is_title_opening(smap, opening(title))


# -- placing things -------------------------------------------------------------------------------------------------------------------
def _file_path(entry):
    return entry[-1] if isinstance(entry, (tuple, list)) else entry


def _is_pure_rename(entry):
    return isinstance(entry, (tuple, list)) and str(entry[0]).startswith("R100")


def _keyword_scores(smap, text):
    scores = {}
    for sec in smap.sections:
        hits = 0
        for word in sec["keywords"]:
            if re.search(r"(?<![\w])%s(?![\w])" % re.escape(word), text, re.I):
                hits += 1
        if hits:
            scores[sec["id"]] = hits
    return scores


def _best(smap, counts, only=None):
    """The id with the highest count, a tie going to the earlier section of the map's order."""
    best = None
    for sid in smap.order:
        if only is not None and not only(sid):
            continue
        if counts.get(sid, 0) > 0 and (best is None or counts[sid] > counts[best]):
            best = sid
    return best


def _path_counts(smap, files):
    """Counts of paths by section: (primary candidates, tag hits). Ignored paths count for nothing; a path counts for the section of its
    longest match, unless that section only cuts across (a bench file), which is a tag and then falls to the next match."""
    counts, tagged = {}, {}
    for entry in files:
        path = _file_path(entry)
        if smap.is_ignored(path):
            continue
        found = smap.path_sections(path)
        primary = None
        for sid in found:
            if smap.cuts_across(sid):
                tagged[sid] = tagged.get(sid, 0) + 1
            elif primary is None:
                primary = sid
        if primary is not None:
            counts[primary] = counts.get(primary, 0) + 1
            if smap.by_id[primary].get("tag_when_touched"):
                tagged[primary] = tagged.get(primary, 0) + 1
    return counts, tagged


def explain_merge(subject, files, smap=None):
    """classify_merge with its working: the title, the opening and what it named, the path counts and the tags."""
    smap = smap or load_map()
    files = list(files)
    title = strip_subject(subject)
    kind, found = _lookup(smap, opening(title)) if title else (None, None)
    counts, tagged = _path_counts(smap, files)
    scores = _keyword_scores(smap, title)
    tags = set(sid for sid in tagged if smap.cuts_across(sid) or smap.by_id[sid].get("tag_when_touched"))
    for sid in scores:
        if smap.cuts_across(sid):
            tags.add(sid)
    primary, how = None, None
    if kind == "area":
        if smap.cuts_across(found):
            tags.add(found)
        else:
            primary, how = found, "area"
    if primary is None:
        game = _best(smap, counts, lambda sid: smap.group_of(sid) == "game")
        if game:
            primary, how = game, "paths"
    if primary is None and kind == "kind":
        primary, how = found, "kind"
    if primary is None:
        dev = _best(smap, counts)
        if dev:
            primary, how = dev, "any_path"
    if primary is None:
        word = _best(smap, scores, lambda sid: not smap.cuts_across(sid))
        if word:
            primary, how = word, "keyword"
    if primary is None:
        primary, how = "other", "other"
    if primary in tags and not smap.cuts_across(primary):
        tags.discard(primary)
    if files and all(_is_pure_rename(entry) for entry in files):
        tags.add("moves")
    ordered = [sid for sid in smap.order if sid in tags] + (["moves"] if "moves" in tags else [])
    return {"primary": primary, "tags": ordered, "how": how, "title": title, "opening": opening(title), "opening_kind": kind,
            "opening_id": found, "path_counts": counts, "tag_counts": tagged, "keyword_scores": scores}


def classify_merge(subject, files, smap=None):
    """Where a merge belongs: {primary, tags, how}. `files` are paths, or tuples (status, path) as `git diff --name-status` gives them
    (the new path of a rename last). `how` is area, paths, kind, any_path, keyword or other."""
    detail = explain_merge(subject, files, smap)
    return {"primary": detail["primary"], "tags": detail["tags"], "how": detail["how"]}


_TOKEN = re.compile(r"[\w.@+-]+(?:/[\w.@+-]*)+")


def _text_paths(smap, text):
    """Counts of sections for the path-like words in a text ('space/hold', 'ship/motion/CLAUDE.md')."""
    counts = {}
    for token in _TOKEN.findall(text.replace("`", " ")):
        token = token.strip("/.").split("com/voidreclaimer/")[-1]
        if not token:
            continue
        best = None
        for pattern, sid, length in smap.rules:
            rel = pattern.split("com/voidreclaimer/")[-1].strip("/").replace("*", "")
            if len(rel) < 3 or smap.cuts_across(sid):
                continue
            if token == rel or token.startswith(rel + "/") or ("/" in rel and ("/" + rel + "/") in ("/" + token + "/")):
                if best is None or len(rel) > best[0]:
                    best = (len(rel), sid)
        if best:
            counts[best[1]] = counts.get(best[1], 0) + 1
    return counts


def classify_text(text, files=(), smap=None):
    """A guess for free text (a known issue, an idea): (section or None, 'guessed'). The paths it names or lists decide first, by count; then
    the keywords and area words in it."""
    smap = smap or load_map()
    counts, _tags = _path_counts(smap, list(files))
    for sid, count in _text_paths(smap, text).items():
        counts[sid] = counts.get(sid, 0) + count
    best = _best(smap, counts, lambda sid: smap.group_of(sid) == "game") or _best(smap, counts)
    if best:
        return best, "guessed"
    scores = _keyword_scores(smap, text)
    normed = norm(text)
    for key, sid in smap.words.items():
        if len(key) > 3 and re.search(r"(?<![\w])%s(?![\w])" % re.escape(key), normed):
            scores[sid] = scores.get(sid, 0) + 1
    best = _best(smap, scores, lambda sid: not smap.cuts_across(sid) and sid != "other")
    return (best, "guessed") if best else (None, "guessed")


def _area_text(area_line):
    text = re.sub(r"^\s*area:\s*", "", str(area_line))
    return re.sub(r"\s*\(.*$", "", text).strip()


def is_any_area(area_line, smap):
    """True when a known-issue file's area line is one of the two areas that cut across every section (the strip at the top)."""
    key = norm(_area_text(area_line))
    return any(key.startswith(norm(heading)) for heading in smap.any_area)


def classify_issue(area_line, text="", files=(), smap=None):
    """Where a known issue belongs: (section or 'any_area' or 'other', 'exact' or 'guessed'). Its `area:` line is exact when it is one of a
    section's known-issue areas. A line of the strip's two areas (is_any_area) is placed by its text and paths, 'guessed', and only an
    issue with nothing to place it stays ('any_area', 'exact'). An area line nobody lists (an old Fixed since heading) is guessed from the
    text, else ('other', 'guessed')."""
    smap = smap or load_map()
    key = norm(_area_text(area_line))
    if key:
        for sec in smap.sections:
            if any(key == norm(area) for area in sec["known_issue_areas"]):
                return sec["id"], "exact"
    if is_any_area(area_line, smap):
        sid, _how = classify_text(text, files, smap)
        return (sid, "guessed") if sid else ("any_area", "exact")
    sid, _how = classify_text(text, files, smap)
    return (sid, "guessed") if sid else ("other", "guessed")


def classify_heading(heading, smap=None):
    """Where an idea heading ('Ships and stations', 'Workflow and tools') belongs: (section or None, 'exact' or 'guessed'). A heading a
    section lists is exact; else its words are guessed like any text."""
    smap = smap or load_map()
    key = norm(heading)
    for sec in smap.sections:
        if any(key == norm(h) for h in sec["idea_headings"]):
            return sec["id"], "exact"
    sid, _how = classify_text(heading, (), smap)
    return sid, "guessed"


# -- the command line -----------------------------------------------------------------------------------------------------------------
def git_merges(count, repo=ROOT, ref="origin/main"):
    """The last `count` first-parent commits of `ref`: [(short hash, subject, [(status, path)])], newest first, [] when git or the ref is
    not there. A merge's files are its changes against its first parent, renames found."""
    try:
        run = subprocess.run(["git", "-C", repo, "log", ref, "--first-parent", "-m", "-M", "--name-status", "-n", str(count),
                              "--format=%x1e%h%x1f%s"], capture_output=True, text=True, timeout=300)
    except (OSError, subprocess.SubprocessError):
        return []
    if run.returncode != 0:
        return []
    merges = []
    for block in run.stdout.split("\x1e"):
        if not block.strip():
            continue
        head, _sep, body = block.partition("\n")
        short, _sep, subject = head.partition("\x1f")
        files = []
        for line in body.splitlines():
            parts = line.split("\t")
            if len(parts) >= 2:
                files.append((parts[0], parts[-1]))
        merges.append((short.strip(), subject.strip(), files))
    return merges


def known_slugs_of(merges):
    return {slug for slug in (slug_of(subject) for _short, subject, _files in merges) if slug}


def _print_merges(merges, smap, counts_only, out):
    slugs = known_slugs_of(merges)
    by_primary, by_how, tagged = {}, {}, {}
    for short, subject, files in merges:
        result = classify_merge(subject, files, smap)
        by_primary[result["primary"]] = by_primary.get(result["primary"], 0) + 1
        by_how[result["how"]] = by_how.get(result["how"], 0) + 1
        for tag in result["tags"]:
            tagged[tag] = tagged.get(tag, 0) + 1
        if not counts_only:
            tags = (" +" + ",".join(result["tags"])) if result["tags"] else ""
            out.write("%s  %-10s %-8s%s  %s\n" % (short, result["primary"], result["how"], tags, title_of(subject, smap, None, slugs)))
    total = len(merges) or 1
    if counts_only:
        out.write("%d merges\n" % len(merges))
        for sid in smap.order:
            if by_primary.get(sid):
                out.write("  %-12s %5d  %4.1f%%\n" % (sid, by_primary[sid], 100.0 * by_primary[sid] / total))
        out.write("placed by: " + ", ".join("%s %d" % (how, by_how.get(how, 0)) for how in HOWS) + "\n")
        out.write("tags: " + (", ".join("%s %d" % item for item in sorted(tagged.items())) or "none") + "\n")
        out.write("other share: %.1f%%\n" % (100.0 * by_primary.get("other", 0) / total))


def moves(merges, old, smap):
    """The merges the map `old` places in another section than `smap`: [(short, (old section, how), (new section, how), title)]. What a
    change to the map moves, to read before it lands (review r3 of ship-area-word: 70 aliases moved 26 of 300 merges, some plainly wrong).
    Both maps run under today's code, so it cannot see what a change to the code moves (review r3 of mission-sections-gametest-paths)."""
    moved = []
    for short, subject, files in merges:
        before, after = classify_merge(subject, files, old), classify_merge(subject, files, smap)
        if before["primary"] != after["primary"]:
            moved.append((short, (before["primary"], before["how"]), (after["primary"], after["how"]), strip_subject(subject)))
    return moved


def replay_titles(merges, smap):
    """(titles with words, how many of them open with a word nobody knows, those titles)."""
    asked, unknown = 0, []
    for _short, subject, _files in merges:
        title = strip_subject(subject)
        if not title:
            continue
        asked += 1
        if needs_area_word(title, smap):
            unknown.append(title)
    return asked, unknown


def main(argv=None):
    import argparse
    parser = argparse.ArgumentParser(description="Mission Control's section map: place merges, titles and issues in sections (read only).")
    parser.add_argument("--map", help="the section map to read (default: sections.json beside this file)")
    parser.add_argument("--merges", type=int, metavar="N", help="list the last N merges of origin/main with their section")
    parser.add_argument("--counts", action="store_true", help="with --merges: only the counts by section and by how they were placed")
    parser.add_argument("--moves-from", metavar="OLD_MAP", help="with --merges: only the merges OLD_MAP places in another section than this map (both under "
                        "today's code: to see what a change to this file moves, run the old file on the old map instead)")
    parser.add_argument("--why", metavar="SLUG", help="say how the merge of that slug was placed")
    parser.add_argument("--area-word", metavar="TEXT", help="what a title's opening names, and the three nearest area words")
    parser.add_argument("--replay-titles", type=int, metavar="N", help="the share of the last N merge titles whose opening no section knows")
    args = parser.parse_args(argv)
    smap = load_map(args.map)
    out = sys.stdout
    if smap.errors:
        for error in smap.errors:
            sys.stderr.write("map: %s\n" % error)
        if not smap.sections:
            return 1
    done = False
    if args.area_word is not None:
        found, near = area_word(args.area_word, smap)
        out.write("%s\nnearest: %s\n" % (found or "none", ", ".join(near)))
        done = True
    if args.merges and args.moves_from:
        old = load_map(args.moves_from)
        if not old.sections:
            sys.stderr.write("map %s: %s\n" % (args.moves_from, "; ".join(old.errors) or "no sections"))
            return 1
        merges = git_merges(args.merges)
        moved = moves(merges, old, smap)
        out.write("%d of %d merges move\n" % (len(moved), len(merges)))
        for short, (was, was_how), (now, now_how), title in moved:
            out.write("%s  %s (%s) -> %s (%s)  %s\n" % (short, was, was_how, now, now_how, _short(title)))
        done = True
    elif args.merges:
        _print_merges(git_merges(args.merges), smap, args.counts, out)
        done = True
    if args.why:
        for short, subject, files in git_merges(5000):
            if slug_of(subject) == args.why:
                detail = explain_merge(subject, files, smap)
                out.write("%s  %s\n  title: %s\n  opening: %r names %s\n  files by section: %s\n  keywords: %s\n  placed in %s by %s; tags %s\n" % (
                    short, subject, detail["title"], detail["opening"], detail["opening_id"] or "nothing",
                    detail["path_counts"] or "none", detail["keyword_scores"] or "none", detail["primary"], detail["how"],
                    detail["tags"] or "none"))
                break
        else:
            sys.stderr.write("no merge of %s in the last 5000\n" % args.why)
            return 1
        done = True
    if args.replay_titles:
        asked, unknown = replay_titles(git_merges(args.replay_titles), smap)
        out.write("%d of %d titles open with a word no section knows (%.1f%%)\n" % (len(unknown), asked, 100.0 * len(unknown) / (asked or 1)))
        for title in unknown[:15]:
            out.write("  %s\n" % title_plain(title)[0])
        done = True
    if not done:
        out.write("%d sections: %s\n" % (len(smap.sections), ", ".join(smap.order)))
        if not smap.errors:
            out.write("the map is sound\n")
    return 1 if smap.errors else 0


if __name__ == "__main__":
    sys.exit(main())
