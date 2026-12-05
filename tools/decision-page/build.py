#!/usr/bin/env python3
"""Builds a decisions page for the owner from a JSON file of rows (the `decision-page` skill says when and how).

  python3 tools/decision-page/build.py build PAGE.json OUT.html [--new ID ...]
                                                                    the page, ready to publish; each --new names a row added on this
                                                                    build, whose "section" must be a known Mission Control section
  python3 tools/decision-page/build.py extract LIVE.html PAGE.json  the rows of a page saved from an Artifact read
  python3 tools/decision-page/build.py answer PAGE.json ID 'the boxes ticked' 'what came of it'
                                                                    moves an answered row to the top of "Answered already"
  python3 tools/decision-page/build.py answered PAGE.json DIR    the open rows with an answer in DIR (saved with the
                                                                    answers-export mod's `export_answers`: DIR/ID.json), each marked as
                                                                    recommended or not: the answers without reading them all inline
  python3 tools/decision-page/build.py trim PAGE.json ARCHIVE.md MMDD|all
                                                                    moves the answered lines from before that day (by the date in
                                                                    their row's id; a line with none is older), or all of them, to
                                                                    the top of the archive, word for word in Markdown, and the page
                                                                    names it. Since 2026-12-03 (the owner) it is always "all":
                                                                    answered rows leave the page, which only points at the archive

PAGE.json: {"title", "heading", "lead", "sections": [{"h", "s", "items": [{"id", "t", "have", "take", "opts", "section"?}]}],
"answered": ["a line of HTML", ...]}. `have`, `take` and the answered lines are HTML (<b>, <code>); the rest is plain text.
A row's optional `section` names the Mission Control section it belongs to (an id, alias or retired id of
tools/mission/sections.json, read from origin/main so a checkout that is behind still knows new ids; the file on disk is the
fallback). The page shows it as a small grey tag after the title. A row given with --new and an unknown section is refused, naming the
known ids; a row already on the page, or a rebuild, only warns, so a later change to the map never blocks a rebuild.
A row's id is the machine's mark (n for the Omen, t for the T14), the month and day, the batch's letter and a slug, as
n1116z-batch-readouts (the owner, 2026-11-16, p1116-row-letters), so two machines' rows never share an answer; a page made
before that rule, with ids such as p1116-line-width, says "legacy_ids": true. An answered line starts with its row's id
(p1116-answered-ids), so a later grep finds the answer by the id the notes cite.
"""
import html
import json
import pathlib
import re
import subprocess
import sys

REPO = pathlib.Path(__file__).resolve().parents[2]
SECTION_MAP = "tools/mission/sections.json"
TEMPLATE = pathlib.Path(__file__).resolve().parent / "template.html"
SECTIONS = re.compile(r"const SECTIONS=(\[.*?\]);\nconst answers", re.S)
RECOMMENDED = " (recommended)"
ROW_ID = re.compile(r"[nt]\d{4}[a-z]-[a-z0-9][a-z0-9-]*")
ANSWERED = re.compile(r'<section><h2 id="s-answered">.*?<ul class="done">\n?(.*?)</ul></section>', re.S)
ARCHIVE_NAMED = re.compile(r'<h2 id="s-answered">.*?kept word for word in <code>([^<]+)</code>', re.S)
LINE_DAY = re.compile(r"^<code>[nt](\d{4})[a-z]-")


def known_sections(root=REPO, ref="origin/main"):
    """The section names a row may carry: each id, alias and retired id of the map, lower case. The map is read from `ref` with
    `git show`, so a checkout that is behind still knows new ids; the file on disk under `root` is the fallback. None when neither
    can be read (the section check is then skipped)."""
    for read in (lambda: subprocess.run(["git", "-C", str(root), "show", f"{ref}:{SECTION_MAP}"], capture_output=True, text=True,
                                        timeout=20, check=True).stdout,
                 lambda: (pathlib.Path(root) / SECTION_MAP).read_text()):
        try:
            data = json.loads(read())
            names = {sec["id"] for sec in data["sections"]} | set(data.get("aliases", {})) | set(data.get("retired", {}))
            return {str(n).strip().lower() for n in names}
        except (OSError, ValueError, KeyError, TypeError, subprocess.SubprocessError):
            continue
    return None


