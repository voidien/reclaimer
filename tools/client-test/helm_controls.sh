#!/usr/bin/env bash
# The "Helm controls" check (i120): a ship, the player seated at its Helm with an item in the main hand, then Q and E pressed. At the Helm
# Q and E roll the vessel, so Q must not drop the item and each key must turn into a roll command the Helm hears. Needs the test client
# running in a world (`tools/client-test/quick.sh start`); it leaves it running, seated, and writes build/client-shots/helm-controls.png.
#
#   tools/client-test/helm_controls.sh      prints one "ok" or "FAIL" line per check and exits 1 if any failed
#
# The Helm's trace (`debug helm`) is read while each key is still held: its "Wanted turn" roll is -1 for Q and +1 for E. Read after the key comes
# up it would say the opposite on a ship whose RCS lock is on, because the lock is already braking the spin the other way.
set -u
cd "$(dirname "$0")/../.."
Q=tools/client-test/quick.sh
failed=0

check() { # NAME, then the text it should hold, the text it was given
    if grep -Eq -- "$2" <<<"$3"; then echo "ok   $1"; else echo "FAIL $1: wanted /$2/, got: $(tr '\n' ' ' <<<"$3")"; failed=1; fi
}

built=$($Q cmd "/void_reclaimer scene ship" 2>&1)
check "the ship scene is built" "Built test scene ship" "$built"
sleep 3
$Q cmd "/clear @s minecraft:stick" >/dev/null 2>&1
$Q cmd "/give @s minecraft:stick" >/dev/null 2>&1
check "the player sits at the Helm" "is at a Helm" "$($Q cmd "/void_reclaimer debug sit" 2>&1)"
sleep 2

# A key is held for 3 s in the background while the trace is read in the middle of it, so what is read is what the key asks for. Either line
# will do: with the RCS lock off the Helm's "Wanted turn" roll is -1.00 or 1.00 for as long as the key is held; with the lock on the spin reaches its
# cap (90 degrees a second) within a second, and from then on the lock asks for no more, so "Wanted turn" reads 0.00 and "Real spin" shows the roll.
held() { # KEY, NAME, the text the trace should hold
    $Q key "$1" 3 >/dev/null 2>&1 &
    local pid=$!
    sleep 1.5
    local trace
    trace=$($Q cmd "/void_reclaimer debug helm" 2>&1)
    wait "$pid"
    check "$2" "$3" "$trace"
}
held q "Q asks the Helm to roll one way" "Wanted turn now.*roll -1\\.00|Real spin now.*roll -[1-9]"
sleep 2
held e "E asks the Helm to roll the other way" "Wanted turn now.*roll 1\\.00|Real spin now.*roll [1-9]"

check "the stick is still in the inventory" "Found 1 matching" "$($Q cmd "/clear @s minecraft:stick 0" 2>&1)"
check "no item was dropped" "Test failed" "$($Q cmd "/execute if entity @e[type=item]" 2>&1)"
$Q shot helm-controls >/dev/null 2>&1
exit $failed
