#!/usr/bin/env python3
"""Hand out a free GameTest spot (an X) that no worktree, unmerged branch or other builder uses or holds.

Two builders working in parallel once picked the same five GameTest spots, and it showed only when their branches
met (n1218k-idea-gametest-spot-reserve). This reads every number of 10,000 or more written in the GameTest sources
of every live worktree (saved or not), in origin/main, and in the lines each branch not yet merged into origin/main
adds there, and the spots handed out in the last few days (a file in the shared git folder, so every worktree sees
it). It prints the lowest multiple of --step at or above --from with nothing within --margin of it, and holds it for
--days days (or until origin/main uses it), so a second builder asking a minute later gets another.

It is a guess that errs wide: any big number counts, a tick count or a seed too. A spot worked out by arithmetic
(BASE + i * 1000) is missed, which is why --from starts above the spots in use: GameTestSpotsTest in fastTest stays
the real check of one branch's spots.

  python3 tools/gametest_spot.py [COUNT] [--for TEXT]   hand out and hold COUNT spots (default 1)
  python3 tools/gametest_spot.py --dry-run [COUNT]      say which, hold nothing
  python3 tools/gametest_spot.py --list                 the spots held, by whom, and whether a source uses them yet
  python3 tools/gametest_spot.py --release X [X ...]    let held spots go (a branch dropped)
"""
import argparse
import fcntl
import os
import re
import subprocess
import sys
import time
from bisect import bisect_left, bisect_right
from contextlib import contextmanager

GAMETEST_DIR = "src/main/java/com/voidreclaimer/gametest"
NUMBER = re.compile(r"(?<![\w.])-?\d{1,3}(?:_\d{3})+(?![\w])|(?<![\w.])-?\d{5,}(?![\w])")
SMALLEST = 10_000
FROM = 1_524_000  # above the Repair Bay tests of 2026-12-19 (1_523_008); the band up to 1_651_000 was free then
STEP = 1_000
MARGIN = 500  # the cleared cube is 10 each way and a far shell 64: 500 leaves room for a test's own offsets
DAYS = 3.0
HELD_FILE = "gametest-spots.tsv"


def git(*args, cwd=None, check=True):
    done = subprocess.run(["git", *args], cwd=cwd, capture_output=True, text=True)
    if check and done.returncode != 0:
        raise RuntimeError(f"git {' '.join(args)}: {done.stderr.strip()}")
    return done.stdout


def numbers(text):
    """Every number of SMALLEST or more (either sign) written in TEXT, underscores read as Java does."""
    found = set()
    for match in NUMBER.finditer(text):
        value = int(match.group().replace("_", ""))
        if abs(value) >= SMALLEST:
            found.add(value)
    return found


def worktrees(top):
    """The folders of every live worktree of this repository."""
    paths = []
    for line in git("worktree", "list", "--porcelain", cwd=top).splitlines():
        if line.startswith("worktree "):
            path = line[len("worktree "):]
            if os.path.isdir(path):
                paths.append(path)
    return paths


def added(diff):
    """The lines a diff adds."""
    return "\n".join(line[1:] for line in diff.splitlines() if line.startswith("+") and not line.startswith("+++"))


def worktree_numbers(path, main):
    """What the worktree at PATH adds to the GameTest sources beyond MAIN: its commits, its unsaved edits, its new files.
    Its other spots are MAIN's (read once), so 289 worktrees take seconds, not minutes."""
    found = numbers(added(git("diff", "-U0", f"{main}...HEAD", "--", GAMETEST_DIR, cwd=path, check=False)))
    found |= numbers(added(git("diff", "-U0", "HEAD", "--", GAMETEST_DIR, cwd=path, check=False)))
    for name in git("ls-files", "--others", "--exclude-standard", "--", GAMETEST_DIR, cwd=path, check=False).split("\n"):
        if name.endswith(".java"):
            try:
                with open(os.path.join(path, name), encoding="utf-8", errors="replace") as source:
                    found |= numbers(source.read())
            except OSError:
                pass
    return found


def main_numbers(top, main):
    if not git("rev-parse", "--verify", "-q", main, cwd=top, check=False).strip():
        return set()
    return numbers(git("grep", "-h", "-E", "[0-9]{5,}|[0-9]_[0-9]{3}", main, "--", GAMETEST_DIR, cwd=top, check=False))


def branch_numbers(top, main):
    """What each local or origin branch not merged into MAIN adds to the GameTest sources."""
    found = set()
    if not git("rev-parse", "--verify", "-q", main, cwd=top, check=False).strip():
        return found
    refs = git("for-each-ref", "--no-merged", main, "--format=%(refname)", "refs/heads", "refs/remotes/origin",
               cwd=top, check=False).split()
    for ref in refs:
        diff = git("diff", "-U0", f"{main}...{ref}", "--", GAMETEST_DIR, cwd=top, check=False)
        found |= numbers(added(diff))
    return found