def section_notes(page, new=(), known=None):
    """(errors, warnings) about the rows' `section`. An unknown one is an error for a row id in `new` and a warning for any other."""
    errors, warnings = [], []
    rows = [(item, item.get("id", "?")) for sec in page.get("sections", []) for item in sec.get("items", []) if "section" in item]
    for item, row in rows:
        if not isinstance(item["section"], str) or not item["section"].strip():
            errors.append(f"{row}: section is the name of a Mission Control section, as ships")
    rows = [(i, r) for i, r in rows if isinstance(i["section"], str) and i["section"].strip()]
    if not rows:
        return errors, warnings
    known = known_sections() if known is None else known
    if known is None:
        return errors, ["tools/mission/sections.json could not be read: the sections were not checked"]
    for item, row in rows:
        if item["section"].strip().lower() not in known:
            line = f"{row}: section \"{item['section']}\" is not a Mission Control section (known: {', '.join(sorted(known))})"
            (errors if row in new else warnings).append(line)
    return errors, warnings


def problems(page, new=(), known=None):
    """What is wrong with a page's rows, as lines; empty when it can be built."""
    out = section_notes(page, new, known)[0]
    if not 2 <= len(page.get("title", "").split()) <= 4:
        out.append("title: a name of two to four words")
    seen = set()
    for section in page.get("sections", []):
        if not section.get("h"):
            out.append("a section has no heading (h)")
        for item in section.get("items", []):
            row = item.get("id", "?")
            if not re.fullmatch(r"[a-z0-9][a-z0-9-]*", item.get("id", "")):
                out.append(f"{row}: an id is lower-case letters, digits and hyphens (it is the answer's key)")
            elif not page.get("legacy_ids") and not ROW_ID.fullmatch(row):
                out.append(f"{row}: an id is the machine's mark (n the Omen, t the T14), the month and day, the batch's letter and a "
                           "slug, as n1116z-batch-readouts (p1116-row-letters); a page made before that rule says \"legacy_ids\": true")
            if row in seen:
                out.append(f"{row}: the id is used twice, so the two rows would share an answer")
            seen.add(row)
            for field in ("t", "have", "take"):
                if not item.get(field):
                    out.append(f"{row}: no {field}")
            opts = item.get("opts", [])
            if len(opts) < 2:
                out.append(f"{row}: under two options (the owner asked for examples to pick from, not a yes or no)")
            if len(set(opts)) != len(opts):
                out.append(f"{row}: two options with the same words (an answer is saved by its words)")
            if not any(o.endswith(RECOMMENDED) for o in opts):
                out.append(f"{row}: no option ends \"{RECOMMENDED}\" (every row has one, the owner 2026-11-14; its section's button ticks it)")
    return out


def build(page, new=(), known=None, warnings=None):
    """The page's HTML. `new` are the ids of rows added on this build (an unknown section is refused for them); a warning about any
    other row's section is added to the list `warnings`, if one is given."""
    wrong = problems(page, new, known)
    if warnings is not None:
        warnings.extend(section_notes(page, new, known)[1])
    if wrong:
        raise ValueError("\n".join(wrong))
    answered = ""
    if not page.get("answered") and page.get("archive"):
        answered = ('<section><h2 id="s-answered">Answered already</h2><p class="sub">Answered rows leave this page (the owner, '
                    '2026-12-03). Each one is kept word for word in '
                    f'<code>{html.escape(page["archive"])}</code>, newest first, and your answers stay in this page\'s database.'
                    '</p></section>')
    elif page.get("answered"):
        sub = ("Everything you have answered, newest first, with what came of it. No boxes; here so nothing looks lost."
               if not page.get("archive") else
               "Your recent answers, newest first, with what came of it. No boxes. Older ones are kept word for word in "
               f"<code>{html.escape(page['archive'])}</code>.")
        answered = (f'<section><h2 id="s-answered">Answered already</h2><p class="sub">{sub}</p>\n<ul class="done">\n'
                    + "\n".join(f"<li>{line}</li>" for line in page["answered"]) + "\n</ul></section>")
    out = TEMPLATE.read_text()
    for key, value in (("__TITLE__", html.escape(page["title"])), ("__HEADING__", html.escape(page.get("heading", page["title"]))),
                       ("__LEAD__", html.escape(page.get("lead", ""))), ("__ANSWERED__", answered),
                       ("__SECTIONS__", json.dumps(page.get("sections", [])).replace("</", "<\\/"))):
        out = out.replace(key, value)
    return out


