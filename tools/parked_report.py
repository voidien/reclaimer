#!/usr/bin/env python3
"""Every branch that never reached main, and every worktree done with, in one read-only report (n1215m-da-parked-report).

    python3 tools/parked_report.py                  the branches not merged into origin/main, oldest first, then the worktree counts
    python3 tools/parked_report.py --md OUT.md      the same as a Markdown table, for a page or a note
    python3 tools/parked_report.py --worktrees      also each finished worktree's path (clean, at a commit main holds, not a pool one)

A branch's line: its name, its age (days since its last commit), commits ahead of main and behind it, the worktree it is checked out
in (with `+N` uncommitted changes), whether it still merges into main cleanly (`git merge-tree`; the files that clash when not), and
its note: the first `## ` heading of the docs/progress file the branch adds, with up to two lines of it that say what is left. A branch
docs/machine.md keeps on purpose ("Kept, never merged") is marked `kept`. Local branches and the forge's (origin) heads both count; a
head on both is one line. A branch whose note's heading main's notes already hold (PROGRESS.md, docs/progress, docs/history) is
marked `landed another way` and listed last: its work reached main by another branch or a squash (n1215m-da-parked-landed).

A worktree is "finished" when it is clean (nothing uncommitted, untracked aside), detached or on a merged branch, at a commit main holds,
and is no pool worktree (`reclaimer-w2` to `-w72`, which stay; docs/machine.md) and not the primary or a CI checkout. Nothing is
deleted or changed: the report prints `git worktree remove` lines for the owner or a session to run.
"""
import argparse
import os
import re
import subprocess
import sys
import time
from pathlib import Path

# A line of a note that says what is left: one that opens with "Left", "Next" or "Still", or names it in the words below.
LEFT = re.compile(r"^\W*(left|next|still)\b|\b(not yet|not run|waits (on|for)|still needs?|is parked|todo|unfinished)\b", re.I)
POOL = re.compile(r"reclaimer-w(\d+)$")
KEEP = {"reclaimer", "reclaimer-main", "reclaimer-ci", "reclaimer-ci2"}


def git(*args, cwd=None, check=True):
    done = subprocess.run(["git", *args], cwd=cwd, capture_output=True, text=True)
    if check and done.returncode != 0:
        raise SystemExit(f"git {' '.join(args)}: {done.stderr.strip()}")
    return done


def kept_names(root):
    """The branches docs/machine.md keeps unmerged on purpose: the backticked names of its "Kept, never merged" sentence."""
    machine = Path(root) / "docs" / "machine.md"
    if not machine.is_file():
        return set()
    text = machine.read_text()
    at = text.find("Kept, never merged")
    if at < 0:
        return set()
    return set(re.findall(r"`([\w./-]+)`", text[at:text.find("\n", at)])) - {"main", "HEAD"}


def worktrees(root):
    """[{path, head, branch or None}] from `git worktree list --porcelain`."""
    found, now = [], {}
    for line in git("worktree", "list", "--porcelain", cwd=root).stdout.split("\n") + [""]:
        if not line:
            if now:
                found.append(now)
            now = {}
        elif line.startswith("worktree "):
            now = {"path": line[9:], "head": None, "branch": None}
        elif line.startswith("HEAD "):
            now["head"] = line[5:]
        elif line.startswith("branch refs/heads/"):
            now["branch"] = line[18:]
    return found


def dirty(path):
    """How many tracked files a worktree has changed, or None when it cannot be read (a folder gone)."""
    done = git("status", "--porcelain", "--untracked-files=no", cwd=path, check=False)
    return None if done.returncode != 0 else len([l for l in done.stdout.split("\n") if l.strip()])


def note_of(root, base, ref):
    """(heading, [lines that say what is left]) of the docs/progress note the branch adds, or (None, [])."""
    added = git("diff", "--name-only", "--diff-filter=A", base, ref, "--", "docs/progress/", cwd=root).stdout.split()
    added = [a for a in added if a.endswith(".md") and not a.endswith("README.md")]
    if not added:
        return None, []
    text = git("show", f"{ref}:{added[0]}", cwd=root).stdout
    heading = next((l[3:].strip() for l in text.split("\n") if l.startswith("## ")), added[0])
    left = [l[2:].strip() for l in text.split("\n") if l.startswith("- ") and LEFT.search(l[2:])][:2]
    return heading, left


def landed(root, main, heading):
    """Whether a note's heading is already in main's notes (PROGRESS.md, docs/progress, docs/history): the work reached main by
    another branch or a squash, and this branch is a leftover copy."""
    if not heading:
        return False
    return git("grep", "-q", "-F", heading, main, "--", "PROGRESS.md", "docs/progress", "docs/history", cwd=root,
               check=False).returncode == 0


def clashes(root, main, ref):
    """[] when the branch merges into main cleanly, else the files that clash (git merge-tree, which writes nothing to any checkout)."""
    done = git("merge-tree", "--write-tree", "--name-only", "--no-messages", main, ref, cwd=root, check=False)
    if done.returncode == 0:
        return []
    return [l for l in done.stdout.split("\n")[1:] if l.strip()] or ["(merge-tree failed)"]


