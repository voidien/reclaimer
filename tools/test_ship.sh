#!/usr/bin/env bash
# Tests that tools/ship.sh skips a verify that already passed for the same tree, stops a branch that undoes main, carries another author's address or names a model, and hands over to main's copy of itself when merging main brings a newer one, on a throwaway repository
# with stand-ins for Gradle, tools/verify.sh and tools/land.sh.
set -eu
# A ship that runs this test (through tools/verify.sh) may have been asked to fold or to allow removals: the test's own ships were not.
# Nor did it export an author: GIT_AUTHOR_* and GIT_COMMITTER_* beat the `git -c user.email=t@t` of `g` below, so a shipper that sets them
# (as the T14's wrapper does) would make the test's "another author" commit the owner's, and the check that refuses it would seem broken.
unset SHIP_FOLD SHIP_DELETIONS_MEANT SHIP_UNCLOSED_MEANT SHIP_LOOKS LOOK_REGRESS_DIR SHIP_VERIFY_TIMEOUT VERIFY_DOES VR_WAIT_DIR VR_PAGE_ANSWERS GIT_AUTHOR_NAME GIT_AUTHOR_EMAIL GIT_COMMITTER_NAME GIT_COMMITTER_EMAIL CLAUDE_SESSION_URL
here="$(cd "$(dirname "$0")" && pwd)"
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
g() { git -c user.name=t -c user.email=t@t "$@"; }
git init -q --bare -b main "$dir/forge.git"
git clone -q "$dir/forge.git" "$dir/work" 2>/dev/null
cd "$dir/work"
mkdir tools
cp "$here/ship.sh" tools/ship.sh
cp "$here/verified_tree.sh" tools/verified_tree.sh
printf '#!/bin/sh\nexit 0\n' > gradlew
# VERIFY_DOES, when a test sets it, is what the stand-in does first: sleeps, and files in $VR_WAIT_DIR as tools/gametest.sh leaves them.
printf '#!/bin/sh\n[ -z "${VERIFY_DOES:-}" ] || eval "$VERIFY_DOES"\necho "verify ran"\n' > tools/verify.sh
printf '#!/bin/sh\n[ -f "$3" ] || { echo "no file $3"; exit 2; }\necho "landed $1 with $(cat "$3")"\n' > tools/land.sh
printf 'print("ok")\n' > tools/progression.py
cp "$here/progress_fold.py" tools/progress_fold.py
cp "$here/closes_check.py" tools/closes_check.py
cp "$here/look_guard.py" tools/look_guard.py
chmod +x gradlew tools/*.sh
printf 'build/\n' > .gitignore
mkdir build
g add -A && g commit -q -m root && git branch -M main && git push -q origin main
echo body > ../body.md
fail() { echo "FAIL $1"; exit 1; }

git checkout -q -b same
echo a > a.txt
out=$(bash tools/ship.sh "a" "A" ../body.md 2>&1) || fail "a plain ship: $out"
grep -q "landed same" <<< "$out" || fail "a plain ship lands: $out"
grep -q "newer tools/ship.sh" <<< "$out" && fail "a plain ship said main's copy was newer"

git checkout -q -b faulted origin/main
echo c > c.txt
echo '[]' > .fault-backup.json
out=$(bash tools/ship.sh "c" "C" ../body.md 2>&1) && fail "a ship with a fault still in went on: $out"
grep -q "fault.py --restore" <<< "$out" || fail "a fault still in says how to put it back: $out"
[ "$(git log -1 --format=%s)" = "c" ] && fail "a fault still in was committed"
rm .fault-backup.json c.txt
# The copy of src/generated a datagen fault keeps is a fault that may still be in too (tools/fault.py, idea t1122b-fault-datagen).
git checkout -q -b faulted-datagen origin/main
echo g > g.txt
mkdir .fault-generated
out=$(bash tools/ship.sh "g" "G" ../body.md 2>&1) && fail "a ship with a datagen fault's copy still there went on: $out"
grep -q "fault.py --restore" <<< "$out" || fail "a datagen fault's copy still there says how to put it back: $out"
rmdir .fault-generated && rm g.txt

# Player text with no client-look line in the note is warned about, and still lands (owner, 2026-11-16, b1116-client-look).
git checkout -q -b words origin/main
mkdir -p lang docs/progress
echo '{"a": "The clamp is off."}' > lang/en_us.json
printf '## Words\n- Said.\n' > docs/progress/words.md
out=$(bash tools/ship.sh "w" "W" ../body.md 2>&1) || fail "player text with no client look: $out"
grep -q "warning: this branch adds player text" <<< "$out" || fail "player text with no client look is warned about: $out"
grep -q "landed words" <<< "$out" || fail "player text with no client look still lands: $out"
git checkout -q -b looked origin/main
mkdir -p lang docs/progress
echo '{"b": "The clamp is on."}' > lang/en_us.json
printf '## Words\n- Client look: read on the clamp.\n' > docs/progress/looked.md
out=$(bash tools/ship.sh "l" "L" ../body.md 2>&1) || fail "player text with a client look: $out"
grep -q "warning: this branch adds player text" <<< "$out" && fail "player text with a client look was warned about: $out"

# A note is a handoff: one that does not say what was tested is warned about, and still lands; a whole one is not (owner, 2026-12-07,
# n1207a-workflow-tools).
git checkout -q -b halfnote origin/main
mkdir -p docs/progress
printf '## Half (2026-12-08, halfnote)\n- Made `half-thing` work.\n- Known issues: none.\n' > docs/progress/halfnote.md
out=$(bash tools/ship.sh "h" "H" ../body.md 2>&1) || fail "a note with no test line: $out"
grep -q "warning: the handoff in docs/progress/halfnote.md lacks what was tested" <<< "$out" || fail "a note with no test line is warned about: $out"
grep -q "lacks.*a ref" <<< "$out" && fail "a backticked slug is a ref: $out"
grep -q "landed halfnote" <<< "$out" || fail "a note with no test line still lands: $out"
git checkout -q -b wholenote origin/main
mkdir -p docs/progress
printf '## Whole (2026-12-08, wholenote)\n- Made it work, row n1208x-whole.\n- Tests: `WholeTest`.\n- Known issues: none.\n' > docs/progress/wholenote.md
out=$(bash tools/ship.sh "w" "W" ../body.md 2>&1) || fail "a whole note: $out"
grep -q "warning: the handoff in" <<< "$out" && fail "a whole note was warned about: $out"

# Wording a note says its branch retired, still in a design doc, is named with its file and line, and the branch still lands (owner,
# 2026-12-03, n1203s-i-ship-old-wording).
git checkout -q -b oldwords origin/main
cp "$here/old_wording.py" tools/old_wording.py
mkdir -p docs/design docs/progress
printf '# Points\n\nListeners run at the highest priority.\n' > docs/design/points.md
printf '## Death\n- Moved to HIGH.\n\nOld wording: "highest priority"\n' > docs/progress/oldwords.md
out=$(bash tools/ship.sh "o" "O" ../body.md 2>&1) || fail "old wording left in a doc: $out"
grep -q 'old wording "highest priority" is still in docs/design/points.md:3' <<< "$out" || fail "old wording left in a doc is named: $out"
grep -q "landed oldwords" <<< "$out" || fail "old wording left in a doc still lands: $out"

# A branch whose notes bring "Decisions pending" within 1,000 characters of its cap, or over it, is warned in a line naming its share,
# the size after the fold, the cap and what clears it, and still lands; with room to spare it says nothing (owner, 2026-12-03,
# n1203s-i-ship-pending-warn). SHIP_PROGRESS_MEANT=1: the branch writes this stand-in PROGRESS.md by hand.
git checkout -q -b nearcap origin/main
mkdir -p docs/progress src/test/java/com/voidreclaimer
printf '# P\n\n## Ideas for the owner\n- Old idea.\n\n## Decisions pending (for the owner)\n- Old decision.\n\n## Phases\n1. One.\n' > PROGRESS.md
caps() { printf 'static final int IDEAS_MOST = 140_000;\nstatic final int PENDING_MOST = %s;\nstatic final int ROOT_MOST = 27_000;\nstatic final int HANDOFF_MOST = 8_000;\n' "$1" > src/test/java/com/voidreclaimer/ContextSizeTest.java; }
caps 1_085
printf '## A: done\n- A.\n\n## Decisions pending (for the owner)\n- (n1203z-open) A new default.\n' > docs/progress/nearcap.md
out=$(SHIP_PROGRESS_MEANT=1 bash tools/ship.sh "p" "P" ../body.md 2>&1) || fail "a note near the pending cap: $out"
grep -q 'warning: the fold of the 1 note(s) waiting would leave PROGRESS.md.s "Decisions pending (for the owner)" at 85 characters, 1000 under its cap of 1085 (PENDING_MOST), and this branch.s notes add 31 of them. Clear it: python3 tools/progress_fold.py --move-answered' <<< "$out" \
    || fail "a note near the pending cap is warned about with its share: $out"
[ "$(grep -c 'warning: the fold' <<< "$out")" = 1 ] || fail "the ideas list, far from its cap, was warned about too: $out"
grep -q "landed nearcap" <<< "$out" || fail "a note near the pending cap still lands: $out"
# The Running page's answers in VR_PAGE_ANSWERS answer the note's row, so its bullet counts as moved out: no warning
# (n1203s-da-fold-reads-page-answers).
mkdir -p ../answers && echo '{"picks": ["Keep"]}' > ../answers/n1203z-open.json
out=$(VR_PAGE_ANSWERS=../answers SHIP_PROGRESS_MEANT=1 bash tools/ship.sh "p" "P" ../body.md 2>&1) || fail "a note answered on the page: $out"
grep -q "warning: the fold" <<< "$out" && fail "a note whose row the page answers was warned about: $out"
grep -q "landed nearcap" <<< "$out" || fail "a note answered on the page lands: $out"
caps 1_086
out=$(SHIP_PROGRESS_MEANT=1 bash tools/ship.sh "q" "Q" ../body.md 2>&1) || fail "a note with room under the pending cap: $out"
grep -q "warning: the fold" <<< "$out" && fail "a note with room under the pending cap was warned about: $out"
grep -q "landed nearcap" <<< "$out" || fail "a note with room under the pending cap lands: $out"

# A HUD, hold or screen change, or a new action bar line, with no "Client look:" in its note stops the ship (owner, 2026-11-26,
# t1126a-client-look-first); a look in the note lets it land, and so does SHIP_UNSEEN_MEANT=1 for a change that shows nothing.
git checkout -q -b hudunseen origin/main
mkdir -p src/main/java/com/x/client/hud docs/progress
echo 'class A {}' > src/main/java/com/x/client/hud/A.java
printf '## Hud\n- Not seen in a client: a word.\n' > docs/progress/hudunseen.md
out=$(bash tools/ship.sh "h" "H" ../body.md 2>&1) && fail "a HUD change with no client look went on: $out"
grep -q "has no 'Client look:' line" <<< "$out" || fail "the client look check says why: $out"
grep -q "landed hudunseen" <<< "$out" && fail "a HUD change with no client look landed"
out=$(SHIP_UNSEEN_MEANT=1 bash tools/ship.sh "h" "H" ../body.md 2>&1) || fail "SHIP_UNSEEN_MEANT lets it land: $out"
grep -q "landed hudunseen" <<< "$out" || fail "SHIP_UNSEEN_MEANT lands it: $out"
git checkout -q -b hudseen origin/main
mkdir -p src/main/java/com/x/client/screen docs/progress
echo 'class B {}' > src/main/java/com/x/client/screen/B.java
printf '## Screen\n- Client look: seen in the test client.\n' > docs/progress/hudseen.md
out=$(bash tools/ship.sh "s" "S" ../body.md 2>&1) || fail "a screen change with a client look: $out"
grep -q "landed hudseen" <<< "$out" || fail "a screen change with a client look lands: $out"
git checkout -q -b barunseen origin/main
mkdir -p src/main/java/com/x/machine docs/progress
printf 'class C { void f(Object p) { p.displayClientMessage("x", true); } }\n' > src/main/java/com/x/machine/C.java
printf '## Bar\n- Not seen in a client: an action bar line.\n' > docs/progress/barunseen.md
out=$(bash tools/ship.sh "b" "B" ../body.md 2>&1) && fail "a new action bar line with no client look went on: $out"
grep -q "1 action bar line" <<< "$out" || fail "the client look check counts the action bar line: $out"
git checkout -q -b plainserver origin/main
mkdir -p src/main/java/com/x/machine docs/progress
echo 'class D {}' > src/main/java/com/x/machine/D.java
printf '## Server\n- Not seen in a client: a server rule.\n' > docs/progress/plainserver.md
out=$(bash tools/ship.sh "p" "P" ../body.md 2>&1) || fail "a server change with no client look: $out"
grep -q "landed plainserver" <<< "$out" || fail "a server change with no client look lands: $out"

# A commit made under any address but the owner's noreply one stops the ship (owner, 2026-11-13), and the printed rewrite lets it land.
git checkout -q -b stranger origin/main
echo s > s.txt
g add -A && g commit -q -m "by another address"
out=$(bash tools/ship.sh "s" "S" ../body.md 2>&1) && fail "a branch with another author went on: $out"
grep -q "other than 99926166+voidien@users.noreply.github.com" <<< "$out" || fail "the author check says why: $out"
grep -q "t@t" <<< "$out" || fail "the author check names the address: $out"
grep -q "landed stranger" <<< "$out" && fail "a branch with another author landed"
git -c user.name=voidien -c user.email=99926166+voidien@users.noreply.github.com rebase -q --exec 'git commit -q --amend --no-edit --reset-author' "$(git merge-base origin/main HEAD)"
out=$(bash tools/ship.sh "s" "S" ../body.md 2>&1) || fail "the rewritten branch: $out"
grep -q "landed stranger" <<< "$out" || fail "the rewritten branch lands: $out"

# A commit or a body naming a model stops the ship (i135), and taking the line out lets it land; a Claude-Session line is fine.
me() { git -c user.name=voidien -c user.email=99926166+voidien@users.noreply.github.com "$@"; }
git checkout -q -b named origin/main
echo n > n.txt
me add -A && me commit -q -m $'named\n\nCo-Authored-By: Claude Opus 9 <noreply@anthropic.com>\nClaude-Session: https://example.invalid/s'
out=$(bash tools/ship.sh "n" "N" ../body.md 2>&1) && fail "a commit naming a model went on: $out"
grep -q "name a model" <<< "$out" || fail "the model check says why: $out"
grep -qi "co-authored-by: claude opus 9" <<< "$out" || fail "the model check shows the line: $out"
grep -q "landed named" <<< "$out" && fail "a commit naming a model landed"
me commit -q --amend -m $'named\n\nClaude-Session: https://example.invalid/s'
printf 'body\n\nCo-authored-by: Claude <noreply@anthropic.com>\n' > ../named-body.md
out=$(bash tools/ship.sh "n" "N" ../named-body.md 2>&1) && fail "a body naming a model went on: $out"
grep -q "^body: Co-authored-by" <<< "$out" || fail "the model check names the body: $out"
out=$(bash tools/ship.sh "n" "N, by Claude Sonnet 9" ../body.md 2>&1) && fail "a title naming a model went on: $out"
grep -q "^title: N, by Claude Sonnet 9" <<< "$out" || fail "the model check names the title: $out"
printf 'body\n\nA `Co-Authored-By:` trailer for Claude is refused; Claude-Session is fine.\n' > ../prose-body.md
out=$(bash tools/ship.sh "n" "N" ../prose-body.md 2>&1) || fail "prose about the rule, not a trailer, stops the reworded branch: $out"
grep -q "landed named" <<< "$out" || fail "the reworded branch lands with prose about the rule: $out"

# A branch commit marked unfinished ("WIP", "fixup!", "squash!") stops the ship (n1215m-da-ship-no-wip); squashed, it lands, and a
# subject that only starts with the letters ("Wipe ...") is no mark.
git checkout -q -b unfinished origin/main
echo w > w.txt
me add -A && me commit -q -m "WIP: half of it"
echo x > x.txt
me add -A && me commit -q -m "fixup! the rest"
out=$(bash tools/ship.sh "w" "W" ../body.md 2>&1) && fail "a WIP commit went on: $out"
grep -q "marked unfinished" <<< "$out" && grep -q " WIP: half of it" <<< "$out" && grep -q " fixup! the rest" <<< "$out" \
    || fail "the unfinished check names each commit: $out"
grep -q "landed unfinished" <<< "$out" && fail "a WIP commit landed"
me reset -q --soft "$(git merge-base origin/main HEAD)" && me commit -q -m "Wipe the slate: both halves"
out=$(bash tools/ship.sh "w" "W" ../body.md 2>&1) || fail "the squashed branch: $out"
grep -q "landed unfinished" <<< "$out" || fail "the squashed branch lands: $out"

# The landing says whether the full CI is due, counted from git since the run HANDOFF.md names: no ship writes a number there.
git checkout -q main && git merge -q --ff-only origin/main
cp "$here/ci_due.py" tools/ci_due.py
echo "**Full CI** last ran green on $(git rev-parse --short=9 HEAD) (a day). When it runs, who runs it" > HANDOFF.md
g add -A && g commit -qm "the last run and the tool that counts from it" && git push -q origin HEAD:main
git checkout -q -b counted origin/main
mkdir -p src/main/java/x && echo "class A {}" > src/main/java/x/A.java
out=$(bash tools/ship.sh "g" "G" ../body.md 2>&1) || fail "a game-code ship: $out"
grep -q "Full CI: not due: 1 of 10" <<< "$out" || fail "the landing says the count: $out"
git diff --quiet origin/main -- HANDOFF.md || fail "a ship wrote HANDOFF.md: $(cat HANDOFF.md)"
out=$(bash tools/ship.sh "g" "G" ../body.md 2>&1) || fail "the same ship again: $out"
git checkout -q -b uncounted origin/main
echo doc > notes.md
out=$(bash tools/ship.sh "h" "H" ../body.md 2>&1) || fail "a docs ship: $out"
grep -q "not due: no game code changed (0 of 10" <<< "$out" || fail "a docs ship says it does not count: $out"

# A note whose headings the fold would refuse stops the ship, not a fold hours later (owner, 2026-11-19, n1119o-notes-at-ship); fixed,
# it lands.
git checkout -q -b bad-note origin/main
mkdir -p docs/progress
printf '## A: done\n- A.\n\n### Ideas for the owner\n- An idea.\n' > docs/progress/bad.md
out=$(bash tools/ship.sh "b" "B" ../body.md 2>&1) && fail "a ship with a note the fold refuses went on: $out"
grep -q "bad.md.*would refuse" <<< "$out" || fail "the refused note is named: $out"
grep -q "landed bad-note" <<< "$out" && fail "a refused note landed: $out"
printf '## A: done\n- A.\n\n## Ideas for the owner\n- (n1211w-fixture-idea) An idea.\n' > docs/progress/bad.md
out=$(bash tools/ship.sh "b" "B" ../body.md 2>&1) || fail "a ship with the note fixed: $out"
grep -q "landed bad-note" <<< "$out" || fail "the fixed note lands: $out"

# A branch that changes the mods names the row the owner sees for it (owner, 2026-11-28): without "Mods row: ID" in its note it
# stops; with it, it lands.
git checkout -q -b mods-change origin/main
mkdir -p tools/claude-mods/guard docs/progress && echo "// a rule" > tools/claude-mods/guard/register.ts
printf '## mods-change: a rule\n- A rule.\n' > docs/progress/mods-change.md
out=$(bash tools/ship.sh "m" "M" ../body.md 2>&1) && fail "a mods change with no row named went on: $out"
grep -q "no 'Mods row: ROW-ID' line" <<< "$out" || fail "the missing row is said: $out"
grep -q "landed mods-change" <<< "$out" && fail "a mods change with no row landed: $out"
printf '## mods-change: a rule\n- A rule.\n\nMods row: n1128b-da-a-rule\n' > docs/progress/mods-change.md
out=$(bash tools/ship.sh "m" "M" ../body.md 2>&1) || fail "a mods change with its row named: $out"
grep -q "landed mods-change" <<< "$out" || fail "the mods change with its row lands: $out"

# Only the fold writes PROGRESS.md (idea t1122d-ship-guards-progress): a branch that edits it by hand is stopped, with the way out said;
# a branch that removes the notes it folds, adds an entry (a note copied in and folded in the same branch) or says SHIP_PROGRESS_MEANT=1 lands.
git checkout -q main && git merge -q --ff-only origin/main
printf '## An entry (2026-11-01, `first`)\n- Said.\n' > PROGRESS.md
mkdir -p docs/progress && printf '## A pending note\n- Said.\n' > docs/progress/pending.md
g add -A && g commit -qm "a folded entry and a note waiting" && git push -q origin HEAD:main
git checkout -q -b hand origin/main
echo '- A look added afterwards.' >> PROGRESS.md
out=$(bash tools/ship.sh "p" "P" ../body.md 2>&1) && fail "a hand edit of PROGRESS.md went on: $out"
grep -q "edits PROGRESS.md and is not a fold" <<< "$out" || fail "the PROGRESS.md check says why: $out"
grep -q "SHIP_PROGRESS_MEANT=1" <<< "$out" || fail "the PROGRESS.md check says the way out: $out"
grep -q "landed hand" <<< "$out" && fail "a hand edit of PROGRESS.md landed"
out=$(SHIP_PROGRESS_MEANT=1 bash tools/ship.sh "p" "P" ../body.md 2>&1) || fail "a meant edit of PROGRESS.md: $out"
grep -q "landed hand" <<< "$out" || fail "a meant edit of PROGRESS.md lands: $out"
git checkout -q -b hand-note origin/main
echo '- A look added afterwards.' >> PROGRESS.md
printf '## A new note\n- Said.\n' > docs/progress/new.md
out=$(bash tools/ship.sh "p" "P" ../body.md 2>&1) && fail "a hand edit with a new note beside it went on (only a removed note says fold): $out"
grep -q "landed hand-note" <<< "$out" && fail "a hand edit with a new note beside it landed"
git checkout -q -b notes-only origin/main
echo '- Said.' >> docs/progress/pending.md
out=$(bash tools/ship.sh "q" "Q" ../body.md 2>&1) || fail "a note edit, PROGRESS.md untouched: $out"
grep -q "landed notes-only" <<< "$out" || fail "a note edit lands: $out"
git checkout -q -b folded origin/main
echo '- The fold wrote this.' >> PROGRESS.md
git rm -q docs/progress/pending.md
out=$(bash tools/ship.sh "f" "F" ../body.md 2>&1) || fail "a fold that removes its note: $out"
grep -q "landed folded" <<< "$out" || fail "a fold that removes its note lands: $out"
git checkout -q -b entry origin/main
printf '\n## Another entry (2026-11-02, `second`)\n- Said.\n' >> PROGRESS.md
out=$(bash tools/ship.sh "e" "E" ../body.md 2>&1) || fail "a branch that adds an entry: $out"
grep -q "landed entry" <<< "$out" || fail "a branch that adds an entry lands: $out"
git checkout -q uncounted

# SHIP_FOLD=1 folds the notes into the same landing, after main is merged in; without it they stay. The stand-in fold reads no note.
printf 'import pathlib, sys\nif __name__ != "__main__":\n    raise ImportError("a stand-in")\nif sys.argv[1:2] in (["--check"], ["--near-cap"]):\n    sys.exit(0)\nopen("../fold-args", "w").write(" ".join(sys.argv[1:]))\nfor f in pathlib.Path("docs/progress").glob("*.md"):\n    open("PROGRESS.md", "a").write(f.read_text()); f.unlink()\n' > tools/progress_fold.py
mkdir -p docs/progress
echo "## A note" > docs/progress/one.md
out=$(bash tools/ship.sh "n" "N" ../body.md 2>&1) || fail "a ship with a note: $out"
[ -e docs/progress/one.md ] || fail "a plain ship folded the notes"
git checkout -q -b folds
echo d > d.txt
out=$(SHIP_FOLD=1 bash tools/ship.sh "d" "D" ../body.md 2>&1) || fail "a folding ship: $out"
grep -q "landed folds" <<< "$out" || fail "a folding ship lands: $out"
[ ! -e docs/progress/one.md ] && grep -q "A note" PROGRESS.md || fail "SHIP_FOLD=1 did not fold the note"
[ "$(git log -1 --format=%s)" = "Fold the progress notes" ] || fail "the fold is its own commit: $(git log -1 --format=%s)"
[ -z "$(git status --porcelain)" ] || fail "the fold left the tree dirty"
[ "$(cat ../fold-args)" = "" ] || fail "a fold with no VR_PAGE_ANSWERS was given arguments: $(cat ../fold-args)"

# The body may be one of the notes the fold removes: the landing still gets its text.
git checkout -q -b folds-body
echo "## The body note" > docs/progress/two.md
out=$(VR_PAGE_ANSWERS=../answers SHIP_FOLD=1 bash tools/ship.sh "e" "E" docs/progress/two.md 2>&1) || fail "a folding ship whose body is a note: $out"
[ "$(cat ../fold-args)" = "--answers ../answers" ] || fail "SHIP_FOLD=1 did not pass VR_PAGE_ANSWERS to the fold: $(cat ../fold-args)"
grep -q "landed folds-body with ## The body note" <<< "$out" || fail "the landing reads the folded note: $out"
grep -q "unbound variable" <<< "$out" && fail "the copy of the body was not cleaned up: $out"
[ ! -e docs/progress/two.md ] && grep -q "The body note" PROGRESS.md || fail "the body note was not folded"

# A branch that takes out what main just gained (a squash onto the wrong commit) stops, unless told the removals are meant.
git checkout -q main && git merge -q --ff-only origin/main
mkdir -p src/main
for i in $(seq 1 60); do echo "int landed$i = $i;"; done > src/main/Big.java
for i in $(seq 1 40); do echo "int small$i = $i;"; done > src/main/Small.java
g add -A && g commit -qm "main gains two files" && git push -q origin HEAD:main
git checkout -q -b tidy origin/main
git rm -q src/main/Small.java
out=$(bash tools/ship.sh "t" "T" ../body.md 2>&1) || fail "a branch that removes 40 landed lines: $out"
grep -q "landed tidy" <<< "$out" || fail "40 removed lines land: $out"
git checkout -q -b undo origin/main
git rm -q src/main/Big.java
out=$(bash tools/ship.sh "u" "U" ../body.md 2>&1) && fail "a branch that undoes main went on: $out"
grep -q "removes 60 lines" <<< "$out" || fail "the guard counts what main loses: $out"
grep -q "Big.java" <<< "$out" || fail "the guard names the file: $out"
grep -q "landed undo" <<< "$out" && fail "a branch that undoes main landed"
out=$(SHIP_DELETIONS_MEANT=1 bash tools/ship.sh "u" "U" ../body.md 2>&1) || fail "meant removals: $out"
grep -q "landed undo" <<< "$out" || fail "meant removals land: $out"

# docs/known-issues.md is built from a file per issue (owner, 2026-11-28): two branches that each fix a neighbouring issue both land,
# the list built again where the merge stops on it, and a branch that edits the list by hand stops before merging.
# The split itself: a main from before it that changed its list since would lose that change at the merge, so the ship stops.
git checkout -q -b presplit origin/main
mkdir -p docs && printf '# Known issues\n\n## World\n\n- Old one.\n' > docs/known-issues.md
g add -A && g commit -qm "an old list" && git push -q origin HEAD:main
git checkout -q -b oldfix origin/main
printf '# Known issues\n\n## World\n\n- Old one.\n- Old two.\n' > docs/known-issues.md
g commit -qam "a line added the old way" && git push -q origin HEAD:main
git checkout -q -b splitter HEAD~1
cp "$here/known_issues.py" tools/known_issues.py
mkdir -p docs/known-issues
printf '# Known issues\n\n## World\n\n<!-- issues -->\n' > docs/known-issues/_layout.md
printf 'area: World\n\nOld one.\n' > docs/known-issues/L5.md
python3 tools/known_issues.py
out=$(bash tools/ship.sh "split" "Split" ../body.md 2>&1) && fail "a split over main's later change to its list went on: $out"
grep -q "merging would lose that change" <<< "$out" || fail "a split over main's later change to its list says why: $out"
grep -q "landed splitter" <<< "$out" && fail "a split over main's later change to its list landed"

git checkout -q -b issues-base origin/main
cp "$here/known_issues.py" tools/known_issues.py
mkdir -p docs/known-issues
printf '# Known issues\n\n## World\n\n<!-- issues -->\n' > docs/known-issues/_layout.md
for n in 1 2 3 4; do printf 'area: World\n\nIssue %s.\n' "$n" > "docs/known-issues/L$n.md"; done
python3 tools/known_issues.py
g add -A && g commit -qm "a list built from its files" && git push -q origin HEAD:main
git checkout -q -b issue2 origin/main
git rm -q docs/known-issues/L2.md && python3 tools/known_issues.py
g commit -qam "issue 2 fixed" && git push -q origin HEAD:main
git checkout -q -b issue3 HEAD~1
git rm -q docs/known-issues/L3.md && python3 tools/known_issues.py
out=$(bash tools/ship.sh "fix 3" "Fix 3" ../body.md 2>&1) || fail "a fix beside one main has: $out"
grep -q "landed issue3" <<< "$out" || fail "a fix beside one main has lands: $out"
grep -q "Issue [23]" docs/known-issues.md && fail "the merged list keeps a fixed issue: $(cat docs/known-issues.md)"
[ "$(grep -c '^- Issue [14]' docs/known-issues.md)" = 2 ] || fail "the merged list lost an open issue: $(cat docs/known-issues.md)"
python3 tools/known_issues.py --check || fail "the merged list is not what the files make"
git checkout -q -b handedit origin/main
echo "- A hand edit." >> docs/known-issues.md
out=$(bash tools/ship.sh "hand" "Hand" ../body.md 2>&1) && fail "a hand edit of the list went on: $out"
grep -q "Put the change in docs/known-issues/" <<< "$out" || fail "a hand edit of the list says where the change goes: $out"
grep -q "landed handedit" <<< "$out" && fail "a hand edit of the list landed"
# A branch that changed an issue's file and left the list as it was has the list built for it.
git checkout -q -b filesonly origin/main
git rm -q docs/known-issues/L4.md
out=$(bash tools/ship.sh "fix 4" "Fix 4" ../body.md 2>&1) || fail "a fix of a file with the list not built: $out"
grep -q "landed filesonly" <<< "$out" || fail "a fix of a file with the list not built lands: $out"
grep -q "Issue 4" docs/known-issues.md && fail "the list was not built for a branch that changed only the files"
# A hand edit that reached main stops a ship, which would drop it, until main's list is built again.
git checkout -q -b mainedit origin/main
echo "- A hand edit on main." >> docs/known-issues.md
g commit -qam "a hand edit on main" && git push -q origin HEAD:main
git checkout -q -b beside HEAD~1
echo x > x.txt
out=$(bash tools/ship.sh "x" "X" ../body.md 2>&1) && fail "a ship over a hand edit on main went on: $out"
grep -q "merging would lose that change" <<< "$out" || fail "a ship over a hand edit on main says why: $out"
git checkout -q -b mainfix origin/main
python3 tools/known_issues.py && g commit -qam "main's list built again" && git push -q origin HEAD:main

# The verify limit counts only verify's own run (n1203s-i-ship-verify-timeout): a second in which a check waits for a lock, a file in
# $VR_WAIT_DIR, is left out. A run that goes on past the limit is still stopped at it, its whole process group with it, as timeout stops it.
git checkout -q -b clock-own origin/main
echo o > o.txt
at=$SECONDS
out=$(SHIP_VERIFY_TIMEOUT=1 VERIFY_DOES='sleep 6.17' bash tools/ship.sh "o" "O" ../body.md 2>&1) && fail "a verify past its limit went on: $out"
grep -q "was stopped after 1 s with nothing failed yet (SHIP_VERIFY_TIMEOUT=N gives it longer). Nothing" <<< "$out" || fail "a verify past its limit says so: $out"
grep -q "landed clock-own" <<< "$out" && fail "a verify past its limit landed"
[ $((SECONDS - at)) -le 5 ] || fail "a verify past its 1 s limit was stopped only after $((SECONDS - at)) s"
ps -eo args | grep -q '^sleep 6[.]17$' && fail "the stopped verify's sleep still runs: its process group was not stopped"
git checkout -q -b clock-waits origin/main
echo w > w.txt
out=$(SHIP_VERIFY_TIMEOUT=3 VERIFY_DOES='touch "$VR_WAIT_DIR/gametest-main-1"; sleep 2; rm "$VR_WAIT_DIR/gametest-main-1"; sleep 1.5' \
    bash tools/ship.sh "w" "W" ../body.md 2>&1) || fail "2 s waiting and 1.5 s of work were stopped by a 3 s limit: $out"
grep -q "landed clock-waits" <<< "$out" || fail "a verify that waited for a lock lands: $out"
[ ! -e build/ship-verify-waits ] || fail "the waits folder outlives the ship: $(ls -A build/ship-verify-waits)"
git checkout -q -b clock-stuck origin/main
echo k > k.txt
out=$(SHIP_VERIFY_TIMEOUT=1 VERIFY_DOES='touch "$VR_WAIT_DIR/gametest-aero-1"; sleep 6.17' bash tools/ship.sh "k" "K" ../body.md 2>&1) \
    && fail "a wait that never ends went on: $out"
grep -q "was stopped after waiting 1 s for a GameTest slot or its checkout's suite lock" <<< "$out" || fail "a wait past the limit says so: $out"
git checkout -q -b clock-unit origin/main
echo u > u.txt
out=$(SHIP_VERIFY_TIMEOUT=1m VERIFY_DOES='sleep 1.5' bash tools/ship.sh "u" "U" ../body.md 2>&1) || fail "1m read as less than 2 s: $out"
grep -q "landed clock-unit" <<< "$out" || fail "a limit in minutes lands: $out"
git checkout -q -b clock-word origin/main
echo n > n.txt
out=$(SHIP_VERIFY_TIMEOUT=soon bash tools/ship.sh "n" "N" ../body.md 2>&1) && fail "a limit that is no number went on: $out"
grep -q "SHIP_VERIFY_TIMEOUT=soon is not a whole number of seconds" <<< "$out" || fail "a limit that is no number says so: $out"

# A tree that already passed tools/verify.sh is not verified again (owner, 2026-12-03, n1203s-ship-skip-verified). The stand-in verify
# leaves build/ship-verify.log when it runs, so the log says whether verify ran; a passing run is recorded by hand as tools/verify.sh does.
common=$(git rev-parse --git-common-dir)
passed() { bash tools/verified_tree.sh record "${1:-branch}" "${2:-$(git merge-base origin/main HEAD)}" "$(git rev-parse 'HEAD^{tree}')" "$(date +%s%N)"; }
verify_ran() { [ -s build/ship-verify.log ]; }
skipbranch() { git checkout -q -b "$1" origin/main; echo "$1" > "$1.txt"; me add -A && me commit -q -m "$1"; rm -f build/ship-verify.log; }
skipbranch skip-same
passed
out=$(bash tools/ship.sh "x" "X" ../body.md 2>&1) || fail "a ship of a tree that passed: $out"
grep -q "skipping tools/verify.sh: this tree" <<< "$out" || fail "a tree that passed says it skipped verify: $out"
verify_ran && fail "a tree that passed ran verify again"
grep -q "landed skip-same" <<< "$out" || fail "a tree that passed lands: $out"
grep -qx "$(git rev-parse HEAD)" "$common/void-reclaimer-verified" || fail "the skipped commit is on the list tools/land.sh reads"
# Main moved: the merge makes another tree, so verify runs.
skipbranch skip-moved
passed
git checkout -q -b main-moves origin/main && echo m > m.txt && me add -A && me commit -q -m "main moves" && git push -q origin HEAD:main
git checkout -q skip-moved && rm -f build/ship-verify.log
out=$(bash tools/ship.sh "x" "X" ../body.md 2>&1) || fail "a ship after main moved: $out"
grep -q "skipping tools/verify.sh" <<< "$out" && fail "a ship after main moved skipped verify: $out"
verify_ran || fail "a ship after main moved did not run verify"
# Changed since the pass: a file added after it, uncommitted (ship commits it) or committed, is another tree.
skipbranch skip-dirty
passed
echo more > more.txt
out=$(bash tools/ship.sh "x" "X" ../body.md 2>&1) || fail "a ship with a file added after the pass: $out"
grep -q "skipping tools/verify.sh" <<< "$out" && fail "a ship with an uncommitted file added after the pass skipped verify: $out"
verify_ran || fail "a ship with a file added after the pass did not run verify"
skipbranch skip-committed
passed
echo more > more.txt && me add -A && me commit -q -m more && rm -f build/ship-verify.log
out=$(bash tools/ship.sh "x" "X" ../body.md 2>&1) || fail "a ship with a commit added after the pass: $out"
grep -q "skipping tools/verify.sh" <<< "$out" && fail "a ship with a commit added after the pass skipped verify: $out"
verify_ran || fail "a ship with a commit added after the pass did not run verify"
# A pass recorded in a dirty work tree is no pass: only the clean tree is the one that was checked.
skipbranch skip-unclean
echo stray > stray.txt
passed
rm stray.txt && rm -f build/ship-verify.log
out=$(bash tools/ship.sh "x" "X" ../body.md 2>&1) || fail "a ship after a pass in a dirty tree: $out"
grep -q "skipping tools/verify.sh" <<< "$out" && fail "a pass recorded in a dirty work tree skipped verify: $out"
# SHIP_VERIFY_ALWAYS=1 runs it anyway.
skipbranch skip-always
passed
out=$(SHIP_VERIFY_ALWAYS=1 bash tools/ship.sh "x" "X" ../body.md 2>&1) || fail "a ship with SHIP_VERIFY_ALWAYS: $out"
grep -q "skipping tools/verify.sh" <<< "$out" && fail "SHIP_VERIFY_ALWAYS=1 skipped verify: $out"
verify_ran || fail "SHIP_VERIFY_ALWAYS=1 did not run verify"
# A limit that is no number stops a ship that would skip verify too.
skipbranch skip-clock
passed
out=$(SHIP_VERIFY_TIMEOUT=soon bash tools/ship.sh "x" "X" ../body.md 2>&1) && fail "a skipping ship with a limit that is no number went on: $out"
grep -q "SHIP_VERIFY_TIMEOUT=soon is not a whole number of seconds" <<< "$out" || fail "a skipping ship with a limit that is no number says so: $out"
# The files the checks are chosen by: a pass whose own diff saw nothing changed (its base is HEAD) says nothing about the files this
# tree differs from main in, unless it was a run of everything.
skipbranch skip-files
passed branch "$(git rev-parse HEAD)"
out=$(bash tools/ship.sh "x" "X" ../body.md 2>&1) || fail "a ship after a pass that saw other files: $out"
grep -q "skipping tools/verify.sh" <<< "$out" && fail "a pass that chose its checks by other files skipped verify: $out"
verify_ran || fail "a pass that chose its checks by other files did not run verify"
skipbranch skip-all
passed all "$(git rev-parse HEAD)"
out=$(bash tools/ship.sh "x" "X" ../body.md 2>&1) || fail "a ship after a run of everything: $out"
grep -q "skipping tools/verify.sh: this tree.*mode all" <<< "$out" || fail "a run of everything covers any files: $out"
verify_ran && fail "a run of everything was verified again"

# Asked by hand with the work tree changed, the answer is verify too (ship commits everything first, so only a direct call shows it).
skipbranch skip-direct
passed
echo edited >> skip-direct.txt
bash tools/verified_tree.sh check origin/main > /dev/null && fail "a changed work tree was said to have passed"
git checkout -q -- skip-direct.txt
bash tools/verified_tree.sh check origin/main > /dev/null || fail "a clean tree that passed was said not to have"

# The real tools/verify.sh records the tree it started on, as passed only, with its own mode and merge-base, and nothing when the tree
# changed during the run: a commit made then, or a file written and put back (a tools/fault.py fault), is not what was checked. Its checks
# for a branch that changes one doc are the two stand-ins below (the stand-in for tools/progression.py commits or rewrites a file when told).
git checkout -q -b real-verify origin/main
cp "$here/verify.sh" tools/real-verify.sh
cat > tools/progression.py <<'PY'
import os, subprocess, sys
does = os.environ.get("VR_VERIFY_DOES", "")
if does == "commit":
    open("docs/later.md", "w").write("later\n")
    subprocess.run(["git", "-c", "user.name=voidien", "-c", "user.email=99926166+voidien@users.noreply.github.com", "add", "-A"], check=True)
    subprocess.run(["git", "-c", "user.name=voidien", "-c", "user.email=99926166+voidien@users.noreply.github.com", "commit", "-q", "-m", "later"], check=True)
elif does == "reset":
    subprocess.run(["git", "reset", "-q", "--hard", "HEAD~1"], check=True)
elif does == "unstray":
    os.remove("docs/stray.md")
elif does == "touch":
    text = open("docs/real.md").read()
    open("docs/real.md", "w").write("faulted\n")
    open("docs/real.md", "w").write(text)
sys.exit(1 if does == "fail" else 0)
PY
printf 'import sys\n' > tools/known_issues.py
printf 'import sys\n' > tools/run_log.py
printf 'import sys\n' > tools/found_scripts.py
printf '^nothing-is-a-rule-file$\n' > tools/rule-files.txt
me add -A && me commit -q -m "real verify's stand-ins" && git push -q origin HEAD:main && git fetch -q origin
mkdir -p docs && echo real > docs/real.md
me add -A && me commit -q -m "real verify"
trees=$common/void-reclaimer-verified-trees
lines() { [ -f "$trees" ] && wc -l < "$trees" || echo 0; }
n=$(lines)
VR_VERIFY_DOES=fail bash tools/real-verify.sh > /dev/null 2>&1 && fail "the stand-in check that fails failed nothing"
[ "$(lines)" = "$n" ] || fail "a failing tools/verify.sh recorded its tree"
bash tools/real-verify.sh > ../real-verify.log 2>&1 || fail "the real tools/verify.sh on a doc: $(cat ../real-verify.log)"
[ "$(lines)" = $((n + 1)) ] || fail "a passing tools/verify.sh recorded nothing"
read -r t b mode _ < <(tail -n 1 "$trees")
[ "$t" = "$(git rev-parse 'HEAD^{tree}')" ] || fail "tools/verify.sh recorded another tree than its own"
[ "$b" = "$(git merge-base origin/main HEAD)" ] || fail "tools/verify.sh recorded another base than its merge-base"
[ "$mode" = branch ] || fail "tools/verify.sh for a branch recorded mode $mode"
n=$(lines)
VR_VERIFY_DOES=commit bash tools/real-verify.sh > /dev/null 2>&1 || fail "the real tools/verify.sh with a commit made during it"
[ "$(git log -1 --format=%s)" = later ] || fail "the stand-in made no commit during the run"
[ "$(lines)" = "$n" ] || fail "a commit made during tools/verify.sh was recorded as passed"
VR_VERIFY_DOES=touch bash tools/real-verify.sh > /dev/null 2>&1 || fail "the real tools/verify.sh with a file written during it"
[ -z "$(git status --porcelain)" ] || fail "the stand-in left the file it wrote changed"
[ "$(lines)" = "$n" ] || fail "a file written and put back during tools/verify.sh was recorded as passed"
# A tree changed during the run with no file written (a reset to the commit before) is not the tree that was checked either.
VR_VERIFY_DOES=reset bash tools/real-verify.sh > /dev/null 2>&1 || fail "the real tools/verify.sh with a reset during it"
[ "$(git log -1 --format=%s)" = "real verify" ] || fail "the stand-in did not reset during the run"
[ "$(lines)" = "$n" ] || fail "a tree reset during tools/verify.sh was recorded as passed"
# Dirty when it started, clean when it ended: what was checked had a file the tree does not.
echo stray > docs/stray.md
VR_VERIFY_DOES=unstray bash tools/real-verify.sh > /dev/null 2>&1 || fail "the real tools/verify.sh in a dirty tree"
[ ! -e docs/stray.md ] || fail "the stand-in left the stray file"
[ "$(lines)" = "$n" ] || fail "tools/verify.sh started in a dirty work tree recorded a tree"

# A branch that builds an approved idea and has no Closes line for it is refused before the commit (n1216b-idea-ship-closes-refuse;
# it was a warning, idea 12 of the Mission Control round 3, ship-closes-hint). Whole words only; a struck line, a passing mention and
# an id inside a longer id do not count; a Closes line in any note of the branch, or on main, does.
git checkout -q -b approved-setup origin/main
mkdir -p docs/progress docs/history
cat > docs/approved-ideas.md <<'APPROVED'
# Approved ideas

## Build it

### Workflow and tools

- (n1204x-open-idea) **An open idea** (the owner): text.
- ~~(n1204x-struck-idea) **A struck idea**: text.~~ **Built (2026-12-01, `struck-idea`).**
- (n1204x-closed-idea) **An idea closed by a note**: text.
- (n1204x-landed-idea) **An idea closed on main already**: text.
- (i0360) **A longer id**: text.
- (i500, n1204x-two-ids) **Two ids in a bracket**: text.

## Waiting on the owner

- (n1204x-waiting) **Not under Build it**: text.
APPROVED
cat > docs/history/running-decisions-answered.md <<'ANSWERED'
- `n1204x-idea-answered-row` An answered row: **Build it** Build it: yes.
  Closes: n1204x-landed-idea
ANSWERED
g add -A && g commit -q -m "approved list" && git push -q origin HEAD:main
refused="seems to build approved idea"
note() { printf '%s\n' "$2" "- Said." > "docs/progress/$1.md"; }
hinted() { git checkout -q -b "$1" origin/main; shift; note "$@"; }
passes() { out=$(bash tools/ship.sh "$1" "$1" ../body.md 2>&1) || fail "$2 stops the ship: $out"; grep -q "$refused" <<< "$out" && fail "$2 is refused: $out"; true; }
hinted open-idea open-idea "## Open idea (2026-12-04, open-idea)"
before=$(git rev-parse HEAD)
out=$(bash tools/ship.sh "o" "O" ../body.md 2>&1) && fail "a slug that matches an open id with no Closes line lands: $out"
grep -q "$refused n1204x-open-idea (the branch is named open-idea), and no note closes it" <<< "$out" || fail "a slug that matches an open id is refused, naming it: $out"
grep -qx "  - Closes: n1204x-open-idea" <<< "$out" || fail "the refusal gives the line to add: $out"
grep -q "to docs/progress/open-idea.md and ship again" <<< "$out" || fail "the refusal names the note: $out"
[ "$(git rev-parse HEAD)" = "$before" ] && [ -n "$(git status --porcelain)" ] || fail "a refused ship committed nothing"
grep -q "landed" <<< "$out" && fail "a refused ship landed: $out"
printf -- '- Closes: n1204x-open-idea\n' >> docs/progress/open-idea.md
passes o "the line added to the uncommitted note"
grep -q "landed open-idea" <<< "$out" || fail "a ship with its Closes line lands: $out"
hinted meant-idea unrelated "## Builds n1204x-open-idea (2026-12-04, meant-idea)"
out=$(SHIP_UNCLOSED_MEANT=1 bash tools/ship.sh "m" "M" ../body.md 2>&1) || fail "SHIP_UNCLOSED_MEANT=1 lets a branch through: $out"
grep -q "landed meant-idea" <<< "$out" || fail "SHIP_UNCLOSED_MEANT=1 lands: $out"
hinted closed-note unrelated "## Builds n1204x-closed-idea (2026-12-04, closed-note)"
printf '## Other (2026-12-04, closed-note)\n- Closes: n1204x-closed-idea\n' > docs/progress/closed-note.md
passes c "a Closes line in another note of the branch"
hinted landed-idea landed-idea "## Landed (2026-12-04, landed-idea)"
passes l "an idea whose Closes line is on main already"
hinted pen-idea pen-idea "## Part of a slug (2026-12-04, pen-idea)"
passes p "a slug ending an id with no dash before it"
hinted by-heading unrelated "## Builds n1204x-open-idea-x and n1204x-two-ids (2026-12-04, by-heading)"
out=$(bash tools/ship.sh "h" "H" ../body.md 2>&1) && fail "an id in the first heading with no Closes line lands: $out"
grep -q "$refused n1204x-two-ids (the first heading of docs/progress/unrelated.md names it)" <<< "$out" || fail "an id in the first heading is refused: $out"
git checkout -q -- . 2>/dev/null; rm -f docs/progress/unrelated.md
hinted in-passing unrelated "## Something else (2026-12-04, in-passing)"
printf -- '- It follows n1204x-open-idea and i500 in passing.\n' >> docs/progress/unrelated.md
passes p "an id named only in the body"
hinted struck-idea struck "## Struck (2026-12-04, struck-idea)"
passes s "an id on a struck line"
hinted i036 i036 "## Art (2026-12-04, i036)"
passes i "i036 inside i0360"
hinted head-longer unrelated "## Builds n1204x-open-idea-two and i0360b (2026-12-04, head-longer)"
passes g "an open id inside a longer token of the first heading"
hinted waiting waiting "## Waiting (2026-12-04, waiting)"
passes w "an id outside Build it"
hinted two-ids two-ids "## Two (2026-12-04, two-ids)"
out=$(bash tools/ship.sh "t" "T" ../body.md 2>&1) && fail "the second id of a bracket lands: $out"
grep -q "$refused n1204x-two-ids" <<< "$out" || fail "the second id of a bracket is refused: $out"
rm -f docs/progress/two-ids.md
hinted answered-row answered-row "## Answered (2026-12-04, answered-row)"
out=$(bash tools/ship.sh "a" "A" ../body.md 2>&1) && fail "an answered Build-it row lands: $out"
grep -q "$refused n1204x-idea-answered-row" <<< "$out" || fail "an answered Build-it row is refused: $out"
rm -f docs/progress/answered-row.md

# The merge title's opening is looked up in the branch's Mission Control section map, and a title no section knows is warned about, never stopped
# (owner, 2026-12-04, n1204q-da-ship-area-word-1). Kind words, area words, a numbered part and a slug in front are quiet; a missing or broken map is quiet.
areas() { git checkout -q -b "$1" origin/main; mkdir -p tools/mission; if [ "${2:-}" != none ]; then cp "$here/mission/sections.py" tools/mission/sections.py; cp "$here/mission/sections.json" tools/mission/sections.json; fi; echo "$1" > "$1.txt"; }
areaword="names no Mission Control section"
for quiet in "Ships, the helm turns" "Ships: the colon form" "Tools, a check" "Control Panel PR 6, the tabs" "ships, lower case is fine" "area-title: Held, a slug in front" "the full CI ran, on main" "Docs, a note"; do
    areas area-quiet
    out=$(bash tools/ship.sh "q" "$quiet" ../body.md 2>&1) || fail "a title '$quiet': $out"
    grep -q "$areaword" <<< "$out" && fail "the title '$quiet' was warned about: $out"
    grep -q "landed area-quiet" <<< "$out" || fail "the title '$quiet' lands: $out"
    git checkout -q main && git branch -q -D area-quiet
done
areas area-loud
out=$(bash tools/ship.sh "q" "/vrclient framecost times our screens" ../body.md 2>&1) || fail "a title no section knows: $out"
grep -q "warning: the merge title opens with \"/vrclient framecost times our screens\", which $areaword" <<< "$out" || fail "a title no section knows is warned about: $out"
grep -q "nearest: [^,]*, [^,]*, " <<< "$out" || fail "the warning names three area words: $out"
grep -q "landed area-loud" <<< "$out" || fail "a warned title still lands: $out"
git checkout -q main && git branch -q -D area-loud
areas area-slug
out=$(bash tools/ship.sh "q" "area-slug: area-slug: Nonsense words, here" ../body.md 2>&1) || fail "a doubled slug in front: $out"
grep -q 'opens with "Nonsense words"' <<< "$out" || fail "a slug in front is let go and the opening is named: $out"
git checkout -q main && git branch -q -D area-slug
areas area-colon
out=$(bash tools/ship.sh "q" "Nonsense: words, here" ../body.md 2>&1) || fail "a title with a colon: $out"
grep -q 'opens with "Nonsense",' <<< "$out" || fail "the opening is cut at a colon as well as a comma: $out"
git checkout -q main && git branch -q -D area-colon
areas area-nomap none
out=$(bash tools/ship.sh "q" "Nonsense words, here" ../body.md 2>&1) || fail "a branch with no section map: $out"
grep -q "$areaword" <<< "$out" && fail "a missing section map was warned about: $out"
git checkout -q main && git branch -q -D area-nomap
areas area-broken
echo '{ not json' > tools/mission/sections.json
out=$(bash tools/ship.sh "q" "Nonsense words, here" ../body.md 2>&1) || fail "a branch with a broken section map: $out"
grep -q "$areaword" <<< "$out" && fail "a broken section map was warned about: $out"
grep -q "landed area-broken" <<< "$out" || fail "a broken section map still lands: $out"
git checkout -q main && git branch -q -D area-broken

# --faults FILE runs tools/fault.py on the listed faults in the same hold, after fastTest and before the verify, and a fault not caught
# stops the ship (the owner's "Build it" on n1209e-idea-ship-faults-in-hold, 2026-12-09). A stand-in fault.py records its arguments, one
# a line, and whether the verify had run yet, and exits with $FAULT_EXIT; its --check prints $CHECK_OUT and exits with $CHECK_EXIT.
cat > ../fault-stand-in.py <<'PYEOF'
import os, sys
if sys.argv[1:2] == ["--check"]:
    print(os.environ.get("CHECK_OUT", "2 faults, each can go in."))
    sys.exit(int(os.environ.get("CHECK_EXIT", "0")))
with open(os.environ["FAULT_RECORD"], "a") as f:
    f.write("\n".join(sys.argv[1:]) + "\n")
    f.write("verify had run\n" if os.path.exists("build/ship-verify.log") else "before the verify\n")
print("== 2 of 2 faults caught." if os.environ.get("FAULT_EXIT", "0") == "0" else "== 1 of 2 faults caught; not caught: [2].")
sys.exit(int(os.environ.get("FAULT_EXIT", "0")))
PYEOF
export FAULT_RECORD=$dir/fault-record
printf '%s\n' "# the two faults of this branch" "\"main aTest\" A.java 'old text' 'new' --" "  \"unit *B\" B.java 'x y' ''" > ../faults.txt
git checkout -q -b faults-run origin/main
cp ../fault-stand-in.py tools/fault.py
echo f > f.txt
rm -f build/ship-verify.log "$FAULT_RECORD"
out=$(bash tools/ship.sh --faults ../faults.txt "f" "F" ../body.md 2>&1) || fail "a ship with faults all caught: $out"
grep -q "landed faults-run" <<< "$out" || fail "a ship with faults all caught lands: $out"
grep -q "^faults: == 2 of 2 faults caught. (log: build/ship-faults.log)" <<< "$out" || fail "it says how the faults went: $out"
[ "$(paste -sd'|' "$FAULT_RECORD")" = "main aTest|A.java|old text|new|--|unit *B|B.java|x y||before the verify" ] \
    || fail "fault.py gets the file's words as a shell splits them, comment dropped, before the verify: $(paste -sd'|' "$FAULT_RECORD")"
# A first line "same-test: TARGET" becomes fault.py's --same-test, so the faults below name only their edits.
printf '%s\n' "# one test for both" "same-test: main aTest" "A.java 'old text' 'new' --" "B.java 'x' ''" > ../faults-same.txt
git checkout -q -b faults-same origin/main
cp ../fault-stand-in.py tools/fault.py
echo s > s.txt
rm -f build/ship-verify.log "$FAULT_RECORD"
out=$(bash tools/ship.sh --faults ../faults-same.txt "s" "S" ../body.md 2>&1) || fail "a ship with a same-test header: $out"
[ "$(paste -sd'|' "$FAULT_RECORD")" = "--same-test|main aTest|A.java|old text|new|--|B.java|x||before the verify" ] \
    || fail "a same-test header reaches fault.py as --same-test TARGET: $(paste -sd'|' "$FAULT_RECORD")"
grep -q 'no "--"' <<< "$out" && fail "faults joined with -- were warned about: $out"
# Fault lines with no "--" between them run as one fault: fault.py --check names them (exit 1), ship.sh warns of each, and still ships.
printf '%s\n' "same-test: main aTest" "A.java 'old text' 'new'" "B.java 'x' ''" > ../faults-joined.txt
git checkout -q -b faults-joined origin/main
cp ../fault-stand-in.py tools/fault.py
echo j > j.txt
rm -f build/ship-verify.log "$FAULT_RECORD"
out=$(CHECK_EXIT=1 CHECK_OUT=$'../faults-joined.txt:3: a fault starts here with no "--" after the one before it\n2 faults' \
    bash tools/ship.sh --faults ../faults-joined.txt "j" "J" ../body.md 2>&1) || fail "a ship with joined faults: $out"
grep -q '^tools/ship.sh: warning: ../faults-joined.txt:3: a fault starts here with no "--"' <<< "$out" \
    || fail "fault lines with no -- between are warned about: $out"
grep -q "landed faults-joined" <<< "$out" || fail "a warned faults file still ships: $out"
# A fault that cannot go in (its old text not there once) is refused before anything is committed, not after fastTest in the hold.
git checkout -q -b faults-cannot origin/main
cp ../fault-stand-in.py tools/fault.py
echo c > c.txt
rm -f build/ship-verify.log "$FAULT_RECORD"
out=$(CHECK_EXIT=2 CHECK_OUT="A.java: the old text is there 0 times" bash tools/ship.sh --faults ../faults.txt "c" "C" ../body.md 2>&1) \
    && fail "a fault that cannot go in went on: $out"
grep -q "the old text is there 0 times" <<< "$out" && grep -q "cannot go in (above). Nothing was committed." <<< "$out" \
    || fail "a fault that cannot go in says why: $out"
[ "$(git log -1 --format=%s)" = "c" ] && fail "a fault that cannot go in was committed"
[ -e "$FAULT_RECORD" ] && fail "a fault that cannot go in was run"
rm c.txt
# The target in quotes, as a fault line writes its own, is the same target (a lane quoted it and lost a heavy-queue wait to "Run what?").
printf '%s\n' "same-test: 'main aTest'" "A.java 'old text' 'new'" > ../faults-quoted.txt
git checkout -q -b faults-quoted origin/main
cp ../fault-stand-in.py tools/fault.py
echo q > q.txt
rm -f build/ship-verify.log "$FAULT_RECORD"
out=$(bash tools/ship.sh --faults ../faults-quoted.txt "q" "Q" ../body.md 2>&1) || fail "a ship with a quoted same-test header: $out"
[ "$(paste -sd'|' "$FAULT_RECORD")" = "--same-test|main aTest|A.java|old text|new|before the verify" ] \
    || fail "a quoted same-test target loses its quotes: $(paste -sd'|' "$FAULT_RECORD")"
git checkout -q -b faults-missed origin/main
cp ../fault-stand-in.py tools/fault.py
echo m > m.txt
rm -f build/ship-verify.log "$FAULT_RECORD"
out=$(FAULT_EXIT=1 bash tools/ship.sh --faults ../faults.txt "m" "M" ../body.md 2>&1) && fail "a fault not caught went on: $out"
grep -q "a fault was not caught or proved nothing (status 1)" <<< "$out" || fail "a fault not caught says so: $out"
grep -q "not caught: \[2\]" <<< "$out" || fail "and shows fault.py's last lines: $out"
grep -q "landed" <<< "$out" && fail "a fault not caught landed"
[ -e build/ship-verify.log ] && fail "a fault not caught still ran the verify"
git checkout -q -b faults-bad origin/main
echo q > q.txt
printf '"main aTest A.java\n' > ../faults-open.txt
out=$(bash tools/ship.sh --faults ../faults-open.txt "q" "Q" ../body.md 2>&1) && fail "a faults file with a quote left open went on: $out"
grep -q "cannot read the faults" <<< "$out" || fail "a faults file with a quote left open says so: $out"
[ "$(git log -1 --format=%s)" = "q" ] && fail "a bad faults file was committed"
printf '# nothing\n' > ../faults-none.txt
out=$(bash tools/ship.sh --faults ../faults-none.txt "q" "Q" ../body.md 2>&1) && fail "an empty faults file went on: $out"
grep -q "lists no faults" <<< "$out" || fail "an empty faults file says so: $out"
out=$(bash tools/ship.sh --faults ../no-such.txt "q" "Q" ../body.md 2>&1) && fail "a missing faults file went on: $out"
grep -q "cannot read the faults" <<< "$out" || fail "a missing faults file says so: $out"
rm q.txt
git checkout -q -b faults-none origin/main
cp ../fault-stand-in.py tools/fault.py
echo n > n.txt
rm -f "$FAULT_RECORD"
out=$(bash tools/ship.sh "n" "N" ../body.md 2>&1) || fail "a ship with no --faults: $out"
[ -e "$FAULT_RECORD" ] && fail "a ship with no --faults ran fault.py"
grep -q "^faults:" <<< "$out" && fail "a ship with no --faults spoke of faults: $out"
unset FAULT_RECORD

# --precheck runs what needs no heavy lock and stops: main merged in, the recipe list, fastTest through tools/light.sh; no verify, no
# landing (the owner's "Build it" on n1209e-idea-lane-precheck-light, 2026-12-09). Stand-ins: light.sh records its command, the
# recipe list's check fails while $PROG_STALE is set.
printf '#!/bin/sh\necho "$*" >> "$LIGHT_RECORD"\nexec "$@"\n' > ../light-stand-in.sh
printf 'import os, sys\nsys.exit(1 if "--check" in sys.argv and os.environ.get("PROG_STALE") else 0)\n' > ../progression-stand-in.py
export LIGHT_RECORD=$dir/light-record
git checkout -q main && git merge -q --ff-only origin/main
echo main-moved > pre-main.txt && g add pre-main.txt && g commit -qm "main moves" && git push -q origin HEAD:main
git checkout -q -b pre-ok HEAD~1
cp ../light-stand-in.sh tools/light.sh && cp ../progression-stand-in.py tools/progression.py && chmod +x tools/light.sh
echo p > p.txt
rm -f build/ship-verify.log "$LIGHT_RECORD"
out=$(env -u VR_HEAVY_HELD bash tools/ship.sh --precheck "p" "P" ../body.md 2>&1) || fail "a precheck that passes: $out"
grep -q "^precheck passed" <<< "$out" || fail "a precheck that passes says so: $out"
grep -q "landed" <<< "$out" && fail "a precheck landed: $out"
[ -e build/ship-verify.log ] && fail "a precheck ran the verify"
[ -e pre-main.txt ] || fail "a precheck merges main in"
[ "$(cat "$LIGHT_RECORD" 2>/dev/null)" = "./gradlew fastTest -q" ] || fail "a precheck runs fastTest through light.sh: $(cat "$LIGHT_RECORD" 2>/dev/null)"
[ "$(git ls-remote origin refs/heads/pre-ok)" = "" ] || fail "a precheck pushed its branch"
rm -f "$LIGHT_RECORD"
out=$(VR_HEAVY_HELD=1 bash tools/ship.sh --precheck "p" "P" ../body.md 2>&1) || fail "a precheck inside a heavy hold: $out"
[ -e "$LIGHT_RECORD" ] && fail "a precheck inside a heavy hold still went through light.sh"
out=$(PROG_STALE=1 bash tools/ship.sh --precheck "p" "P" ../body.md 2>&1) && fail "a precheck with a stale recipe list passed: $out"
grep -q "docs/recipes.md is stale" <<< "$out" || fail "a stale recipe list says so: $out"
out=$(PROG_STALE=1 bash tools/ship.sh "p" "P" ../body.md 2>&1) || fail "a plain ship does not read the recipe list itself (verify does): $out"
git checkout -q main && git merge -q --ff-only origin/main
# An en_us.json conflict needs runData, a heavy job: the precheck undoes the merge and checks the branch alone.
lang=src/generated/resources/assets/void_reclaimer/lang/en_us.json
mkdir -p "$(dirname "$lang")" && echo '{"a": "main"}' > "$lang" && g add -A && g commit -qm "main's words" && git push -q origin HEAD:main
git checkout -q -b pre-lang HEAD~1
cp ../light-stand-in.sh tools/light.sh && cp ../progression-stand-in.py tools/progression.py && chmod +x tools/light.sh
mkdir -p "$(dirname "$lang")" && echo '{"a": "branch"}' > "$lang"
out=$(bash tools/ship.sh --precheck "l" "L" ../body.md 2>&1) || fail "a precheck with a lang conflict: $out"
grep -q "conflicts with main, which the heavy ship settles" <<< "$out" || fail "a lang conflict is left for the ship: $out"
grep -q "^precheck passed" <<< "$out" || fail "and the branch is still checked: $out"
[ -f "$(git rev-parse --git-path MERGE_HEAD)" ] && fail "a precheck left a merge going"
grep -q branch "$lang" || fail "a precheck kept the branch's words"
git checkout -q main && git merge -q --ff-only origin/main
# The note checks run before the precheck stops, so a lane learns of a slip in its note before it queues for the heavy lock
# (the owner's "Build it" on n1209n-idea-precheck-note-lines, 2026-12-09): a screen change whose note has no "Client look:" stops it.
git checkout -q -b pre-unseen origin/main
cp ../light-stand-in.sh tools/light.sh && cp ../progression-stand-in.py tools/progression.py && chmod +x tools/light.sh
mkdir -p src/main/java/com/x/client/screen docs/progress
echo 'class C {}' > src/main/java/com/x/client/screen/C.java
printf '## Screen\n- Not seen in a client: a word.\n' > docs/progress/pre-unseen.md
rm -f "$LIGHT_RECORD"
out=$(bash tools/ship.sh --precheck "u" "U" ../body.md 2>&1) && fail "a precheck passed a screen change with no client look: $out"
grep -q "has no 'Client look:' line" <<< "$out" || fail "the precheck says why: $out"
[ -e "$LIGHT_RECORD" ] && fail "a precheck ran fastTest after a note check stopped it"
git checkout -q main && git merge -q --ff-only origin/main
unset LIGHT_RECORD

# The look guard (n1216b-idea-look-guard): a branch that touches client rendering or assets runs the look check before it lands, a
# change stops it, SHIP_LOOKS=accept takes changes the note names, the result is kept by src/'s tree, and the baseline moves on after.
git checkout -q -b look-setup origin/main
mkdir -p tools/client-test
# The stand-in shoots LOOK_REPORT's looks (a row a line, as the report has them), each picture "now LOOK", and exits LOOK_EXIT.
cat > tools/client-test/look-regress.sh <<'STANDIN'
#!/bin/bash
echo "run $*" >> "$LOOK_RUNS"
rm -rf build/look-regress && mkdir -p build/look-regress/current
printf '%s\n' "$LOOK_REPORT" | while read -r status look _; do
    [ -n "$look" ] && [ "$status" != missing ] && echo "now $look" > "build/look-regress/current/$(echo "$look" | tr : -).png"
done
printf 'Look regression check against the baseline of x\nsummary\n\n%s\n' "$LOOK_REPORT" > build/look-regress/report.txt
exit "${LOOK_EXIT:-0}"
STANDIN
chmod +x tools/client-test/look-regress.sh
g add -A && g commit -q -m "look stand-in" && git push -q origin HEAD:main
export LOOK_REGRESS_DIR=$dir/baseline LOOK_RUNS=$dir/look-runs
mkdir -p "$LOOK_REGRESS_DIR" && : > "$LOOK_RUNS"
echo old > "$LOOK_REGRESS_DIR/control.png" && echo old > "$LOOK_REGRESS_DIR/gone.png"
printf 'control\ngone\n' > "$LOOK_REGRESS_DIR/looks.txt"
echo '{"commit": "base", "looks": ["control", "gone"]}' > "$LOOK_REGRESS_DIR/manifest.json"
runs() { wc -l < "$LOOK_RUNS"; }
client() { git checkout -q -b "$1" origin/main; mkdir -p src/main/java/x/client; echo "$1" > src/main/java/x/client/A.java; }
git checkout -q -b look-none origin/main
mkdir -p src/main/java/x/server src/generated/resources/assets/x && echo s > src/main/java/x/server/S.java && echo m > src/generated/resources/assets/x/m.json
out=$(bash tools/ship.sh "n" "N" ../body.md 2>&1) || fail "a branch with no client file: $out"
[ "$(runs)" = 0 ] || fail "a branch with no client file (server code, generated assets) ran the look check: $out"
client look-pass
export LOOK_REPORT=$'same     control\nnew      hud:x' LOOK_EXIT=0
out=$(bash tools/ship.sh "p" "P" ../body.md 2>&1) || fail "a client branch whose looks are the same: $out"
[ "$(runs)" = 1 ] || fail "a client branch runs the look check once: $out"
grep -q "landed look-pass" <<< "$out" || fail "a client branch whose looks are the same lands: $out"
[ "$(cat "$LOOK_REGRESS_DIR/control.png")" = old ] || fail "a look found the same keeps its baseline picture"
[ "$(cat "$LOOK_REGRESS_DIR/hud-x.png" 2>/dev/null)" = "now hud:x" ] || fail "a new look joins the baseline after the landing"
grep -q '"commit": "'"$(git log -1 --format=%h -- src)"'"' "$LOOK_REGRESS_DIR/manifest.json" || fail "the manifest names the landed code: $(cat "$LOOK_REGRESS_DIR/manifest.json")"
git checkout -q -b look-asset origin/main
mkdir -p src/main/resources/assets/x/textures && echo t > src/main/resources/assets/x/textures/t.png
out=$(bash tools/ship.sh "t" "T" ../body.md 2>&1) || fail "an asset branch: $out"
[ "$(runs)" = 2 ] || fail "a branch that changes an asset runs the look check: $out"
client look-changed
export LOOK_REPORT=$'changed  control  300 pixels\nmissing  gone  not shot now' LOOK_EXIT=1
out=$(bash tools/ship.sh "c" "C" ../body.md 2>&1) && fail "a changed look lands: $out"
grep -q "^changed  control" <<< "$out" && grep -q "SHIP_LOOKS=accept" <<< "$out" || fail "a changed look is named, with the way through: $out"
grep -q "landed" <<< "$out" && fail "a changed look landed: $out"
printf '## Look (2026-12-16, look-changed)\n- Changed the panel.\n' > docs/progress/look-changed.md
out=$(SHIP_LOOKS=accept bash tools/ship.sh "c" "C" ../body.md 2>&1) && fail "an accept whose note names no look lands: $out"
grep -q "Looks changed: control gone" <<< "$out" || fail "an accept with no Looks changed line gives the line: $out"
[ "$(runs)" = 3 ] || fail "a ship run again on the same src/ shoots again: $(runs) runs"
echo "# the look tools changed" >> tools/client-test/look-regress.sh && me commit -q -am "look tools changed"
out=$(bash tools/ship.sh "c" "C" ../body.md 2>&1) && fail "a changed look lands after the look tools changed: $out"
[ "$(runs)" = 4 ] || fail "a ship after the look tools changed shoots again, with the same src/: $(runs) runs: $out"
printf -- '- Looks changed: `control` (the panel moved).\n' >> docs/progress/look-changed.md
out=$(SHIP_LOOKS=accept bash tools/ship.sh "c" "C" ../body.md 2>&1) && fail "an accept that names one look of two lands: $out"
grep -q "Looks changed: gone" <<< "$out" || fail "an accept names the look its note left out: $out"
printf -- '- Looks changed: gone.\n' >> docs/progress/look-changed.md
out=$(SHIP_LOOKS=accept bash tools/ship.sh "c" "C" ../body.md 2>&1) || fail "an accept whose note names every look: $out"
grep -q "landed look-changed" <<< "$out" || fail "an accepted change lands: $out"
[ "$(runs)" = 4 ] || fail "the accepted ship shot again: $(runs) runs"
[ "$(cat "$LOOK_REGRESS_DIR/control.png")" = "now control" ] || fail "an accepted look's picture joins the baseline"
[ ! -e "$LOOK_REGRESS_DIR/gone.png" ] && ! grep -qx gone "$LOOK_REGRESS_DIR/looks.txt" || fail "an accepted missing look leaves the baseline"
# Narrow (n1219b-idea-look-narrow): a branch whose client files are all listed screens shoots only their looks; one more file, the lot.
screen() { mkdir -p src/main/java/com/voidreclaimer/client/screen; echo "$1" > "src/main/java/com/voidreclaimer/client/screen/$1.java"; }
git checkout -q -b look-narrow origin/main && screen RepairBayScreen && screen ShellPickerScreen
export LOOK_REPORT=$'same     repair_bay' LOOK_EXIT=0
out=$(SHIP_UNSEEN_MEANT=1 bash tools/ship.sh "n" "N" ../body.md 2>&1) || fail "a listed screen's branch: $out"
[ "$(tail -1 "$LOOK_RUNS")" = "run check repair_bay shell_picker" ] || fail "a branch of listed screens shoots only their looks: $(tail -1 "$LOOK_RUNS"): $out"
grep -q "landed look-narrow" <<< "$out" || fail "a listed screen's branch lands: $out"
git checkout -q -b look-wide origin/main && screen RepairBayScreen && screen ReplicatorScreen
out=$(SHIP_UNSEEN_MEANT=1 bash tools/ship.sh "w" "W" ../body.md 2>&1) || fail "a branch with a screen off the list: $out"
[ "$(tail -1 "$LOOK_RUNS")" = "run check" ] || fail "a screen off the list shoots every look: $(tail -1 "$LOOK_RUNS"): $out"
# A debug command's own files (q-dexb5): not due, unless something outside client/debug/ reaches the class; its line in ClientResetEvents neither.
git checkout -q -b look-debug origin/main
root=src/main/java/com/voidreclaimer/client && mkdir -p $root/debug
printf 'class ClientResetEvents {\n    void go() {\n    }\n}\n' > $root/ClientResetEvents.java
echo 'class Kit { Drawn d; }' > $root/Kit.java
echo 'class Drawn { Inner i; }' > $root/debug/Drawn.java
echo 'class Inner {}' > $root/debug/Inner.java
echo 'class Tool { Drawn d; }' > $root/debug/Tool.java
git add -A && g commit -qm "debug base"
due() { python3 -B tools/look_guard.py due HEAD | xargs -rn1 basename | tr '\n' ' '; }
again() { git checkout -q -- . && git clean -qfd src; }
echo '// more' >> $root/debug/Tool.java && echo 'class Fresh {}' > $root/debug/Fresh.java
sed -i 's|^    }$|        // /vrclient fresh\n        event.getDispatcher().register(Commands.literal("x").then(com.voidreclaimer.client.debug.Fresh.command()));\n    }|' $root/ClientResetEvents.java
[ "$(due)" = "" ] || fail "a debug command and its registration are due for the look check: $(due)"
python3 -B tools/look_guard.py due HEAD && fail "due says yes for a debug command alone"
echo '// more' >> $root/Kit.java
[ "$(due)" = "Kit.java " ] || fail "a debug command beside a drawing class leaves that class due: $(due)"
again && echo '// more' >> $root/debug/Drawn.java && echo '// more' >> $root/debug/Inner.java
[ "$(due)" = "Drawn.java Inner.java " ] || fail "a debug class that a drawing class reaches, through another too, is due: $(due)"
again && sed -i 's|^    }$|        Hud.reset();\n    }|' $root/ClientResetEvents.java
[ "$(due)" = "ClientResetEvents.java " ] || fail "any other line in ClientResetEvents is due: $(due)"
again && sed -i 's|^    }$|        event.getDispatcher().register(Commands.literal("x").then(com.voidreclaimer.client.debug.Tool.command()));\n        Hud.reset();\n    }|' $root/ClientResetEvents.java
[ "$(due)" = "ClientResetEvents.java " ] || fail "a registration beside another line in ClientResetEvents is due: $(due)"
again && sed -i 's|^    }$|        com.voidreclaimer.client.debug.Tool.on(); Hud.reset();\n    }|' $root/ClientResetEvents.java
[ "$(due)" = "ClientResetEvents.java " ] || fail "a line that only names a debug class is due: $(due)"
again && rm $root/debug/Tool.java
[ "$(due)" = "Tool.java " ] || fail "a debug class taken away is due: $(due)"
again
client look-broken
export LOOK_EXIT=2 LOOK_REPORT=""
out=$(bash tools/ship.sh "b" "B" ../body.md 2>&1) && fail "a look check that could not run lands: $out"
grep -q "could not run" <<< "$out" || fail "a look check that could not run says so: $out"
out=$(SHIP_LOOKS=skip bash tools/ship.sh "b" "B" ../body.md 2>&1) || fail "SHIP_LOOKS=skip: $out"
grep -q "warning: SHIP_LOOKS=skip" <<< "$out" && grep -q "landed look-broken" <<< "$out" || fail "SHIP_LOOKS=skip lands with a warning: $out"
client look-nobase
out=$(LOOK_REGRESS_DIR=$dir/no-baseline bash tools/ship.sh "x" "X" ../body.md 2>&1) || fail "a machine with no baseline: $out"
grep -q "holds no look baseline" <<< "$out" && grep -q "landed look-nobase" <<< "$out" || fail "a machine with no baseline warns and lands: $out"
unset LOOK_REGRESS_DIR LOOK_RUNS LOOK_REPORT LOOK_EXIT

git checkout -q -b old origin/main
git checkout -q main && git merge -q --ff-only origin/main
sed -i 's/^ship() {$/ship() {\n    echo "the new copy ran"; exit 0/' tools/ship.sh
g commit -qam "a newer ship.sh" && git push -q origin HEAD:main
git checkout -q old
echo b > b.txt
out=$(bash tools/ship.sh "b" "B" ../body.md 2>&1) || fail "an old branch: $out"
grep -q "the new copy ran" <<< "$out" || fail "main's newer copy takes over: $out"
grep -q "landed old" <<< "$out" && fail "the old copy went on after the merge"
echo "ok ship.sh"
