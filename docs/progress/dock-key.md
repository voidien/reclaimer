## Modular body PR 3a: the separation key docks and undocks (2026-11-20)

Build order step 8, the modular body (the Modular Body page, rows `n1119k-body-*`: "Y near your own parked frame docks; Y undocks, innermost body first"). PR 3's first step: the key, on the server. The right-click, the HUD's boot line and the Assembly view's marker follow, one per PR.

- `link/Docks.byKey(player)`: a main body with a body docked in it undocks; one near a parked frame of its own whose chassis takes it (`Chassis.takes`) docks into the nearest, box to box within `link.dockReach` (`Docks.nearest`); otherwise nothing, and the key comes apart or joins a half as before (`Links.separate`). A player flying a shell has nothing to dock. A frame in reach that says no says why ("Can't: match the frame's speed to dock.").
- `network/SeparateBodyPayload.apply` asks `Docks.byKey` first and tells the player on the action bar: "Docked. My core runs the frame.", "Undocked. The frame stays parked here.", or "Can't: " and the reason (`Links.Result.text`). The debug command `body separate <player>` goes through it too (`docs/debug-commands.md`).
- Tests: `DockingGameTests.theSeparationKeyDocksIntoTheNearestFrameAndUndocks` (no frame near, one 12 blocks off and a Drone frame leave the key as it was; of two Mechs it docks into the nearer, says no while that one moves at 10 blocks a second, and undocks). `TitanSplitGameTests` still pass (9 of 9), which press the key on a Titan.
- Seen to fail: 3 of 3 faults caught (`tools/fault.py`): the key not undocking, the farther frame taken, and a frame that does not take the body taken.
- Not seen in a client: the action bar and chat lines; a client check of the whole dock (key, click, lines, boot line) comes once PR 3c's boot line lands, in this stretch.
- Docs: `docs/design/body.md` (the plan: PR 3a built), `docs/debug-commands.md`.
