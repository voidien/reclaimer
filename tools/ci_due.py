#!/usr/bin/env python3
"""Says whether this merge makes the full CI due, and moves HANDOFF.md's merge counter (owner, 2026-11-12).

    python3 tools/ci_due.py [--bump] [BASE]     BASE defaults to origin/main; the branch is HEAD

The full set (tools/ci-local.sh) runs on main after every tenth merge that changes game code, and straight after one that
touches saved data, chunk handling or a restart test. Tests, tools and docs alone do not count. Game code is src/main and
src/generated, less the GameTests and their pack. --bump writes BASE's "Code merges since: N." plus one into HANDOFF.md when
the merge changes game code (so running it twice counts once). It prints one line, for tools/ship.sh to repeat after the landing. A saved-data or chunk hit is a word
match on the changed lines, so it names the file and the word: a person decides whether it is real. A codec field counts as saved data
(`fieldOf`, `optionalFieldOf`): a codec-only change to a saved record (i186's job id, i004's hint times) has none of the NBT words,
and on the last 100 merges these two words fired on 4, each a real save change.
"""
import pathlib
import re
import subprocess
import sys

EVERY = 10
COUNTER = re.compile(r"Code merges since: (\d+)\.")
TESTS = re.compile(r"^src/main/java/com/voidreclaimer/gametest/|^src/main/resources/gametest_pack/")
GAME = re.compile(r"^src/(main|generated)/")
RESTART = re.compile(r"^src/main/java/com/voidreclaimer/gametest/Restart[A-Za-z]*\.java$|^tools/restart-test\.sh$")
SAVED = re.compile(r"\b(CompoundTag|ListTag|SavedData|saveAdditional|loadAdditional|AttachmentType|NbtOps|NbtUtils|optionalFieldOf|fieldOf)\b")
# Debug commands (debug/) use NBT only to fill a placed block or read a screen, never to keep it: only the words that store
# something count there.
DEBUG = re.compile(r"^src/main/java/com/voidreclaimer/debug/")
STORED = re.compile(r"\b(SavedData|saveAdditional|loadAdditional|AttachmentType)\b")
CHUNKS = re.compile(r"\b(TicketType|ForcedChunk|setChunkForced|addRegionTicket|removeRegionTicket|LevelChunk|ChunkAccess|ChunkMap)\b")


def git(*args):
    return subprocess.run(["git", *args], capture_output=True, text=True, check=True).stdout


def hits(base):
    """(file, word) for the first saved-data or chunk word in each changed game-code file."""
    out, file, seen = [], None, set()
    for line in git("diff", "--no-renames", "-U0", base, "HEAD", "--", "src/main").splitlines():
        if line.startswith("+++ ") or line.startswith("--- "):
            name = line[6:] if line[4:6] in ("a/", "b/") else None
            if name:
                file = name
            continue
        if not file or TESTS.search(file) or file in seen or line[:1] not in "+-":
            continue
        saved = (STORED if DEBUG.search(file) else SAVED).search(line)
        found = saved or CHUNKS.search(line)
        if found:
            seen.add(file)
            out.append((pathlib.Path(file).name, found.group(1), "saved data" if saved else "chunk handling"))
    return out


def decide(files, found, count):
    """The line to print, and whether the counter moves."""
    game = [f for f in files if GAME.search(f) and not TESTS.search(f)]
    restart = [f for f in files if RESTART.search(f)]
    after = count + 1 if game else count
    if restart:
        return f"Full CI: due now: this merge changes a restart test ({pathlib.Path(restart[0]).name}).", bool(game), after
    if found:
        name, word, kind = found[0]
        more = f" and {len(found) - 1} more file{'s' if len(found) > 2 else ''}" if len(found) > 1 else ""
        return f"Full CI: due now: this merge may touch {kind} ({name}: {word}{more}).", bool(game), after
    if not game:
        return f"Full CI: not due: no game code changed ({count} of {EVERY} game-code merges).", False, after
    if after >= EVERY:
        return f"Full CI: due now: {after} of {EVERY} game-code merges.", True, after
    return f"Full CI: not due: {after} of {EVERY} game-code merges, no saved-data, chunk or restart-test change.", True, after


def main(argv):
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
    line, moves, after = decide(files, hits(base), int(counted.group(1)))
    if bump and moves:
        handoff.write_text(text[:counter.start()] + f"Code merges since: {after}." + text[counter.end():])
    print(line)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