def extract(live):
    """The rows of a published page, from the HTML an Artifact read gives back."""
    sections = SECTIONS.search(live)
    if not sections:
        raise ValueError("no `const SECTIONS=[...]` in that file: not a decisions page")
    title = re.search(r"<title>(.*?)</title>", live, re.S)
    heading = re.search(r"<h1>(.*?)</h1>", live, re.S)
    lead = re.search(r'<p class="lead">(.*?)</p>', live, re.S)
    answered = ANSWERED.search(live)
    return {
        "title": html.unescape(title.group(1)) if title else "",
        "heading": html.unescape(heading.group(1)) if heading else "",
        "lead": html.unescape(lead.group(1)) if lead else "",
        "sections": json.loads(sections.group(1)),
        "answered": re.findall(r"<li>(.*?)</li>", answered.group(1), re.S) if answered else [],
    } | ({"archive": html.unescape(named.group(1))} if (named := ARCHIVE_NAMED.search(live)) else {})


def markdown(line):
    """An answered line as Markdown, word for word: <code> as backticks, <b> as bold, entities as their characters."""
    line = re.sub(r"<code>(.*?)</code>", lambda m: "`" + m.group(1) + "`", line, flags=re.S)
    return html.unescape(line.replace("<b>", "**").replace("</b>", "**"))


def trim(page, archive, before, today):
    """Moves the answered lines from before the day `before` (MMDD, from the date in a line's row id; a line with none is
    older than the id rule) to the top of the archive file's text `archive`, newest first; returns the page and the new
    archive text. The page then names the archive (`page["archive"]` is set by the caller). `before` "all" moves every
    answered line: the owner's rule since 2026-12-03, answered rows leave the page."""
    keep, old = [], []
    if before == "all":
        keep, old = [], list(page.get("answered", []))
    for line in ([] if before == "all" else page.get("answered", [])):
        day = LINE_DAY.match(line)
        (keep if day and int(day.group(1)) >= int(before) else old).append(line)
    if not old:
        return page, archive
    page["answered"] = keep
    batch = ((f"## Moved {today}: {len(old)} answers\n\n" if before == "all" else
              f"## Moved {today}: {len(old)} answers from before {before[:2]}-{before[2:]}\n\n")
             + "\n".join(f"- {markdown(line)}" for line in old) + "\n")
    head, sep, rest = archive.partition("\n## ")
    if not archive:
        head = ("# Running Decisions: answered, archived\n\n"
                "The Running Decisions page's \"Answered already\" lines, moved here word for word as they age, newest first "
                "(the owner, 2026-11-21: keep the page to recent answers, lose nothing). The answers themselves stay in the "
                "page's database. Grep for a row's id.\n")
    return page, head.rstrip("\n") + "\n\n" + batch + (("\n## " + rest) if sep else "")


