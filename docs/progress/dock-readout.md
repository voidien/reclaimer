## Tests, CI & debug tools: why a dock into a parked frame is refused (2026-12-11, dock-readout)

- `/void_reclaimer link dockgate <player>` (`debug/DockGateReadout`, backlog n1120f-dock-readout, under the owner's standing yes for read-only debug tools): what the player flies, then for the frame the separation key would dock into (or else the nearest parked frame of theirs within 64 blocks) the gap and live speed against it beside `link.dockReach` and `link.dockMostSpeed`, the body's, the frame's and the whole's size, mass and core tier, and the gate's verdict. Listed in `docs/debug-commands.md`.
- The gate is `Docks.gate`, taken out of `Docks.dock` whole and in the same order (no rule changed): the dock and the readout both ask it, so the readout can never tell another rule. `Docks.whole`, `nearest`, `gap` and `speedAgainst` are public for it. Reads only: no saved data, no networking, no addon event fired.
- Tests: `DockGateReadoutTest` (the lines from plain values); GameTest `DockingGameTests.theSeparationKeyDocksIntoTheNearestFrameAndUndocks` now also reads `link dockgate` on the key's frame: refused, speeds_differ while it moves, would dock once still. The gate itself stays covered by `DockingGameTests` through `Docks.dock`.
- Seen to fail: 7 of 7 faults caught. Unit: the key's-pick phrase turned round, two decimals cut to one, the gate's verdict turned round, the shell and docked states swapped, the whole's stats read off the frame. GameTest: the key's pick never shown, the gate's verdict turned round.
- Not seen in a client: a server command with no player-visible text in the game's own screens.
- Known issues: none. The readout looks only in the player's level, so a frame in another level shows as none rather than as `frame_too_far`.
- Decisions pending:
  - n1211w-da-dock-readout-name: the command is `link dockgate <player>`, beside `link docks`, which reads the docks already made (wording; decided alone).
  - n1211w-da-dock-readout-search: with no frame the key would pick, it shows the nearest parked frame of the player's within 64 blocks, so a refused one (wrong frame, too far) is still read (debug aid; decided alone).
