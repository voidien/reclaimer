## i036: a Holo Projector's readout pinned to one block (2026-11-13)
- A projector can be pinned to one block by its offset: CC `pin(x, y, z)`, `unpin()`, `getPin()`, and `/void_reclaimer holo <pos> pin <dx> <dy> <dz>` / `unpin`. Another block within `holo.sourceRange` (8); the projector itself or a block further off is refused (`false, "out_of_reach"`).
- Pinned, the machine kinds (`helm`, `thruster`, `siphon`, `electrolyzer`, `spinner`, `launch_complex`, `spire`, `backup_core`) read that block only and show nothing while it is not one they read, never the nearest instead; `device` reads the pinned block, any side, in place of the projector's neighbours. `clock`, `dyson`, `cloud`, `player` and an addon's kinds read as before.
- The offset is saved with the projector (`pin`, an int array of three; an old save has none) and sent with it, kept through every change of readout until `unpin()`, so it holds on a ship. A pin left past a lowered range reads nothing.
- Goggles and Jade: "Reads the block at x, y, z from it" under the readout's name.
- Code: `HoloProjectorBlockEntity.pinTo`, `unpin`, `pin`, `pinnable`, `readoutLines`; `ReadoutKinds.lines(kind, level, pos, pinned)` sets the pin only while one readout composes, so the `HoloReadout` API is unchanged; `HoloModes.READOUT` asks our own projector for its pinned lines; `HoloGoggles.lines` takes the pin; `compat/cc/HoloPeripheral`; `command/HoloCommand`.
- Tests: `HoloGameTests.aPinnedReadoutReadsOnlyItsBlockAndKeepsThePin` (refusals, the pinned core read at once, save and load, nothing once its block is gone, the pin kept through a change to `device`, which reads the pinned block, then back to the nearest), `HoloGogglesTest.aPinnedReadoutSaysWhichBlockItReads`.
- Docs: `docs/CC_PERIPHERALS.md`, `docs/debug-commands.md`, `docs/design/plans.md` (Readouts), `docs/design/extension-points.md` (`holo_readout`). `docs/approved-ideas.md`: i036 keeps only the globes' art; the stale i161 line goes, since one label placer for every marker layer was built on 2026-11-11 (1b11437e, `HudKeepOut.label`).
- Saves: a new optional field on the projector, so the full CI is due after this lands.

## Decisions pending (for the owner)
- **How a player pins without a computer.** Default taken: only CC (and the debug command). An in-world way (say, sneak-use with a wrench on the projector, then on the block) needs a gesture of its own. Running page row `n1113k-i036-pin-cc-only`.
- **A pinned block that is gone shows nothing** rather than falling back to the nearest, so a readout never quietly switches machines. Same row.