def held_path(top):
    """The file of held spots, in the git folder every worktree shares."""
    common = git("rev-parse", "--git-common-dir", cwd=top).strip()
    return os.path.join(common if os.path.isabs(common) else os.path.join(top, common), HELD_FILE)


@contextmanager
def locked(path):
    with open(path + ".lock", "w") as lock:
        fcntl.flock(lock, fcntl.LOCK_EX)
        yield


def read_held(path):
    """The held spots: (x, when, folder, what) for each line of the file."""
    held = []
    try:
        with open(path, encoding="utf-8") as lines:
            for line in lines:
                parts = line.rstrip("\n").split("\t")
                if len(parts) >= 3 and re.fullmatch(r"-?\d+", parts[0]) and re.fullmatch(r"\d+(\.\d+)?", parts[1]):
                    held.append((int(parts[0]), float(parts[1]), parts[2], parts[3] if len(parts) > 3 else ""))
    except FileNotFoundError:
        pass
    return held


def write_held(path, held):
    with open(path + ".new", "w", encoding="utf-8") as out:
        for x, when, folder, what in held:
            out.write(f"{x}\t{when:.0f}\t{folder}\t{what}\n")
    os.replace(path + ".new", path)


def live(held, in_main, days, now):
    """The held spots still held: not older than DAYS, and not yet in MAIN's sources (then MAIN itself holds them)."""
    return [h for h in held if now - h[1] <= days * 86400 and h[0] not in in_main]


def pick(taken, count, start, step, margin):
    chosen = []
    ordered = sorted(taken)
    x = -(-start // step) * step
    while len(chosen) < count:
        if all(abs(x - t) > margin for t in near(ordered, x, margin)) and all(abs(x - c) > margin for c in chosen):
            chosen.append(x)
        x += step
    return chosen


def near(ordered, x, margin):
    """The values of the sorted list ORDERED within MARGIN of X (a binary search, the list being long)."""
    return ordered[bisect_left(ordered, x - margin):bisect_right(ordered, x + margin)]


def java(x):
    return f"{x:_}"


def main(argv=None):
    parser = argparse.ArgumentParser(description=(__doc__ or "").split("\n\n")[0])
    parser.add_argument("count", nargs="?", type=int, default=1)
    parser.add_argument("--for", dest="what", default="", help="what the spot is for, kept beside it")
    parser.add_argument("--from", dest="start", type=int, default=FROM)
    parser.add_argument("--step", type=int, default=STEP)
    parser.add_argument("--margin", type=int, default=MARGIN)
    parser.add_argument("--days", type=float, default=DAYS)
    parser.add_argument("--main", default="origin/main")
    parser.add_argument("--dry-run", action="store_true")
    parser.add_argument("--list", action="store_true")
    parser.add_argument("--release", type=int, nargs="+", metavar="X")
    args = parser.parse_args(argv)
    if args.count < 1 or args.count > 50 or args.step < 1 or args.margin < 0:
        parser.error("COUNT is 1 to 50, --step at least 1, --margin at least 0")

    top = git("rev-parse", "--show-toplevel").strip()
    path = held_path(top)
    now = time.time()
    in_main = main_numbers(top, args.main)

    with locked(path):
        held = live(read_held(path), in_main, args.days, now)
        if args.release:
            gone = [h for h in held if h[0] in args.release]
            held = [h for h in held if h[0] not in args.release]
            write_held(path, held)
            for x in args.release:
                print(f"{java(x)}: {'let go' if any(h[0] == x for h in gone) else 'was not held'}")
            return 0
        if args.list:
            write_held(path, held)
            if not held:
                print("No spots held.")
            in_trees = set()
            for tree in worktrees(top):
                in_trees |= worktree_numbers(tree, args.main)
            for x, when, folder, what in sorted(held):
                age = (now - when) / 3600
                used = "written in a worktree" if x in in_trees else "not written yet"
                print(f"{java(x)}  held {age:.1f} h ago by {folder}{' for ' + what if what else ''}; {used}")
            return 0

        taken = set(in_main) | branch_numbers(top, args.main)
        for tree in worktrees(top):
            taken |= worktree_numbers(tree, args.main)
        taken |= {h[0] for h in held}
        chosen = pick(taken, args.count, args.start, args.step, args.margin)
        if not args.dry_run:
            held += [(x, now, top, args.what) for x in chosen]
            write_held(path, held)
    for x in chosen:
        print(java(x))
    print(f"{'Free (not held: --dry-run)' if args.dry_run else f'Held for {args.days:g} days, or until origin/main uses it'}; "
          f"nothing written within {args.margin} of it in {len(worktrees(top))} worktrees, origin/main or the "
          f"unmerged branches. GameTestSpotsTest in fastTest still checks the branch.", file=sys.stderr)
    return 0


if __name__ == "__main__":
    sys.exit(main())