def branches(root, main):
    """Each branch not merged into main, local and the forge's, once by name: {name: ref}, the local ref first."""
    found = {}
    for line in git("for-each-ref", "--no-merged", main, "--format=%(refname)", "refs/heads", "refs/remotes/origin",
                    cwd=root).stdout.split():
        name = line.split("/", 2)[2] if line.startswith("refs/heads/") else line.split("/", 3)[3]
        found.setdefault(name, line)
    return found


def report(root, main="origin/main", now=None):
    """({rows}, {worktree summary}) for the repository at root."""
    now = now or time.time()
    trees = worktrees(root)
    tree_of = {t["branch"]: t for t in trees if t["branch"]}
    kept = kept_names(root)
    rows, unmerged = [], branches(root, main)
    for name, ref in unmerged.items():
        when = int(git("log", "-1", "--format=%ct", ref, cwd=root).stdout.strip())
        behind, ahead = git("rev-list", "--left-right", "--count", f"{main}...{ref}", cwd=root).stdout.split()
        base = git("merge-base", main, ref, cwd=root).stdout.strip()
        heading, left = note_of(root, base, ref)
        tree = tree_of.get(name)
        rows.append({"name": name, "age": int((now - when) // 86400), "ahead": int(ahead), "behind": int(behind),
                     "local": ref.startswith("refs/heads/"), "kept": name in kept, "clash": clashes(root, main, ref),
                     "tree": tree["path"] if tree else None, "dirty": dirty(tree["path"]) if tree else None,
                     "note": heading, "left": left, "landed": landed(root, main, heading)})
    rows.sort(key=lambda r: (r["landed"], -r["age"], r["name"]))
    finished, pool, busy = [], 0, 0
    for t in trees:
        base = os.path.basename(t["path"])
        number = POOL.match(base)
        pooled = bool(number) and 2 <= int(number.group(1)) <= 72
        if pooled:
            pool += 1
        if base in KEEP or pooled:
            continue
        changed = dirty(t["path"])
        merged = t["head"] and git("merge-base", "--is-ancestor", t["head"], main, cwd=root, check=False).returncode == 0
        if changed == 0 and merged and t["branch"] not in unmerged:
            finished.append(t["path"])
        else:
            busy += 1
    return rows, {"all": len(trees), "pool": pool, "finished": finished, "busy": busy}


def state(row):
    if row["kept"]:
        return "kept"
    if row["landed"]:
        return "landed another way"
    return "merges clean" if not row["clash"] else "clashes: " + ", ".join(row["clash"][:3]) + (" ..." if len(row["clash"]) > 3 else "")


def where(row):
    if row["tree"]:
        return os.path.basename(row["tree"]) + (f" +{row['dirty']}" if row["dirty"] else "")
    return "local" if row["local"] else "forge only"


def text(rows, trees, list_trees=False):
    copies = sum(1 for r in rows if r["landed"] and not r["kept"])
    out = [f"{len(rows)} branches not on main, oldest first; the {copies} whose note main already holds (landed another way) last:"]
    for r in rows:
        out.append(f"  {r['name']}  {r['age']}d  +{r['ahead']}/-{r['behind']}  {where(r)}  {state(r)}")
        out.append(f"      {r['note'] or '(no progress note)'}")
        out.extend(f"      left: {line[:150]}" for line in r["left"])
    out.append(f"Worktrees: {trees['all']}, {trees['pool']} of them the pool (kept), {trees['busy']} with work or not on main, "
               f"{len(trees['finished'])} finished (clean, on main, not pool).")
    if list_trees:
        out.extend(f"  git worktree remove {path}" for path in trees["finished"])
    return "\n".join(out)


def markdown(rows, trees):
    cell = lambda s: str(s).replace("|", "\\|")
    out = ["| Branch | Age | Ahead/behind | Where | Merge | Note | Left |", "|---|---|---|---|---|---|---|"]
    for r in rows:
        out.append("| " + " | ".join(cell(c) for c in (f"`{r['name']}`", f"{r['age']}d", f"+{r['ahead']}/-{r['behind']}", where(r),
                                                       state(r), r["note"] or "", "; ".join(r["left"]))) + " |")
    out.append("")
    out.append(f"Worktrees: {trees['all']}, {trees['pool']} pool, {trees['busy']} with work, {len(trees['finished'])} finished.")
    return "\n".join(out) + "\n"


def main():
    parser = argparse.ArgumentParser(description=(__doc__ or "").split("\n")[0])
    parser.add_argument("--md", metavar="OUT")
    parser.add_argument("--worktrees", action="store_true")
    parser.add_argument("--main", default="origin/main")
    args = parser.parse_args()
    root = git("rev-parse", "--show-toplevel").stdout.strip()
    rows, trees = report(root, args.main)
    if args.md:
        Path(args.md).write_text(markdown(rows, trees))
        print(f"wrote {args.md}: {len(rows)} branches, {len(trees['finished'])} finished worktrees")
    else:
        print(text(rows, trees, args.worktrees))


if __name__ == "__main__":
    sys.exit(main())
