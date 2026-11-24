## A held body that cannot move is told how to get away (2026-11-24, held-says-so)
**Asked by:** the owner, Running page row `n1124d-mech-wedged-on-rock` (answered 2026-11-24: "Also build: when a held body has not moved for a few seconds while its keys are pressed, a line "Held by the rock: Space lets go"").

**Why:** in the replay a Mech wedged in a slot of an asteroid stood still under W, A, S and D, and nothing on screen said why or what would free it. The wedge has its own fix (`held-jam-stands`); this line is for whatever else pins a body.

**Changed (client only):** `client/hold/HeldStuck` watches the held player's feet in its frame each client tick. Still within 0.05 of a block for three seconds with a movement key pressed and the jump key not: an action bar line, put up again every two seconds while it goes on. `docs/design/ui.md` says so.

**Defaults taken alone:**
- In a ship's frame the line reads "Held by the vessel: Space lets go"; the owner's words name the rock only. The other way was no line aboard a ship.
- The key named is the jump key as bound, not the word "Space".
- A body walked into a wall for three seconds gets the line too: it has not moved and its keys are pressed, as the answer says. The other way was to show it only to a body not standing, which would miss a pin that reads as standing.

**Tests:** `HeldStuckTest` (told at three seconds and not before; again within the action bar's 60 ticks; no keys, no line; not held, not watched; letting the keys go starts again; a walking body is never told; a trembling body still is).

**Fault checks:** 4 of 4 caught. The keys not asked: "a body standing with no key pressed is not stuck". The line five ticks late: "at three seconds". Any move at all starting the watch again: "a thousandth of a block each way is not a move". A move not starting it again: `aWalkingBodyIsNeverTold` said "tick 60".

**No reviewer:** client only, a line of text; nothing is sent or saved.

**Client look:** in the replay world, on a build without the wedge's fix, the Mech set over the pinned place came down into it; after W held for five seconds the action bar read "Held by the rock: Space lets go" in grey over the hotbar, clear of the DOWN box. Flying free with D held for four seconds, no line.

**Known issues:** none new.

- Closes: none
