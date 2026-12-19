area: Black holes
status: open
checked: 2026-12-19

A guest standing on a deck with no gravity field, still tracked by Sable (about 23 blocks, `ship/motion/CLAUDE.md`), gets their logout place from the server's stale copy (`RejoinPlace.at`), not the client's last report: `CrewAway.placeAtLogout` (about line 477) uses the report only when `vesselOf(player)` names another vessel. Since rejoin-disarm the catch-up (`ShipCatchUp.java` about 555) carries them to that place, about 8 blocks behind the deck in the logout's quiet half second: the drift-off-and-fall case again, less far. Fix: use the hover reading's place whenever `byLastReport` holds for that vessel and the guest is neither seated nor held (review of rejoin-disarm, 2026-12-19). (`rejoin-standing-guest-stale-place`, 2026-12-19)
