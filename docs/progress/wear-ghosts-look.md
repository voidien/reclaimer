## 2026-11-18: ghosts are drawn (block wear PR 6b)
Block wear's ghosts (PR 6a) show on the client: each place aboard a vessel where a block broke is a faint pale blue box, turned and moved with the vessel, while the Nanite Swarm is the tool in hand.
- `blockwear/GhostSync`: once a second, a player within 96 blocks of a loaded vessel with ghosts is sent its ghosts (`network/GhostsPayload`: the vessel, each place in its own blocks and the block) when they changed since that player was told (`Ghosts.signature`, by places); a player out of reach, or of a vessel left with none or gone, is sent an empty list once. A vessel's ghosts are read (`Ghosts.of`, which drops gone ones) at most once a pass and only on a change, so nothing reads every ghost each tick.
- `client/render/WearGhostRenderer`: draws each place as a box a little inside the block (`RenderType.debugFilledBox`, as the Monolith's ghost does), with the vessel's render pose; a place the client sees filled is skipped at once. Forgotten on logging out.
- GameTest `BlockWearGameTests.aPlayerNearAVesselIsToldItsGhostsWhenTheyChange`: told once with the glass's place and block, not again with nothing changed, again with two after a second break, empty out of reach; the payload comes back whole over the wire.
- The two ghost tests that build a vessel moved to z 6,000: at z 0 the first shared its chunks with `WreckFinderGameTests`.
- `debug blockwear <pos> wear` no longer says a block worn past failing drops itself whole (PR 5a made it drop a plate by its share).
- Checks: 12 GameTests (`BlockWear,WreckFinder`) and fastTest pass; faults 4 of 4 caught: told again with nothing changed (twice: no signature check, and the signature not kept), nothing sent out of reach, and a signature blind to a new ghost.
- Seen in the headless client with Sodium: a vessel of iron, a failing hull plating, glass and a Docking Clamp, assembled with `sable assemble connected`; the hull worn past failing with `debug blockwear <plot pos> wear 1` (the plot position worked out from `debug clamp`'s); within a second a faint pale blue box stood in its place, between the clamp and the glass, with the Swarm the tool in hand.
- Docs: `docs/design/plans.md` (6b done).

## Decisions pending (for the owner)
- **Ghosts show only while the Swarm is the tool in hand** (Running row `n1118a-ghost-show-swarm`). The Swarm is what fills them (6c), and a wreck covered in boxes all the time would be noise. The other way shows them always near the vessel, or also with the Repair Arm.
