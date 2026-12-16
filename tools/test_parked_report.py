#!/usr/bin/env python3
"""Tests tools/parked_report.py on a scratch repository with a forge: which branches it lists and how, and which worktrees it calls
finished; and that it changes nothing."""
import os
import subprocess
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import parked_report  # noqa: E402

ENV = {**os.environ, "GIT_AUTHOR_NAME": "t", "GIT_AUTHOR_EMAIL": "t@t", "GIT_COMMITTER_NAME": "t", "GIT_COMMITTER_EMAIL": "t@t",
       "GIT_CONFIG_GLOBAL": "/dev/null", "GIT_CONFIG_NOSYSTEM": "1"}


def g(*args, cwd):
    return subprocess.run(["git", *args], cwd=cwd, env=ENV, check=True, capture_output=True, text=True).stdout


def commit(repo, path, text, message):
    (Path(repo) / path).parent.mkdir(parents=True, exist_ok=True)
    (Path(repo) / path).write_text(text)
    g("add", "-A", cwd=repo)
    g("commit", "-q", "-m", message, cwd=repo)


with tempfile.TemporaryDirectory() as top:
    forge, repo = f"{top}/forge.git", f"{top}/reclaimer"
    g("init", "-q", "--bare", "-b", "main", forge, cwd=top)
    g("clone", "-q", forge, repo, cwd=top)
    g("checkout", "-q", "-b", "main", cwd=repo)
    commit(repo, "docs/machine.md", "Kept, never merged: `old-spike` (a spike); `main` is the default.\n", "base")
    commit(repo, "a.txt", "one\n", "a")
    g("push", "-q", "origin", "main", cwd=repo)
    # merged: on main already
    g("branch", "merged", cwd=repo)
    # parked: adds a note with a line saying what is left, and merges cleanly
    g("checkout", "-q", "-b", "parked", cwd=repo)
    commit(repo, "docs/progress/parked.md", "## The parked fix (parked)\n- **What changed:** a thing.\n- **Left:** the tests.\n"
           "- Fault checks: not run.\n- Another: not yet.\n", "parked")
    # clash: changes a.txt as main will too
    g("checkout", "-q", "-b", "clash", "main", cwd=repo)
    commit(repo, "a.txt", "two\n", "clash")
    g("push", "-q", "origin", "clash", cwd=repo)  # on both: one line, read as the local branch
    # old-spike: kept on purpose, pushed only
    g("checkout", "-q", "-b", "old-spike", "main", cwd=repo)
    commit(repo, "s.txt", "s\n", "spike")
    g("push", "-q", "origin", "old-spike", cwd=repo)
    # copy: its note's work reached main another way (main's PROGRESS.md holds the heading)
    g("checkout", "-q", "-b", "copy", "main", cwd=repo)
    commit(repo, "docs/progress/copy.md", "## Landed by a squash (copy)\n- Done.\n", "copy")
    g("checkout", "-q", "main", cwd=repo)
    g("branch", "-q", "-D", "old-spike", cwd=repo)
    commit(repo, "PROGRESS.md", "## Landed by a squash (copy)\n- Done.\n", "the fold")
    commit(repo, "a.txt", "three\n", "main moves on")
    g("push", "-q", "origin", "main", cwd=repo)
    g("fetch", "-q", "origin", cwd=repo)
    # worktrees: a finished one, a dirty one, a pool one, one on the parked branch
    g("worktree", "add", "-q", "--detach", f"{top}/reclaimer-w200", "origin/main", cwd=repo)
    g("worktree", "add", "-q", "--detach", f"{top}/reclaimer-w201", "origin/main", cwd=repo)
    Path(f"{top}/reclaimer-w201/a.txt").write_text("changed\n")
    g("worktree", "add", "-q", "--detach", f"{top}/reclaimer-w5", "origin/main", cwd=repo)
    g("worktree", "add", "-q", f"{top}/reclaimer-w202", "parked", cwd=repo)
    Path(f"{top}/reclaimer-w202/b.txt").write_text("untracked only\n")
    g("worktree", "add", "-q", "--detach", f"{top}/reclaimer-w203", "clash", cwd=repo)
    before = g("for-each-ref", cwd=repo), g("worktree", "list", "--porcelain", cwd=repo)

    rows, trees = parked_report.report(repo)
    names = [r["name"] for r in rows]
    assert sorted(names) == ["clash", "copy", "old-spike", "parked"], ("only branches main lacks, local and forge, each once", names)
    assert names[-1] == "copy", ("a branch landed another way is listed last", names)
    row = {r["name"]: r for r in rows}
    assert row["parked"]["note"] == "The parked fix (parked)", row["parked"]
    assert row["parked"]["left"] == ["**Left:** the tests.", "Fault checks: not run."], ("the first two lines saying what is left", row["parked"]["left"])
    assert row["parked"]["clash"] == [] and row["parked"]["tree"].endswith("reclaimer-w202") and row["parked"]["dirty"] == 0, row["parked"]
    assert (row["parked"]["ahead"], row["parked"]["behind"]) == (1, 2), row["parked"]
    assert row["clash"]["clash"] == ["a.txt"] and row["clash"]["note"] is None, ("a clash names its files", row["clash"])
    assert row["old-spike"]["kept"] and not row["old-spike"]["local"], ("kept from docs/machine.md, on the forge only", row["old-spike"])
    assert parked_report.state(row["old-spike"]) == "kept" and parked_report.state(row["clash"]) == "clashes: a.txt"
    assert row["copy"]["landed"] and not row["parked"]["landed"] and not row["clash"]["landed"], ("landed: its heading in main's notes", rows)
    assert parked_report.state(row["copy"]) == "landed another way", parked_report.state(row["copy"])
    assert parked_report.where(row["old-spike"]) == "forge only" and parked_report.where(row["clash"]) == "local"
    assert [os.path.basename(p) for p in trees["finished"]] == ["reclaimer-w200"], \
        ("finished: clean, at a commit main holds, no pool one, not on an unmerged branch, not the primary", trees)
    assert (trees["all"], trees["pool"], trees["busy"]) == (6, 1, 3), trees
    out = parked_report.text(rows, trees, list_trees=True)
    assert f"  git worktree remove {top}/reclaimer-w200" in out and "w201" not in out.split("Worktrees:")[1], out
    md = parked_report.markdown(rows, trees)
    assert "1 whose note main already holds" in out.split("\n")[0], out.split("\n")[0]
    assert md.count("\n| `") == 4 and "| `parked` |" in md, md
    assert (g("for-each-ref", cwd=repo), g("worktree", "list", "--porcelain", cwd=repo)) == before, "the report changes nothing"
    assert Path(f"{top}/reclaimer-w201/a.txt").read_text() == "changed\n"

print("ok parked_report.py")
