## Salvage: a heavy part says why it won't give, as soon as you start on it (2026-12-12, heavy-part-says-why)
Found in the stretch's batch client look (look-batch-1212b): a Drone holding its Mechanical Drill to an Engine Assembly made no headway and said nothing, so the block looked broken. The refusal line ("Too heavy to break: it takes a Heavy Salvage Tool.") only showed for a break that got through anyway (another mod's).
- `salvage/HeavySalvage`: on `PlayerInteractEvent.LeftClickBlock` with the `START` action, server side, a player who may not break the block (`mayBreak`: a heavy part, not creative, no tool that cuts heavy parts) hears the same gray action-bar line at once. Creative and a player with the Heavy Salvage Tool hear nothing. No gameplay change: the break speed and the refused break are as they were.
- Docs: `docs/design/replicator-and-tools.md` (the Heavy Salvage Tool's paragraph).
- Tests: `HeavySalvageGameTests.startingOnAHeavyPartWithoutTheToolSaysWhy` (a Mech with the Salvage Tool starts on the test pack's heavy block through the server's own `handleBlockBreakAction`: one action-bar line, the needs-cutter key, the block still there; with the Heavy Salvage Tool, no line).
- Seen to fail: `tools/fault.py`, 2 of 2 caught: the START check taken out ("said [] in the action bar"), and the `mayBreak` check taken out ("starting on it with the Heavy Salvage Tool said [...needs_cutter]"). `HeavySalvageGameTests` passes whole (3 tests).
- Client look: in a client with this branch (look-batch-1212b, worktree w98), a survival Drone holding its Mechanical Drill to an Engine Assembly: "Too heavy to break: it takes a Heavy Salvage Tool." in gray in the action bar at once, under a hint panel and clear of it. Shot: ~/Projects/reclaimer-audit/solo-1212b/looks/heavy-part-says-why.png.
- Known issues: none.
- Ref: `heavy-salvage-tool`, row n1212b-da-heavy-part-says-why.

## Decisions pending (for the owner)
- (n1212b-da-heavy-part-says-why) A heavy part says "Too heavy to break: it takes a Heavy Salvage Tool." in the action bar as soon as a player without the tool starts on it, not only on a break that gets through; a hint, decided alone: with no word a drill's failure looked like a bug.
