## Respawn: a core's spot, a wake's and a recall's are never in fire or lava (2026-11-30)
- **What changed:** part of known issue L135. `Tether.freeSpotNear` (the first two-block spot beside a block: above, the sides, then below) took any spot with nothing to collide with, so a respawn at a Backup Core (which spends a charge), a wake at one, an Uplink Seat's stand-up and a recall teleport could put the player in lava or fire placed beside it. A spot whose feet or head is in fire (`#minecraft:fire`) or in any fluid but water (lava, a mod's oil or honey) is now not free, and the next side is tried; with none left, the callers do what they did with no spot (a respawn takes the free deep-space spawn and spends no charge). Water stays free. L135's other half, a spot that is dark or enclosed, stays a design question.
- **Tests:** GameTest `TetherGameTests.aFreeSpotIsNeverInFireOrLava` (lava at the head of the spot above: north; fire at the feet of that one: south; water there: still south; lava in all six: none).
- **Known issue narrowed:** L135 says what the spot is checked for now.

Not seen in a client: no text, a server-side choice of place.

## Decisions pending (for the owner)
- None.
