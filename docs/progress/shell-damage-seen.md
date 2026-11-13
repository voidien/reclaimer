## Shell damage and the stuck-body move seen in a running game; the full CI's one WARN is a test's own case (i028; 2026-11-12)
- **Seen for the first time in a running game** (the headless test client on main 5ce9a90d, a real player in survival with 12 health; natural regeneration off for the second check):
  - `/damage @s 6` with `minecraft:mob_attack`, `minecraft:drown`, `minecraft:in_wall` and `minecraft:player_attack` each answered "Target is invulnerable to the given damage type", and Health stayed 12.0. `minecraft:magic`, which is not in `#void_reclaimer:harmless_to_bodies`, answered "Applied 6.0 damage" and Health went to 6.0. So the tag's kinds are refused in a real client and the rest still hurts, as the tests say.
  - A body standing in two stone blocks (`/execute at @s run fill ~ ~ ~ ~ ~1 ~ minecraft:stone`, "Successfully filled 2 block(s)") was moved out within 4 s, 1.18 blocks to the free side (z 19999.02 to 19997.84), and its Health read 12.0 before, 4 s after and 9 s after: no suffocation. A first run, with regeneration on and no reading at the start, moved the body 2.2 blocks and ended at 11.0 after the 6.0 the damage run had left; regeneration explains that, but only a starting reading would have proved it, so the controlled run is the one that counts.
  - Not seen: the exceptions (a body carried, seated, held in a ship's frame, creative or spectating), a big body, Earth, and the air bar while drowning (the row `n1112y-shell-harm` on the Running page offers keeping it full).
- **The full CI's Aeronautics log has one WARN that is not a fault.** `build/ci-aeronautics.log` has "A ship crossed the portal but could not be assembled on the far side at BlockPos{x=0, y=66, z=-6}" (from `ShipPortalTravel`). It is the test `ashipthefarsidecantassembletakesitspilotalong` (`ShipPortalGameTests`) forcing that path on purpose: it adds its ship's name to `UNASSEMBLED_FOR_TESTS`, and the line stands right before the test's own timing line in the log. Nothing to chase.

## Ideas for the owner
- **Mark the deliberate WARN in the log** (small): the portal's "could not be assembled" line reads like a failure in every full CI log, and it cost a look tonight. Ending it with " (a test forced this)" when the ship's name is in `UNASSEMBLED_FOR_TESTS` would tell a reader at once. Not built.

## Decisions pending (for the owner)
- None.
