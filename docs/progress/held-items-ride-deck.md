## Held bodies: an item or XP orb held to the world's blocks rides a moving deck (2026-11-30)
- **What changed:** `Holds.tickLoose`, the tick of a held item or experience orb, now rides the deck under it (`rideDeck`) before its move and notes the deck after it (`noteDeck`), as a held mob's tick does. Before, an item held to the world's blocks on a ship's deck stayed where it was in the world and the deck slid away under it, while the client's copy rode the deck and jumped back at each correction (the last clause of known issue `held-rides-deck`, which is narrowed; the rest of it stays open). A ship-frame hold is unchanged: `DeckRide.carry` gives it nothing.
- **Tests:** GameTest `HeldWorldGameTests.anItemHeldToTheWorldRidesAMovingDeck` (a cobblestone item held in the world's frame a block off the middle of a deck that drifts, rises and turns, then starts fast: it keeps its spot on the deck within 0.05 and lies on it).
- **Fault checks (`tools/fault.py`):** FAULTS_RESULT
- **Found by:** the second known-issue triage of the 11-29d stretch.
- **Known issues narrowed (the same triage, checked in the code):** L134 loses its salvage clause (the Salvage Tool and the salvage turtle refuse a block keeping what no mod can read, `Salvage.java`, `SalvageTurtleUpgrade.java`, since `unread-not-ingredient`) and its ingredient clause, which `unread-other-recipes` now holds; L207 loses its last clause (`AsteroidTugBench`'s batch has an `@AfterBatch` hook, `afterBench`).
- **Ideas for the owner:** from the triage: a `debug tug` readout for Asteroid Tugs and Mag Clamps (status, what it holds, in a ship's plot or not, its joint, the rock's towed marks; `n1130e-debug-tug`), and a `debug setdown` command that sets a station down as its Anchor would, for the known issues that happen on a set-down (`n1130e-debug-setdown`).
- **Design doc:** `docs/design/ships-and-stations.md`, the world's own frame: items and orbs ride a deck too.
- Not seen in a client: no text or drawing changed; the client's copy already rode the deck.

## Decisions pending (for the owner)
- None.
