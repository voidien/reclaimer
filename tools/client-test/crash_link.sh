#!/usr/bin/env bash
# A repeatable singleplayer crash test (i029): link to a shell, kill the game with nothing saved (`quick.sh crash`, kill -9), start it
# again on the same world, and check the player wakes in the same shell. Singleplayer loads its player from level.dat, which no GameTest
# can reach, so this is the check that a link move writes level.dat (docs/design/plans.md, "Remote control").
#
#   tools/client-test/crash_link.sh [body]   body is one of `link spawn`'s: drone, mech (the default), ship, shuttle, titan
#
# Each run starts a new world, vrcrash, from vrtest's settings (fresh_world.py, creative), so nothing an earlier check left can change it,
# and stops the game at the end. Run it inside tools/heavy.sh: a client beside a verify runs the machine out of memory.
# Exit status: 0 the link held, 1 it did not, 2 a step failed before the crash could be judged.
set -u
cd "$(dirname "$0")/../.."
ROOT=$PWD
Q=tools/client-test/quick.sh
WORLD=vrcrash
body=${1:-mech}

# vrtest is copied in from another checkout when this one has none, as quick.sh start does.
if [ ! -d run/saves/vrtest ]; then
    while IFS= read -r from; do
        if [ "$from" != "$ROOT" ] && [ -d "$from/run/saves/vrtest" ]; then
            mkdir -p run/saves && cp -r "$from/run/saves/vrtest" run/saves/ && rm -f run/saves/vrtest/session.lock
            [ -e run/options.txt ] || cp "$from/run/options.txt" run/options.txt 2>/dev/null
            break
        fi
    done < <(git worktree list --porcelain | sed -n 's/^worktree //p')
fi
[ -d run/saves/vrtest ] || { echo "no checkout has the world vrtest: a first run needs tools/client-test/bootstrap_world.sh" >&2; exit 2; }

$Q stop
rm -rf "run/saves/$WORLD"
python3 -I tools/client-test/fresh_world.py "$WORLD" --creative >/dev/null || exit 2
$Q start "$WORLD" || exit 2
$Q safe >/dev/null || { $Q stop; exit 2; }

# The shell id in a `link status` line, "In shell <id>, link <epoch>; ...", or nothing when the player is home.
shell_of() { sed -n 's/.*In shell \([^,]*\),.*/\1/p' <<<"$1" | head -1; }

$Q cmd "/void_reclaimer link spawn $body"
# A save puts the player, still home, into level.dat, as in any world played a while. Without it a new world's level.dat holds no player,
# the game reads the player file instead, and the test would pass with the fix taken out. `save-all` is a dedicated server's command:
# singleplayer saves everything as the game pauses, so Escape opens the pause menu, the log says it saved, and Escape closes it. A client
# busy with the new shell took 8 s to pause once, so it settles first and the wait is long; a second Escape only if the first never paused.
sleep 2
mark=$(stat -c %s build/client-test.log)
saved=
for _ in 1 2; do
    $Q key Escape
    for _ in $(seq 1 80); do
        tail -c +"$((mark + 1))" build/client-test.log | grep -aq 'Saving and pausing game' && { saved=1; break 2; }
        sleep 0.25
    done
done
[ -n "$saved" ] || { echo "pausing did not save the game, so a crash could not be judged" >&2; $Q stop; exit 2; }
$Q key Escape
sleep 1
$Q cmd "/void_reclaimer link force @s @e[type=void_reclaimer:body_host,sort=nearest,limit=1]"
# A link is a request answered on a later tick, and its move then writes level.dat: give both a moment.
sleep 3
before=$($Q cmd "/void_reclaimer link status @s")
echo "before the crash: $before"
[ -n "$(shell_of "$before")" ] || { echo "not linked before the crash, so there is nothing to judge" >&2; $Q stop; exit 2; }

$Q crash || exit 2
$Q start "$WORLD" || exit 2
# The link is put back as the player loads; a moment for it to settle before asking.
sleep 2
after=$($Q cmd "/void_reclaimer link status @s")
echo "after the crash: $after"
$Q stop

if [ "$(shell_of "$after")" = "$(shell_of "$before")" ]; then
    echo "PASS: the player woke in shell $(shell_of "$before") after kill -9"
    exit 0
fi
echo "FAIL: linked to $(shell_of "$before") before the crash; after it: ${after:-nothing said}" >&2
exit 1
