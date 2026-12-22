#!/usr/bin/env python3
"""Says whether the full CI is due, counting from git (owner, 2026-11-12; from git and with shared runs, 2026-11-28).

    python3 tools/ci_due.py [BASE]             the line for HEAD merged onto BASE (origin/main); tools/ship.sh says it after a landing
    python3 tools/ci_due.py --status [MAIN]    the line for main as it stands: run it at a stretch's end, or when asked what is owed
    python3 tools/ci_due.py --land TREE HEAD [MAIN]    for tools/land.sh: the merge tree, and the line again if main moved

The full set's green run (on the GitHub mirror since 2026-12-09, tools/ci_gh.py) is recorded after every tenth merge that changes game code. Game code is src/main and
src/generated, less the GameTests and their pack; tests, tools and docs alone do not count. The count is read from git: the
merges on main's first-parent line after the last full run, which HANDOFF.md names ("**Full CI** last ran green on HASH", written
by tools/ci_reset.py alone). Nothing writes a number into HANDOFF.md any more: it was "Code merges since: N.", moved by every
game-code ship, which put HANDOFF.md into half of all merges, stopped ships on merge conflicts and read wrong three times
(9 for 10, 32 for 10, 8 for 4). --bump is still taken and does nothing.

A merge that touches saved data, chunk handling or a restart test (a <name>BeforeRestart or <name>AfterRestart GameTest in any
class, or CI's list of them in build.yml) makes a run due soon whatever the count: within five more game-code merges or an hour,
whichever comes first, so two such merges close together share one run. It was "straight after", and such runs were most of all
runs. The next ship says "due now" when the hour has passed, and so does --status, which the reclaimer-guard mod asks every ten
minutes and tells the session.

A due run is recorded from main's green GitHub run (python3 tools/ci_gh.py --record; since 2026-12-09 no machine here runs it).
Its ceiling: due for an hour, or with five more game-code merges on top of it, the line reads "overdue", and whoever is shipping
records it after the ship in hand; a red run on main gets its fix PR first.

A saved-data or chunk hit is a word match on the changed lines, so it names the file and the word: a person decides whether it is
real. A codec field counts as saved data (`fieldOf`, `optionalFieldOf`): a codec-only change to a saved record (i186's job id,
i004's hint times) has none of the NBT words, and on the last 100 merges these two words fired on 4, each a real save change.
A changed line inside a block entity's getUpdateTag or handleUpdateTag is not saved data: what those send a client is never kept,
though they name CompoundTag (the Payload Chamber's getUpdateTag once made "due now"). Chunk words still count there.
"""
import os
import pathlib
import re
import subprocess
import sys
import time

EVERY = 10
# A restart-test, saved-data or chunk change makes a run due soon, not at once: two close together share one run.
SOON_MERGES = 5
SOON_SECONDS = 3600
# The ceiling on a run that is due and has not been run: then the machine that is shipping stops and runs it.
LATE_MERGES = 5
LATE_SECONDS = 3600
LAST_RUN = re.compile(r"\*\*Full CI\*\* last ran green on ([0-9a-f]{7,40})\b")
# An area's own CLAUDE.md (its invariants, beside its code) is docs, though it sits under src/main (12-02: one counted as a merge).
TESTS = re.compile(r"^src/main/java/com/voidreclaimer/gametest/|^src/main/resources/gametest_pack/|^src/main/java/.*/CLAUDE\.md$")
GAME = re.compile(r"^src/(main|generated)/")
# A GameTest class may sit in an area folder (gametest/ships/, gametest-walk-recursive, 2026-12-04).
RESTART = re.compile(r"^src/main/java/com/voidreclaimer/gametest/(?:[a-z]+/)?Restart[A-Za-z]*\.java$|^tools/restart-test\.sh$")
# A restart test is a pair of GameTests named <name>BeforeRestart and <name>AfterRestart, in any class (seven held them on
# 2026-11-15, and only RestartGameTests.java was seen, so helm-restart-hold's pair in AeronauticsGameTests went uncounted), and
# CI lists each one in build.yml: the restart matrix's bare names, or an aero step's tools/restart-test.sh line.
GAMETEST_JAVA = re.compile(r"^src/main/java/com/voidreclaimer/gametest/.*\.java$")
RESTART_METHOD = re.compile(r"\bvoid \w+(Before|After)Restart\(")
RESTART_NAME = re.compile(r"\w(Before|After)Restart\b")
WORKFLOW = ".github/workflows/build.yml"
WORKFLOW_LINE = re.compile(r"restart-test\.sh|^\s*- [a-z][A-Za-z0-9]*\s*$")
HUNK = re.compile(r"^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@")
# A key a hand-written save writes or reads (tag.putLong, Tag.TAG_LONG) counts too: on 2026-11-29 two saved keys went in with no
# type name on their lines (ShipSpeeds' tick and kept), and nothing said a full run was due soon.
SAVED = re.compile(r"\b(CompoundTag|ListTag|SavedData|saveAdditional|loadAdditional|AttachmentType|NbtOps|NbtUtils|optionalFieldOf|fieldOf"
                   r"|putLong|putInt|putBoolean|putDouble|putFloat|putString|putUUID|putByte|putShort|putIntArray|putLongArray|getLong|getUUID|hasUUID"
                   r"|TAG_LONG|TAG_INT|TAG_COMPOUND|TAG_LIST|TAG_STRING|TAG_DOUBLE|TAG_BYTE)\b")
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
        else:
            saved = SAVED.search(line)
            if saved and file.endswith(".java"):
                # The file is read only for a line with a save word, and once: a git start for each changed line made a landing of the
                # 3D models (75,000 lines) take minutes, and every landing after it reads that merge again.
                if (rev, file) not in spans:
                    spans[rev, file] = sync_spans(show(rev, file))
                if any(number in span for span in spans[rev, file]):
                    saved = None  # a client-sync method changes what a client is sent, not what is saved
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


