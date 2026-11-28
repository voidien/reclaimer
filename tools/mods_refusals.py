#!/usr/bin/env python3
"""Holds a branch to the refusals the Claude Code mods make (tools/claude-mods/): python3 tools/mods_refusals.py [BASE]

The owner's limit of 2026-11-28 on who may change the mods: a change that removes or weakens a refusal (any rule the guard
enforces, solo's install check) waits for the owner's Keep on the Running Decisions page; adding rules, fixing bugs and anything
else that leaves every refusal in place ships as normal. This makes that mechanical.

Each mod lists its refusals as data in tests/refusals.ts (a JSON array after the first "= ["): an id, what is tried, and words of
the refusal it must get. One test in the mod, between the lines "// refusals:begin" and "// refusals:end", holds every entry
(`claude plugin test`, which tools/verify.sh runs when a mod changes). This script compares the branch with BASE (origin/main):

  - an entry of BASE that is gone, or whose content changed, is a weakening;
  - so is any change to the test block that holds the list, and a list that is gone.

A mod may also keep a list of hidden forms in tests/hidden.ts (the guard: every way of hiding a refused command the probes of
2026-11-28 tried, with whether bash runs it), held by its test between "// hidden:begin" and "// hidden:end". There an entry gone,
or changed in anything but its limit, is a weakening, and so is a limit added or changed (a limit says the guard reads that
entry otherwise than bash, on purpose); a limit taken away strengthens the guard and needs nothing.

A weakening passes only when tools/claude-mods/approved-weakenings.md names it with the row the owner answered Keep on:

    - n1128b-guard-drop-pkill: reclaimer-guard/pkill-f

Exit status 1 with a line for each one that is not named. New entries need nothing. It cannot read the page, so the row's id is
taken on trust: the page is where the owner sees it, and every merge that touches the mods puts a row there (tools/ship.sh asks
for a "Mods row:" line in the note)."""
import json
import pathlib
import re
import subprocess
import sys

MODS = pathlib.Path("tools/claude-mods")
APPROVED = MODS / "approved-weakenings.md"
LINE = re.compile(r"^- ([nt]\d{4}[a-z]-[a-z0-9-]+): ([\w-]+)/([\w-]+)\s*$", re.M)
BLOCK = re.compile(r"^// refusals:begin\n(.*?)^// refusals:end$", re.M | re.S)
HIDDEN_BLOCK = re.compile(r"^// hidden:begin\n(.*?)^// hidden:end$", re.M | re.S)
HELD = "the-test-that-holds-the-list"
HELD_HIDDEN = "the-test-that-holds-the-hidden-list"


def at(base, path):
    """A file's text at base, or None when it is not there."""
    done = subprocess.run(["git", "show", f"{base}:{path}"], capture_output=True, text=True)
    return done.stdout if done.returncode == 0 else None


def entries(text):
    """id -> entry, from a refusals.ts: the JSON array after the first "= [". None when there is no list to read."""
    if text is None:
        return None
    start = text.find("= [")
    if start < 0:
        return None
    try:
        found = json.loads(text[start + 2:text.rindex("]") + 1])
    except ValueError:
        return None
    return {entry["id"]: entry for entry in found if isinstance(entry, dict) and "id" in entry}


def block(texts, pattern=BLOCK):
    found = [match.group(1) for text in texts if text for match in pattern.finditer(text)]
    return "\n".join(found) if found else None


def strict_change(was, now):
    return "changed" if now != was else None


def hidden_change(was, now):
    """A hidden form's change that weakens the guard: anything but its limit changed, or a limit added or changed."""
    if {k: v for k, v in now.items() if k != "limit"} != {k: v for k, v in was.items() if k != "limit"}:
        return "changed"
    if "limit" in now and now["limit"] != was.get("limit"):
        return "limit added or widened"
    return None


# The lists a mod may hold: the file, the test block that holds it, its name for that block, and what counts as weakening it.
LISTS = (("refusals.ts", BLOCK, HELD, strict_change), ("hidden.ts", HIDDEN_BLOCK, HELD_HIDDEN, hidden_change))


def mods(base):
    """The mods here or at base."""
    names = {path.parent.parent.name for path in MODS.glob("*/.claude-plugin/plugin.json")}
    listed = subprocess.run(["git", "ls-tree", "-d", "--name-only", f"{base}:{MODS}"], capture_output=True, text=True)
    return sorted(names | {name for name in listed.stdout.split() if name})


def test_files(base, mod):
    listed = subprocess.run(["git", "ls-tree", "--name-only", f"{base}:{MODS}/{mod}/tests"], capture_output=True, text=True)
    return [name for name in listed.stdout.split() if name.endswith((".test.ts", ".test.tsx"))]


def weakenings(base):
    """(mod, id, what happened) for everything the branch takes away from base's refusals and hidden forms."""
    out = []
    for mod in mods(base):
        tests = MODS / mod / "tests"
        for name, pattern, held, change in LISTS:
            before = entries(at(base, f"{MODS}/{mod}/tests/{name}"))
            if before is None:
                continue  # nothing was held at base: the mod, or this list, is new
            here = tests / name
            now = entries(here.read_text() if here.is_file() else None)
            if now is None:
                out.extend((mod, key, "its list is gone or cannot be read") for key in sorted(before))
                continue
            for key in sorted(before):
                if key not in now:
                    out.append((mod, key, "taken out"))
                else:
                    what = change(before[key], now[key])
                    if what:
                        out.append((mod, key, what))
            was = block((at(base, f"{MODS}/{mod}/tests/{test}") for test in test_files(base, mod)), pattern)
            is_now = block((path.read_text() for path in sorted(tests.glob("*.test.ts*"))), pattern) if tests.is_dir() else None
            if was is not None and was != is_now:
                out.append((mod, held, "changed or gone"))
    return out


def held_count(base, name):
    return sum(len(entries((MODS / mod / "tests" / name).read_text()) or {}) for mod in mods(base) if (MODS / mod / "tests" / name).is_file())


def main(argv):
    base = argv[0] if argv else "origin/main"
    approved = {(mod, name): row for row, mod, name in LINE.findall(APPROVED.read_text())} if APPROVED.is_file() else {}
    found = weakenings(base)
    refused = [(mod, name, what) for mod, name, what in found if (mod, name) not in approved]
    for mod, name, what in refused:
        print(f"WEAKENED  {mod}/{name}: {what}.")
    if refused:
        print("A mod change that removes or weakens a refusal waits for the owner's Keep (CLAUDE.md, workflow rule 11): put a row on the\n"
              f"Running Decisions page and wait. After the Keep, add \"- ROW-ID: MOD/ID\" to {APPROVED} for each line above.")
        return 1
    passed = f"; {len(found)} weakening{'s' if len(found) != 1 else ''} approved by a row" if found else ""
    hidden = held_count(base, "hidden.ts")
    forms = f", {hidden} hidden forms held" if hidden else ""
    print(f"ok  {held_count(base, 'refusals.ts')} refusals held{forms}{passed}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
