#!/usr/bin/env python3
"""Says whether this merge makes the full CI due, and moves HANDOFF.md's merge counter (owner, 2026-11-12).

    python3 tools/ci_due.py [--bump] [BASE]     BASE defaults to origin/main; the branch is HEAD
    python3 tools/ci_due.py --land TREE HEAD [MAIN]     for tools/land.sh: the merge tree with the count made right

The full set (tools/ci-local.sh) runs on main after every tenth merge that changes game code, and straight after one that
touches saved data, chunk handling or a restart test (a <name>BeforeRestart or <name>AfterRestart GameTest in any class, or
CI's list of them in build.yml). Tests, tools and docs alone do not count. Game code is src/main and
src/generated, less the GameTests and their pack. --bump writes BASE's "Code merges since: N." plus one into HANDOFF.md when
the merge changes game code (so running it twice counts once). It prints one line, for tools/ship.sh to repeat after the landing. A saved-data or chunk hit is a word
match on the changed lines, so it names the file and the word: a person decides whether it is real. A codec field counts as saved data
(`fieldOf`, `optionalFieldOf`): a codec-only change to a saved record (i186's job id, i004's hint times) has none of the NBT words,
and on the last 100 merges these two words fired on 4, each a real save change.
A changed line inside a block entity's getUpdateTag or handleUpdateTag is not saved data: what those send a client is never kept, though
they name CompoundTag (the Payload Chamber's getUpdateTag once made "due now"). Chunk words still count there.

--land counts again at the landing. tools/ship.sh counts against main as it was when it merged main in, minutes before
tools/land.sh lands. A branch that landed between the two from the same main wrote the same "N+1" line, and git merges two
identical changes cleanly, so the second landing came out one short (824ce6dc and 7a4cd620 both wrote 9 on 2026-11-14, when
the true count was 10). So the count in the merge is main's at the landing plus this branch's own step (its counter less
its merge base's), or, for a branch that did not move the counter at all (main merged in by hand, taking main's HANDOFF.md),
main's plus one when it changes game code. It prints the tree to merge on the first line and, when the count changed, the line
to say on the second.
"""
import os
import pathlib
import re
import subprocess
import sys
import tempfile

EVERY = 10
COUNTER = re.compile(r"Code merges since: (\d+)\.")
TESTS = re.compile(r"^src/main/java/com/voidreclaimer/gametest/|^src/main/resources/gametest_pack/")
GAME = re.compile(r"^src/(main|generated)/")
RESTART = re.compile(r"^src/main/java/com/voidreclaimer/gametest/Restart[A-Za-z]*\.java$|^tools/restart-test\.sh$")
# A restart test is a pair of GameTests named <name>BeforeRestart and <name>AfterRestart, in any class (seven held them on
# 2026-11-15, and only RestartGameTests.java was seen, so helm-restart-hold's pair in AeronauticsGameTests went uncounted), and
# CI lists each one in build.yml: the restart matrix's bare names, or an aero step's tools/restart-test.sh line.
GAMETEST_JAVA = re.compile(r"^src/main/java/com/voidreclaimer/gametest/.*\.java$")
RESTART_METHOD = re.compile(r"\bvoid \w+(Before|After)Restart\(")
RESTART_NAME = re.compile(r"\w(Before|After)Restart\b")
WORKFLOW = ".github/workflows/build.yml"
WORKFLOW_LINE = re.compile(r"restart-test\.sh|^\s*- [a-z][A-Za-z0-9]*\s*$")
HUNK = re.compile(r"^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@")
SAVED = re.compile(r"\b(CompoundTag|ListTag|SavedData|saveAdditional|loadAdditional|AttachmentType|NbtOps|NbtUtils|optionalFieldOf|fieldOf)\b")
# Debug commands (debug/) use NBT only to fill a placed block or read a screen, network payloads (network/) only to carry a tag
# that is never saved, and client code (client/) only to read what the server sent: none of them keeps it, so only the words
# that store something count there (the owner's idea n1117j-ci-due-payload: a payload's CompoundTag made it "due now").
NOT_KEPT = re.compile(r"^src/main/java/com/voidreclaimer/(debug|network|client)/")
STORED = re.compile(r"\b(SavedData|saveAdditional|loadAdditional|AttachmentType)\b")
# A block entity's client-sync methods (getUpdateTag, handleUpdateTag) name CompoundTag in their signature, but what they send a client is
# never kept: a changed line inside one is not saved data (the owner's idea t1122b-ci-due-update-tag: the Payload Chamber's getUpdateTag
# made "Full CI: due now" with saveAdditional and loadAdditional untouched). Chunk words still count there.
SYNC_METHOD = re.compile(r"^(\s*)(?:@Override\s+)?(?:public|protected)\s[^=;]*\b(?:getUpdateTag|handleUpdateTag)\(")
CHUNKS =re.compile(r"\b(TicketType|ForcedChunk|setChunkForced|addRegionTicket|removeRegionTicket|LevelChunk|ChunkAccess|ChunkMap)\b")