def changed(base, head="HEAD"):
    return [f for f in git("diff", "--name-only", "--no-renames", base, head).splitlines() if f]


def is_game(files):
    return any(GAME.search(f) and not TESTS.search(f) for f in files)


def last_run(rev):
    """The commit of the last full run, as HANDOFF.md at rev names it ("**Full CI** last ran green on HASH", which only
    tools/ci_reset.py writes), or None."""
    try:
        found = LAST_RUN.search(git("show", f"{rev}:HANDOFF.md"))
        return git("rev-parse", "--verify", "-q", found.group(1) + "^{commit}").strip() if found else None
    except subprocess.CalledProcessError:
        return None


def trigger(base, head, files):
    """What in base..head makes a run due soon whatever the count, in words, or None: a restart test, saved data, chunk handling."""
    restart = [f for f in files if RESTART.search(f)] + restart_files(files, base, head)
    if restart:
        return f"changes a restart test ({pathlib.Path(restart[0]).name})"
    found = hits(base, head)
    if found:
        name, word, kind = found[0]
        more = f" and {len(found) - 1} more file{'s' if len(found) > 2 else ''}" if len(found) > 1 else ""
        return f"may touch {kind} ({name}: {word}{more})"
    return None


def history(last, main):
    """Every commit on main's first-parent line after the last full run, oldest first: its short hash, its time, whether it changes
    game code (a commit made on main directly, which the rules never do, counts as one) and its trigger."""
    out = []
    for sha in git("rev-list", "--first-parent", "--reverse", f"{last}..{main}").split():
        files = changed(f"{sha}^1", sha)
        out.append({"sha": sha[:9], "time": int(git("show", "-s", "--format=%ct", sha).strip()), "game": is_game(files),
                    "trigger": trigger(f"{sha}^1", sha, files)})
    return out


def merges_since(commit, main="origin/main"):
    """The game-code merges on main's first-parent line after commit."""
    return sum(1 for sha in git("rev-list", "--first-parent", f"{commit}..{main}").split() if is_game(changed(f"{sha}^1", sha)))


def now():
    return int(os.environ.get("VR_CI_DUE_NOW") or time.time())


def clock(seconds):
    return time.strftime("%H:%M", time.localtime(seconds))


WHERE = " Record the green GitHub run that holds them (python3 tools/ci_gh.py --record); after an hour or five more game-code merges it is overdue (CLAUDE.md, rule 8)."


