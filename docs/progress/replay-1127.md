## replay-1127: a part line fed by a belt in `vrfirst6`: flakes in, High-Purity Graphite out, no hand between (2026-11-27)

The owner's pick on row `n1126h-payload-costs-an-hour` (a payload's eight parts cost about 70 minutes of hand work each): one part line fed by belts, timed. Docs only; the log is `run/p19-notes.md` of the replay's worktree, the clip `belt-line-flakes-in.mp4`.

- **The line:** the crusher's controller (facing down) drops Fine Carbon Powder straight onto a Mechanical Belt under it; the belt runs four blocks east and its last segment lies under a Mechanical Press; High-Purity Graphite comes off the belt's end. The crusher's wheels take all 256 SU of one Solar Tracker, so the belt and press have a tracker of their own (128 of 256 SU used).
- **The time:** nine Carbon Flakes thrown into the wheels as one stack: powder on the belt after 15 s, the first graphite off the end at 25 s, then one every 6 to 7 s, the ninth at 79 s. By hand at the single-machine rig the same nine took two trips and about ten clicks.
- **What it cost to build:** 12 andesite (26 minutes of mining in the hollow rock, the slow part), 12 nuggets, 6 ingots, 6 kelp, an Oak Log, and for the two trackers 20 Metallic and 40 Silicate dust; 11 placements by hand in about 6 minutes, with four frame rocks to give the belt's shafts and the press a north face to stand on (a shaft takes the axis of the face clicked).
- **Where the graphite goes:** with nothing at the belt's end it drifts up and east and hangs as one stack 7 blocks east of the end and 7 above it. **A chest at the end catches nothing** (finding 78, a second run of twelve flakes, the last graphite off at about 100 s): a belt gives to a funnel, a depot or another belt, never to a chest, and all twelve went over it to the same hanging place. A funnel between belt and chest is the piece; its two Andesite Alloy cost 25 more minutes at the andesite rock.
- **The funnel stood the wrong way round** (finding 80, fixed in `sneak-use-sneaks`, `5e3fef270`): Shift-clicked onto the chest's face by a flying body it was in its taking-out mode. With the fix in, the same click gave the putting-in mode in the live save.
- **A funnel in the cell past the belt's end takes nothing and jams the belt** (finding 81; Create's rule): it must stand over the belt's last block with its mouth back along the belt, as our payload-line scene says. The Press stood over my last block, so the belt was lengthened by one (a plain click with a second Mechanical Belt on its end), the chest set one block up and the funnel over the new last block.
- **Lengthening a belt stopped it** (finding 82; Create's own): the end shaft moves to the new end, so the Cogwheel on the old end's shaft turned nothing, with no word. A Shaft clicked into the old end block started it again.
- **The chest fills, hands free** (clip `belt-line-into-chest.mp4`): twelve flakes thrown into the wheels, graphite into the chest from about 40 s, the twelfth at about 116 s; 24 in the chest after two batches, none loose. The catch cost 2 Oak Logs, 7 andesite (25 minutes), 4 nuggets, kelp and about an hour with three wrong tries; a player who had read the payload-line scene would have skipped two of them.

Findings, with what became of each:

- **Finding 69 again, and explained** (fixed, `no-storm-in-space`): flying to the hanging graphite, W crawled east. It is the storm of the required addon Create: Advanced Electricity pushing the player along its wind in deep space.
- **Finding 77, not a fault** (`cog-beside-belt-test`, test only): a flying body's Shift-click with a Create Cogwheel in hand set nothing against a belt's side, where a rock was set. The cell stood right under the crusher rig's Large Cogwheel, and Create refuses a small cog beside a large one of the same axis, with no word. One cell along, the same click sets the cog. A plain click with cogs in hand lays the whole stack on the belt, as hand feeding means it to; an empty-hand click takes them back.
- The Solar Tracker's Fabricator row made nothing on my first two clicks, with no word (the row read "you have 6" ingots); the same click a minute later worked. Not understood and not seen again: not followed up.
- E opens no inventory in a flying body's build: the pack is the Replicator's Inventory tab (R). Known and meant (Q and E roll); noted because it cost a minute.
- The Mech stopped four blocks short flying over my own frame rocks at their height, with no word; it was the storm's first minute, not the rocks.
- **Finding 79, withdrawn:** on the andesite rock "Space lets go" seemed not to let my Mech go. Checked in a copy of the save on the same spot and hold: Space for 0.6 s and longer lets go every time. My presses had most likely gone into an open chat line left by a script I had stopped. One earlier case inside the rock's hollow (11-27 00:40, Space alone for 4 s) is not explained and was not repeated.
- A Fabricator row counts the pack only ("you have 1") while eight planks lay in its own output slots; the click on the Chest row then made nothing and said nothing.

## Ideas for the owner

- **`n1127a-debug-outside-push`:** `debug flight` and the photo facts would have named finding 69 in a minute with one more line: the speed a flying body gained in the last tick outside our own flight step (another mod's push, a mixin, a packet). Recommended: build it (small, debug only).
- **`n1127a-client-probe-tool`:** the read-only Java agent that found the storm (attach to the running test client, read fields, sample the render thread's stack when a value changes) as a tool under `tools/client-test/`, for the next fault that only a live client shows. Recommended: build it (tools only).

## Decisions pending (for the owner)

- **`n1127a-belt-end-catch`:** what a part line's end should be in the first hours. Default taken: nothing built; the graphite hangs in space and is flown through. Options: a Codex or Ponder line that shows a chest or funnel at a belt's end; or leave it to the player.
