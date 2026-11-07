## Docking mode's range is a setting (2026-11-07)
- The owner's answer of 2026-11-07 on the decisions page (since-dock-rules, "Range as a setting"): the 64 blocks from the hull within which a Helm shows the way in to a free Docking Clamp is now config `ship.dockingRange` (64 by default, 1 to 512), not the constant `DockingApproach.RANGE`.
- It sets both where the Helm picks a clamp (`DockingApproach.nearestClamp`, now given the range) and where it stops showing one, so the HUD's docking mode and CC's `getApproach()` follow it together.
- Test: `aHelmShowsTheWayInToAClamp` now also sets the range to 1, with the clamp's face a block and a half away, and checks the approach is gone; it puts the range back before asserting.

## Decisions pending (for the owner)
Made by the T14 on `reclaimer`'s brief, 2026-11-07:
- **Where it lives:** the common config's `ship` section beside `helmSpeedCap`, so it is in the mod's config screen and a server's file, not a per-player client option: the approach is worked out on the server.
- **Its bounds:** 1 to 512 blocks. The search walks only loaded clamps, so a larger range costs little, but past about 512 the clamp is usually in an unloaded chunk anyway.
