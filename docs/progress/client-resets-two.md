## Six more kinds of client state on the reset point (i102, part two, 2026-11-12)

- **What:** leaving a world now also empties the relic, wreck and ore marks on the HUD, the relic beacons in the sky, the Dust Sensor's echo and hum target, and the holo projector's ship meshes. None was cleared before: the marks went stale by game time, the beacons and meshes stayed until the next world's first payload or eight newer ships.
- **How:** each registers with `client/ClientResets` from its static initializer; `/vrclient statics` lists twelve kinds once a holo projector has drawn a ship. **Seen in the client:** eleven listed in a world with no projector, all 0 but the dust meter. Not seen across two worlds (the headless client has one).
- **Left of i102** (the line in `docs/approved-ideas.md`): the Leave Shell confirm, pilot and flight input state, the boot layer, the hint card, the death screen's cards, the signal map's texture.
