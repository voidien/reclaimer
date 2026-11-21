## A part above the core's tier says to fit a stronger core first (2026-11-21, `tier-core-words`)
Found in the first-hour pass, part 6 (the owner's briefing of 2026-11-21: the first hour in a client, small fixes as small PRs). After Expansion, whose log says "A stronger core, heavier thrusters, a frame with room to spare", a Mech Torso in the inventory shows on the Drone Hull's "Swap in another section:" row, and its tooltip ends in amber "The core can't run a part of that tier." That was all: neither the tier it needs nor the way on, the core section's first mount, which offers "Swap in another Core module:" and queues a Core Mk II in the Replicator.
- **The line** (`message.void_reclaimer.body.tier_too_high`, shown in the Body tab's tooltip and as the message when an install is refused) now reads "The core can't run a part of that tier. Swap in a stronger core module first.", in the Body tab's own words. `BodyRules.Check.TIER_TOO_HIGH` carries no numbers, so the line names none.
- `docs/design/body.md`, "Tier gate", says so.

Tests: `BodyRefusalWordsTest` (unit, new): the tier refusal names the stronger core module.

Client look: the part 6 world (vrfirst5, GUI 3), a Drone with Core Mk I and a Mech Torso in the inventory: the Hull's swap row tooltip ends in amber "The core can't run a part of that tier. Swap in a stronger core module first."; clicked, the same line on the action bar, on one line at this size (a narrower GUI wraps it, as every action bar line).
