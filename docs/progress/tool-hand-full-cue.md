## A tool's trigger with a full hand says "EMPTY HAND NEEDED" (2026-11-24, tool-hand-full-cue)
**Asked by:** nobody: a hint under the stretch's latitude, from the replay of 2026-11-24 (finding 12). Its row on the Running page is `n1124d-tool-hand-full-cue`.

**Why:** a tool works only from an empty hand. In the replay the Matter Harvester was held on rock for 10 s and nothing came: the hotbar slot chosen as "the empty hand" held a Sensor Dome, which the Drone's old parts had filled. Only the tool line's dimmed name said so.

**Changed:**
- `client/hud/ToolReach.handFull(miningTrigger, handFree)` and `ModuleHudLayer`: while the attack key is held with an item in the main hand and no screen open, the tool line reads "EMPTY HAND NEEDED" in the amber of "OUT OF REACH". Lang `hud.void_reclaimer.tool.hand_full`. Not on the use key, which uses the held item.
- `docs/design/ui.md` says it.

**Defaults taken alone (on the Running page, `n1124d-tool-hand-full-cue`):** the words, and the attack key only.

**Tests:** `ToolReachTest.theMiningTriggerWithAFullHandSaysSo`.

**Fault checks:** 1 of 1 caught. What the tests said with the faults in: ToolReachTest.theMiningTriggerWithAFullHandSaysSo(): trigger held, hand free: the tool works ==> expected: <false> but was: <true> 

**Client look:** owed; it is done on `main` after the merge, with the other replay fixes, and written in a later note.

**Known issues:** one new line, riding here as docs (finding 13 of the same replay, not this change): a Mech was once wedged in the pit it had mined on a rock, the client and the server disagreeing about what was under it; a reload ended it and it did not come back in six tries (`docs/known-issues.md`, held bodies; row `n1124d-mech-wedged-on-rock`).
