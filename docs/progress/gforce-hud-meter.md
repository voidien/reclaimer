## 2026-11-13: G-force, step 4b: the meter on the HUD (`GForceHudLine`)
The second of the HUD's PRs (step 4 of the G-force plan in `PROGRESS.md`): from 5 g the HUD draws what the server told in step 4a. Client only; nothing hurts yet. The next PR adds amber and red, the screen's edge and the sound near a limit.
- `client/hud/GForceHudLine`, in the stack right of the hotbar over the gravity felt: "G-FORCE 7.4 g" (short "G 7.4 g", lang `hud.void_reclaimer.g_force` and `.short`), cyan, the reading to a tenth, and under it a 2 px bar (48 px at most) of the held load against the held limit, full at the limit. 13 px tall.
- `client/hud/GForceShown` (pure, `GForceShownTest`, 7 tests): it shows while the reading or the load is 5 g or more; a reading stays up 2 s after its peak, so a crash's one-tick spike can be read; a higher one takes over and holds afresh; nonsense (NaN, infinity, below 0) reads 0.
- `ClientGForceState.takeHighest` (`ClientGForceStateTest`, 3 tests): the highest reading told since the meter's last client tick, so a spike followed at once by a quieter word is not lost.
- `/vrphoto gforce <reading> <load>` makes up a state for a HUD shot (`docs/debug-commands.md`); `/vrclient statics` lists "g-force meter".
- At a Helm the meter takes the dim Leave Seat line's place while it shows (`PilotHudLayer.pieces`): the pilot's stack at its tallest already fills GUI 320 x 240 under a boss bar, and even a 10 px row more ran into the top centre (`HudSlotsTest`). The meter is 13 px, the Leave Seat line 20 at its tallest.
- `HudSlotsTest`: the stack right of the hotbar at its tallest now has the meter, and also the gravity row and the orbit line it lacked; `theGForceMeterFitsTheLeaveSeatLinesPlace`. `HudShortFormsTest`: "G 999.9 g" fits 62 px at GUI 320.
- Fault checks (`tools/fault.py`), 8 of 8 caught: the load alone not showing the meter, no hold, a hold that never ends, the bar over full, a spike lost between two ticks, the highest never forgotten, a meter taller than the Leave Seat line, a short form too wide.
- Docs: `docs/design/ui.md` ("G-force meter"), `docs/design/plans.md` (the G-force "Built so far" line).

### In-game checklist
- `/vrphoto gforce 7.4 6.2`: "G-FORCE 7.4 g" over the stack, the bar about three fifths full; at GUI 320 wide, "G 7.4 g".
- `/vrphoto gforce 4 4`: nothing. `/vrphoto gforce 0 0` clears it.
- Ram a rock at speed: the meter shows the crash's reading for 2 s, then goes.
- F1 hides it; `hud.hiddenLayers` with `right_of_hotbar` hides it with the stack.

## Decisions pending (for the owner)
- **The G-force meter's form.** The owner's answer was "a meter above 5 g". I made it one line and a bar in the stack right of the hotbar, over the gravity felt: the reading held 2 s after a peak, the bar the held load against the held limit, cyan until the next PR colours it near a limit. Default: as built. At a Helm it takes the Leave Seat line's place while it shows, since the smallest screen has no room for both. Change: a dial, another place, a longer or shorter hold, the bar against the instant limit too, or a pilot's row dropped instead of Leave Seat.

## Known issues
- At a Helm in a gravity field, the "GRAV" row is not in `HudSlotsTest`'s piloting stack, and at GUI 320 x 240 under a boss bar, with every top-centre line showing, it would run into them (found here, older than this PR; the mod shows no boss bars itself).

## Ideas for the owner
- **Ships that cross clash on the merge counter.** Every ship that overlaps another fails at `land.sh` on the HANDOFF.md merge-counter line, since both sides bump it; the T14 lost three ~10-minute ships that way on 2026-11-13. Keeping the counter in a file git can merge on its own, or working it out from `git log`, would stop it (the T14's idea).
- **A failed ship leaves its own commits on the branch.** After `tools/ship.sh` fails, "Fold the progress notes" and "HANDOFF: the merge counter" stay on the branch, and an `--amend` then lands on the wrong commit. `ship.sh` could reset them away on failure, or say so in its last line.
