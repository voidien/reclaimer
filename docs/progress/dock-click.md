## Modular body PR 3b: a right-click on a parked frame docks into it (2026-11-20)

Build order step 8, the modular body (the Modular Body page, rows `n1119k-body-*`: "Y near your own parked frame ... and a right-click docks"). PR 3's second step, after the key (3a).

- `BodyHost.usedByHand`: a parked shell whose chassis takes the body the player flies (`Chassis.takes`) wants the right-click, as a wreck to salvage and a shell to scrap with sneak held already do, so an empty hand with a tool active reaches it rather than firing the tool. `BodyHost.interact` docks into it (`Docks.dock`, every rule of PR 2b, whose frame it is among them: the client does not know a shell's owner) and tells the player what happened, as the key does (`Docks.say`, shared with `SeparateBodyPayload`).
- A tool that works on a body keeps the click: while the active tool is in the new item tag `#void_reclaimer:shell_tools` (the Repair Arm), a right-click on a parked frame mends it as before. Sneak-use still scraps.
- Tests: `DockingGameTests.aRightClickOnAParkedFrameDocksIntoIt` (a Drone frame does not take a Drone's click, a Mech does, the Repair Arm made active keeps it, and the click docks into the Mech). `CargoCrateGameTests.aCrateAndAWreckGetAHand` still holds: a shell of the player's own body does not take the click.
- Seen to fail: 4 of 4 faults caught (`tools/fault.py`): the `#void_reclaimer:shell_tools` check gone, the frame never wanting the click, the click's dock gone, and the Repair Arm out of the tag's generated JSON.
- Not seen in a client: the action bar and chat lines; a client check of the whole dock (key, click, lines, boot line) comes once PR 3c's boot line lands, in this stretch.
- Docs: `docs/design/extension-points.md` (`#void_reclaimer:shell_tools`), `docs/design/body.md` (the plan: PR 3b built).

## Decisions pending (for the owner)
- (n1120h-dock-click-tools) **A right-click on a frame with a tool active.** An empty hand with a tool active fires the tool; a frame that takes the body now wants the click instead, except while the active tool works on bodies (`#void_reclaimer:shell_tools`: the Repair Arm, which mends your shells). My default: the frame takes the click (a drill or a Nanite Swarm does nothing to a shell), the Repair Arm keeps it, and Y docks whatever is active. The other way: a right-click docks only with no tool active. On the Running page.
