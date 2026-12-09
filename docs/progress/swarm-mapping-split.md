## Machines: a share of the swarm maps instead of beaming light (2026-12-08, swarm-mapping-split)

- The owner's answers of 2026-12-06 (rows n1206d-swarm-watch, n1206f-swarm-split-where): one split for the whole swarm, the share of the live satellites that map signals instead of beaming light. `DysonSphereData` keeps it, saved as `mapping_share` (0 to 1; a save from before it loads at 0, all light) and synced to clients; `mappingSatellites()` is the live count times the share, rounded down, and `lightSatellites()` the rest.
- What reads it: a Swarm Dish shares the light satellites' power, and a Solar Core's part of the bonus past 51 counts the light satellites (`lightBonus()`); the reach past 51 keeps every live satellite. Mapping itself comes next (swarm-mapping-marks); Earth's mirrored light will read the light satellites too (swarm-earth-light).
- Set at any Swarm Dish's computer: `setMappingShare(share)`, `getMappingShare()`, `getSatellites()` (`docs/CC_PERIPHERALS.md`), through `Dyson.setMappingShare`. The dish's screen and its Control Panel setting, both in the owner's answer, are left for their own PRs.
- Tests: `SwarmSplitTest` (unit: light and mapping are every live one; the share clamps; every change to the sphere keeps it; the save, a client's copy and an old save; the Solar Core's bonus by light, the reach by all); `SwarmDishGameTests.halfTheSwarmMappingHalvesADish` (51 at tier 2 with half mapping: one dish takes 78 FE a tick); the restart pair `aDysonTierReachedOutlivesARestart` now also sets a quarter and finds it after the restart (one pair, as the restart batch runs every main pair on one server).
- Seen to fail (`tools/fault.py`): unit, 6 of 6 (the mapping count rounding up; a truss change dropping the share; a client's copy dropping it; the share not clamped; the Solar Core's bonus by every live satellite; a launch dropping the share); GameTest, 1 of 1 (the dish reading every live satellite); restart, 1 of 1 (the save leaving the share out).
- Not seen in a client: no new text a player reads.
- Old wording: none.
- Known issues: none.

## Decisions pending (for the owner)

- (n1208j-swarm-split-reach, OPEN) Whether mapping satellites still add to the reach past 51. Default taken: yes, the reach counts every live satellite and only the Solar Core's part counts the light ones (the plan named the dish, the Solar Core and Earth's light). Other options: the reach counts the light satellites only; or the reach counts the mapping ones only.
- (n1208j-swarm-split-lua, OPEN) The CC names and rules: `getMappingShare`, `setMappingShare(share)` (0 to 1, anything else an error, any computer at any dish may set it) and `getSatellites()`. Default taken as listed. Other options: the setter clamps instead of erroring; or the setter takes a percentage, 0 to 100.
- (n1208j-da-swarm-split-round) The mapping count rounds down, so the light count never loses a satellite to rounding. Implementation; decided alone.
- (n1208j-da-swarm-split-restart) The split's restart check rides on the tier-reached pair, not a pair of its own: two pairs setting the world-wide sphere would undo each other in the restart batch. Test; decided alone.