def answer(page, row, picks, outcome):
    """Moves the row `row` out of its section to the top of the answered list; the section it emptied goes, and a section of text only
    with no rows (the Running page's "Last night") stays."""
    for section in page["sections"]:
        for item in section["items"]:
            if item["id"] == row:
                section["items"].remove(item)
                line = f"<code>{html.escape(row)}</code> {html.escape(item['t'])}: <b>{html.escape(picks or 'no box ticked')}</b>"
                page.setdefault("answered", []).insert(0, f"{line} {outcome}".strip())
                page["sections"] = [s for s in page["sections"] if s is not section or s["items"]]
                return page
    raise ValueError(f"no open row {row}")


def answered(page, folder):
    """The open rows of `page` with an answer saved under `folder` (the answers-export mod's export_answers tool), as lines:
    the row's id, "as recommended" or "CHANGE", the boxes ticked and the note, in page order, then a count."""
    folder = pathlib.Path(folder)
    folder = folder / "answers" if (folder / "answers").is_dir() else folder
    lines, total, changes = [], 0, 0
    for section in page.get("sections", []):
        for item in section["items"]:
            total += 1
            path = folder / f"{item['id']}.json"
            if not path.is_file():
                continue
            saved = json.loads(path.read_text())
            saved = saved.get("data", saved)
            picks, note = saved.get("picks") or [], (saved.get("note") or "").strip()
            same = picks == [o for o in item["opts"] if o.endswith(RECOMMENDED)] and not note
            changes += not same
            text = "; ".join(picks) or "no box ticked"
            tag = f" [{item['section']}]" if item.get("section") else ""
            lines.append(f"{item['id']}{tag}: {'as recommended' if same else 'CHANGE'}: {text}" + (f' | note: "{note}"' if note else ""))
    lines.append(f"{len(lines)} of {total} open rows answered; {changes} not as recommended or with a note")
    return lines


def main(argv):
    try:
        if len(argv) >= 3 and argv[0] == "build" and (len(argv) - 3) % 2 == 0 and all(a == "--new" for a in argv[3::2]):
            page = json.loads(pathlib.Path(argv[1]).read_text())
            warnings = []
            text = build(page, new=set(argv[4::2]), warnings=warnings)
            for line in warnings:
                print("warning: " + line, file=sys.stderr)
            pathlib.Path(argv[2]).write_text(text)
            print(f"{sum(len(s['items']) for s in page.get('sections', []))} open rows; {len(page.get('answered', []))} answered; {len(text)} bytes")
        elif len(argv) == 3 and argv[0] == "extract":
            page = extract(pathlib.Path(argv[1]).read_text())
            pathlib.Path(argv[2]).write_text(json.dumps(page, indent=1, ensure_ascii=False) + "\n")
            print(f"{sum(len(s['items']) for s in page['sections'])} open rows; {len(page['answered'])} answered")
        elif len(argv) == 3 and argv[0] == "answered":
            print("\n".join(answered(json.loads(pathlib.Path(argv[1]).read_text()), argv[2])))
        elif len(argv) == 4 and argv[0] == "trim":
            path, archive = pathlib.Path(argv[1]), pathlib.Path(argv[2])
            if not re.fullmatch(r"\d{4}|all", argv[3]):
                raise ValueError(f"MMDD, as 1119, or all: {argv[3]}")
            page = json.loads(path.read_text())
            before = len(page.get("answered", []))
            import datetime
            page, text = trim(page, archive.read_text() if archive.exists() else "", argv[3], datetime.date.today().isoformat())
            page["archive"] = argv[2]
            archive.write_text(text)
            path.write_text(json.dumps(page, indent=1, ensure_ascii=False) + "\n")
            print(f"moved {before - len(page['answered'])} answered lines to {argv[2]}; {len(page['answered'])} stay")
        elif len(argv) == 5 and argv[0] == "answer":
            path = pathlib.Path(argv[1])
            page = answer(json.loads(path.read_text()), argv[2], argv[3], argv[4])
            path.write_text(json.dumps(page, indent=1, ensure_ascii=False) + "\n")
            print(f"moved {argv[2]}; {sum(len(s['items']) for s in page['sections'])} open rows left")
        else:
            print(__doc__, file=sys.stderr)
            return 2
    except ValueError as e:
        print(e, file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