def decide(entries, mine=None):
    """The line to print. `entries` is main's history since the last full run; `mine` is the merge being shipped, as an entry with
    no hash, or None when the question is about main as it stands.

    Every tenth game-code merge makes a run due. A restart-test, saved-data or chunk change makes one due soon: within SOON_MERGES
    more game-code merges or SOON_SECONDS, whichever comes first, so that two such changes close together share one run (the
    owner, 2026-11-28; it was "due now", and only about 28% of runs came from the count).

    A run that is due is recorded from main's green GitHub run. The ceiling (the owner, 2026-11-28): once it has been due for
    LATE_SECONDS, or LATE_MERGES more game-code merges have landed on top of it, it is overdue, and whoever is shipping records
    it after the ship in hand (since 2026-12-09 the full set runs on GitHub, not on a machine here)."""
    every = entries + ([mine] if mine else [])
    games = [i for i, entry in enumerate(every) if entry["game"]]
    count = len(games)
    tally = f"{count} of {EVERY} game-code merges"
    first = next((i for i, entry in enumerate(every) if entry["trigger"]), None)
    # When the run became due, and at which entry (None: by the clock alone), with the words for why.
    due = []
    if count >= EVERY:
        due.append((every[games[EVERY - 1]]["time"], games[EVERY - 1], f"{tally}"))
    if first is not None:
        waiting = every[first]
        after = [i for i in games if i > first]
        who = "this merge" if waiting is mine else f"{waiting['sha']} (merged {clock(waiting['time'])})"
        if len(after) >= SOON_MERGES:
            at = after[SOON_MERGES - 1]
            due.append((every[at]["time"], at, f"{who} {waiting['trigger']}, and {len(after)} game-code merges have landed since ({tally})"))
        if now() >= waiting["time"] + SOON_SECONDS:
            due.append((waiting["time"] + SOON_SECONDS, None, f"{who} {waiting['trigger']}, and an hour has passed ({tally})"))
    if due:
        since, at, why = min(due, key=lambda found: found[0])
        on_top = sum(1 for i in games if (i > at if at is not None else every[i]["time"] >= since))
        if on_top >= LATE_MERGES or now() >= since + LATE_SECONDS:
            waited = f"{on_top} more game-code merges have landed on top" if on_top >= LATE_MERGES else "that is over an hour"
            return (f"Full CI: overdue: {why}. Due since {clock(since)}, and {waited}: finish the ship in hand, then record the green"
                    f" GitHub run that holds them (python3 tools/ci_gh.py --record); a red run on main gets its fix PR first (CLAUDE.md, rule 8).")
        return f"Full CI: due now: {why}.{WHERE}"
    if first is not None:
        left = SOON_MERGES - len(after)
        by = waiting["time"] + SOON_SECONDS
        return (f"Full CI: due soon: {who} {waiting['trigger']}: a run is due in {left} more game-code merge{'s' if left != 1 else ''}"
                f" or at {clock(by)}, whichever comes first ({tally}).")
    if mine and not mine["game"]:
        return f"Full CI: not due: no game code changed ({tally})."
    return f"Full CI: not due: {tally}, no saved-data, chunk or restart-test change."


def line_for(main, head=None, base=None):
    """The line for main as it stands, or for head merged onto it (its own changes are base..head; base defaults to main)."""
    theirs = last_run(main)
    ours = last_run(head) if head else None
    if ours and ours != theirs:
        # A branch made before main recorded a newer run still names the older one in its HANDOFF.md: that is main's record
        # where the branch began, not a run the branch records (on 12-02 six landings read "13 of 10 since, not due").
        try:
            fork = base or git("merge-base", main, head).strip()
        except subprocess.CalledProcessError:
            fork = None
        if fork and last_run(fork) == ours:
            ours = None
    if (ours or theirs) is None:
        return "Full CI: HANDOFF.md names no last run (\"**Full CI** last ran green on HASH\"), so nothing is counted."
    if head is None:
        return decide(history(theirs, main))
    if ours and ours != theirs:
        # A branch that records a full run (tools/ci_reset.py): the count is what has landed since that run.
        count = merges_since(ours, main)
        return f"Full CI: not due: this merge records the run on {ours[:9]}; {count} of {EVERY} game-code merges since."
    files = changed(base or main, head)
    return decide(history(theirs, main), {"sha": None, "time": now(), "game": is_game(files), "trigger": trigger(base or main, head, files)})


def main(argv):
    if argv[:1] in (["-h"], ["--help"]):
        # Before anything reads an argument as a commit: "-h" once went to git rev-list as a commit and crashed.
        print(__doc__.split("\n\n")[1])
        return 0
    if any(a.startswith("-") and a not in ("--land", "--status", "--bump") for a in argv):
        print("usage: tools/ci_due.py [BASE] | --status [MAIN] | --land TREE HEAD [MAIN] (-h for more)", file=sys.stderr)
        return 2
    if argv[:1] == ["--land"]:
        if len(argv) not in (3, 4):
            print("usage: tools/ci_due.py --land TREE HEAD [MAIN]", file=sys.stderr)
            return 2
        # The count is read from git, so the merge tree is right as it is: nothing in it holds a number to mend.
        print(argv[1])
        main_rev = argv[3] if len(argv) == 4 else "origin/main"
        base = git("merge-base", main_rev, argv[2]).strip()
        if base != git("rev-parse", main_rev).strip():
            print(line_for(main_rev, argv[2], base) + " Counted again at the landing: main moved during the checks.")
        return 0
    if argv[:1] == ["--status"]:
        print(line_for(argv[1] if len(argv) > 1 else "origin/main"))
        return 0
    # --bump is still taken, and does nothing: there is no counter to move.
    rest = [a for a in argv if a != "--bump"]
    base = rest[0] if rest else "origin/main"
    print(line_for(base, "HEAD"))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