def git(*args, env=None, given=None):
    return subprocess.run(["git", *args], capture_output=True, text=True, check=True, env=env, input=given).stdout


def sync_spans(text):
    """The line numbers (from 1) of each client-sync method a block entity declares (getUpdateTag, handleUpdateTag) in a Java file's
    text: from its signature to the method's own closing brace, the first line after it indented as the signature is. A one-line
    method is its own line."""
    lines, spans = text.splitlines(), []
    for i, line in enumerate(lines):
        found = SYNC_METHOD.match(line)
        if found:
            end = i if line.rstrip().endswith(("}", ";")) else next(
                (j for j in range(i + 1, len(lines)) if lines[j].rstrip() == found.group(1) + "}"), len(lines) - 1)
            spans.append(range(i + 1, end + 2))
    return spans


def hits(base, head="HEAD"):
    """(file, word) for the first saved-data or chunk word in each changed game-code file."""
    out, file, seen, spans = [], None, set(), {}
    old_at = new_at = 0
    for line in git("diff", "--no-renames", "-U0", base, head, "--", "src/main").splitlines():
        if line.startswith("+++ ") or line.startswith("--- "):
            name = line[6:] if line[4:6] in ("a/", "b/") else None
            if name:
                file = name
            continue
        hunk = HUNK.match(line)
        if hunk:
            old_at, new_at = int(hunk.group(1)), int(hunk.group(3))
            continue
        if line[:1] not in ("+", "-"):
            continue
        # The line's own number, in the revision it belongs to: a removed line is in base, an added one in head.
        if line[0] == "-":
            number, rev = old_at, base
            old_at += 1
        else:
            number, rev = new_at, head
            new_at += 1
        if not file or TESTS.search(file) or file in seen:
            continue
        if NOT_KEPT.search(file):
            saved = STORED.search(line)
        elif any(number in span for span in spans.setdefault((rev, file), sync_spans(show(rev, file)))):
            saved = None  # a client-sync method changes what a client is sent, not what is saved
        else:
            saved = SAVED.search(line)
        found = saved or CHUNKS.search(line)
        if found:
            seen.add(file)
            out.append((pathlib.Path(file).name, found.group(1), "saved data" if saved else "chunk handling"))
    return out


def restart_spans(text):
    """The line numbers (from 1) of each restart test's method in a Java file's text: from its signature to the method's own
    closing brace, the first line after it that is four spaces and a brace."""
    lines, spans = text.splitlines(), []
    for i, line in enumerate(lines):
        if RESTART_METHOD.search(line):
            end = next((j for j in range(i + 1, len(lines)) if lines[j].rstrip() == "    }"), len(lines) - 1)
            spans.append(range(i + 1, end + 2))
    return spans


def changed_lines(base, head, path):
    """(old line numbers removed, new line numbers added, the changed lines' text) in one file between base and head."""
    old, new, text = set(), set(), []
    for line in git("diff", "--no-renames", "-U0", base, head, "--", path).splitlines():
        found = HUNK.match(line)
        if found:
            start, length = int(found.group(1)), int(found.group(2) or 1)
            old.update(range(start, start + length))
            start, length = int(found.group(3)), int(found.group(4) or 1)
            new.update(range(start, start + length))
        elif line[:1] in "+-" and not line.startswith(("+++ ", "--- ")):
            text.append(line[1:])
    return old, new, text


def show(rev, path):
    try:
        return git("show", f"{rev}:{path}")
    except subprocess.CalledProcessError:
        return ""


def restart_files(files, base, head="HEAD"):
    """The changed files that change a restart test outside RESTART's own files: a GameTest file with a changed line inside a
    restart test's method or naming one, or a restart line of build.yml."""
    out = []
    for path in files:
        if path == WORKFLOW:
            if any(WORKFLOW_LINE.search(line) for line in changed_lines(base, head, path)[2]):
                out.append(path)
        elif GAMETEST_JAVA.search(path) and not RESTART.search(path):
            old, new, text = changed_lines(base, head, path)
            inside = any(n in span for span in restart_spans(show(base, path)) for n in old) \
                or any(n in span for span in restart_spans(show(head, path)) for n in new)
            if inside or any(RESTART_NAME.search(line) for line in text):
                out.append(path)
    return out


