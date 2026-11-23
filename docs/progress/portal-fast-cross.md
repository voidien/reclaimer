## A body flying at the Atmospheric Portal goes through it (2026-11-23, portal-fast-cross)
**Found by:** the playtest's eighth leg (`playtest-earthfall`). A Mech flown at a lit 3 x 3 portal, W held for 4 seconds from 8 blocks back, passed the pane and coasted 38 blocks beyond it, still in deep space, with no message. A half-second tap from close by crossed.

**Why:** the portal waited `AtmosphericPortalBlock.TRAVEL_TICKS` (5) before sending a body, and vanilla counts those as ticks in a row inside the pane's block: six in all. The pane's block is 1 deep and a Mech's box 0.72, so a Mech faster than 5.7 blocks a second was out again before the count ended. Anything flown at the portal is faster than that; only a body that drifted or was stood in the pane ever crossed, which is what the tests did.

**Changed:** `TRAVEL_TICKS` is 0: the first tick a body is found in a pane sends it. Nothing else: the "No Landing Module" line is still sent from the pane as before, and a Ship or Titan is still told to stay in orbit.

**Default taken alone:** no wait at all, where 1 or 2 ticks would also have let a Mech through. A wait only gives a body a chance to back out of a portal it touched, and a body in zero-g cannot stop in a tick anyway. It is on the Running page in the row `n1123m-portal-fly-through`.

**Known issue removed:** the line "A body flown at a lit Atmospheric Portal passes through the sheet" (playtest-earthfall) is deleted from `docs/known-issues.md`.

**Tests:** `PortalGameTests.aBodyOneTickInThePaneStillTravels` puts a survival player in a lit pane for one tick and never again, and it must be in Ruined Earth within 20 ticks. It has a batch of its own (`portal_one_tick`): a trip sets the level's one way back, which `aPlayerTravelsToTheReturnGateAndBack` reads.

Faults caught: 1 of 1, after a green baseline. With the wait put back to 5 the new test failed, "timed out waiting for the trip after one tick in the pane: player in void_reclaimer:deep_space". The test's first version was not caught: a test player left standing in the pane is found there again by each of its own ticks, so it now moves the player three blocks on after its one tick. The seven portal tests pass.

Client look, with a trace on the server (temporary log lines in the pane, not in this PR): with the wait at 5 and W held 2.2 seconds from 8.5 blocks back, the server found the Mech in the pane on four ticks in a row, 0.6 blocks apart (12 blocks a second), asked the wait each time and never asked for a destination: the Mech came out of the far side. With the wait at 0 the same flight asked for the destination on the first tick and the Mech was over Ruined Earth; so were two more (the second with W held 3.5 seconds from 14.5 blocks back), each caught with Space on arrival. Three of three.

**One run not explained:** an earlier look at 17:14, 12 seconds after the world had loaded, flew the same line with the wait at 0 and went through the sheet. It had no trace on. The three traced flights after it all crossed, and the playtest's note (`playtest-earthfall`, folded) was written between the two looks and says the fix did not hold: this note corrects it.

**Known issues:** a body that crosses the whole pane between two ticks (a Mech above 34 blocks a second) still misses it; in `docs/known-issues.md`.

## Ideas for the owner
- (n1123m-portal-swept) **Catch a body that crosses the pane between two ticks.** The pane is found once a tick, so a body fast enough is on one side at one tick and the other at the next. A check of the line a player flew in the last tick against the level's lit panes (the list exists, `PortalPanes`) would catch any speed. Not built: it is new travel logic, and whether any body reaches 34 blocks a second on its own thrust is not measured.
