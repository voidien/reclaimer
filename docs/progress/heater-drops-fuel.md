## Fix: a broken Heater drops its fuel (2026-11-12)
A known issue from the 11-01 to 11-06 archive, found again by a sort of every "Known issues" section (below): a Heater that was broken took the fuel waiting in it along. `HeaterBlock.onRemove` now drops it. The piece already burning is spent, and the power stored goes with the block, as before. A change of the Heater's own heat level is not a break and drops nothing.
- Test: `HeaterGameTests.aBrokenHeaterDropsItsFuel` (7 Carbon Flakes in, a heat change keeps them, a break drops 7). Fault check: with the drop taken out, the test fails with "a broken Heater with 7 Carbon Flakes waiting dropped 0".

## Known issues, sorted (2026-11-12)
An agent read all 61 "Known issues" sections of `PROGRESS.md` (163 bullets) and the archive's, read-only, and I checked its "fix now" items against the code. Counts: 4 to fix now (5 with the Heater, fixed here), 29 to check in a played run, 1 for the reprice, about 96 accepted limits, 33 stale (already fixed by later work). The list is on the state-of-the-mod page.
- **Still to fix, none built here** (each is in `space/hold` or waits on a call):
  - A held player can be free on its own client at login while the server still holds it (Held bodies 1.9): the client's `travel` finds no ship yet and lets go, and the later syncs go to others only.
  - A body is resumed inside a block placed on the vessel while it was away (`Holds.waitForShip` does not look).
  - A held body deeper than one tick's push in a world block is pushed twice on the server (a parked big body, 2026-11-11).
  - A helper drone's miner digs any exposed rock in its radius, a player's base included (`helper/HelperDrone.findRock`); what to spare is the owner's call.

## Ideas for the owner
- **A "resolved" mark for known issues.** 33 of 163 bullets are stale and every reader pays for them. A short slug on each (`ki-held-login`) and a line the fold understands would let a fix PR close one by grep. (The agent's idea.)
- **One played-run checklist from every "not seen in the client" bullet**, in the order of play: about 25 bullets become one session. (The agent's idea.)
- **`debug thrusters on|off`**, so client checks do not depend on the X key's timing (raised before, at the boots work).
- **`CLAUDE.md` says `PROGRESS.md` is 290 KB; it is 632 KB.** A one-line fix when a rule next changes there.

## Decisions pending (for the owner)
- **What a helper drone's miner must spare** (`n1112e-miner-spare` on the running decisions page). Today it digs any exposed rock block in its radius, so a base built of rock is dug. Left as it is. Choices: spare blocks a player placed; spare everything within some blocks of a station or machine; a box set through CC.