def decide(files, found, count, own=None, restarts=()):
    """The line to print, and whether the counter moves. `own` is the branch's own count, when it sets one (a reset after a
    full CI): a merge with no game code then says that count, not main's. `restarts` are the files restart_files found."""
    game = [f for f in files if GAME.search(f) and not TESTS.search(f)]
    restart = [f for f in files if RESTART.search(f)] + list(restarts)
    after = count + 1 if game else count
    # A due-now line for a restart test or saved data says the count too, so it is not lost from a ship's output.
    tally = f"{after} of {EVERY} game-code merges"
    if restart:
        return f"Full CI: due now: this merge changes a restart test ({pathlib.Path(restart[0]).name}; {tally}).", bool(game), after
    if found:
        name, word, kind = found[0]
        more = f" and {len(found) - 1} more file{'s' if len(found) > 2 else ''}" if len(found) > 1 else ""
        return f"Full CI: due now: this merge may touch {kind} ({name}: {word}{more}; {tally}).", bool(game), after
    if not game:
        if own is not None and own < count:
            return f"Full CI: not due: no game code changed; this merge sets the count back to {own} of {EVERY}.", False, own
        return f"Full CI: not due: no game code changed ({count} of {EVERY} game-code merges).", False, after
    if after >= EVERY:
        return f"Full CI: due now: {after} of {EVERY} game-code merges.", True, after
    return f"Full CI: not due: {after} of {EVERY} game-code merges, no saved-data, chunk or restart-test change.", True, after


def count_in(rev):
    """The counter in HANDOFF.md at rev (a commit or a tree), or None."""
    try:
        found = COUNTER.search(git("show", f"{rev}:HANDOFF.md"))
    except subprocess.CalledProcessError:
        return None
    return int(found.group(1)) if found else None


def land(tree, head, main):
    """The tree to merge and the line to say (None when the merge already had the right count)."""
    base = git("merge-base", main, head).strip()
    before, mine, now, merged = (count_in(rev) for rev in (base, head, main, tree))
    # A branch that set the count back (to 0 after a full CI) is merged as git merged it.
    if None in (before, mine, now, merged) or mine < before:
        return tree, None
    files = [f for f in git("diff", "--name-only", "--no-renames", base, head).splitlines() if f]
    # A branch that did not count itself (a landing mended by hand: main merged in and main's HANDOFF.md taken, with no
    # --bump after it, as happened once on 2026-11-14) counts here, once, when it changes game code.
    counted = mine > before
    want = now + (mine - before if counted else int(any(GAME.search(f) and not TESTS.search(f) for f in files)))
    if merged == want:
        return tree, None
    text = git("show", f"{tree}:HANDOFF.md")
    found = COUNTER.search(text)
    blob = git("hash-object", "-w", "--stdin", given=text[:found.start()] + f"Code merges since: {want}." + text[found.end():]).strip()
    mode = git("ls-tree", tree, "HANDOFF.md").split()[0]
    # A throwaway index, so no worktree or real index is touched.
    with tempfile.TemporaryDirectory() as scratch:
        env = dict(os.environ, GIT_INDEX_FILE=os.path.join(scratch, "index"))
        git("read-tree", tree, env=env)
        git("update-index", "--cacheinfo", f"{mode},{blob},HANDOFF.md", env=env)
        tree = git("write-tree", env=env).strip()
    line = decide(files, hits(base, head), now, restarts=restart_files(files, base, head))[0]
    why = f"main moved to {now} during the checks" if counted else "the branch had not counted itself (mended by hand?)"
    return tree, f"{line} Counted again at the landing: {why}, so {merged} became {want}."


def main(argv):
    if argv[:1] == ["--land"]:
        if len(argv) not in (3, 4):
            print("usage: tools/ci_due.py --land TREE HEAD [MAIN]", file=sys.stderr)
            return 2
        tree, line = land(argv[1], argv[2], argv[3] if len(argv) == 4 else "origin/main")
        print(tree)
        if line:
            print(line)
        return 0
    bump = "--bump" in argv
    rest = [a for a in argv if a != "--bump"]
    base = rest[0] if rest else "origin/main"
    handoff = pathlib.Path("HANDOFF.md")
    text = handoff.read_text()
    counter = COUNTER.search(text)
    # The count is main's plus this merge, so a ship run again after a failure does not count the branch twice.
    try:
        counted = COUNTER.search(git("show", f"{base}:HANDOFF.md"))
    except subprocess.CalledProcessError:
        counted = None
    if not counter or not counted:
        print("Full CI: HANDOFF.md has no \"Code merges since: N.\" line, so nothing is counted.")
        return 0
    files = [f for f in git("diff", "--name-only", "--no-renames", base, "HEAD").splitlines() if f]
    line, moves, after = decide(files, hits(base), int(counted.group(1)), int(counter.group(1)), restart_files(files, base))
    if bump and moves:
        handoff.write_text(text[:counter.start()] + f"Code merges since: {after}." + text[counter.end():])
    print(line)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
