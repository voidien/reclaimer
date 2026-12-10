## Tests: a gone deck's speed says it was driven away (2026-12-10, `speed-helper-gone`)
- `HeldDecks.speedOf(ship)`, `Deck.speed()` and `Deck.turning()` check that Sable still has the vessel and, when it is gone, fail the test with "the deck was driven away: "NAME" is gone (removed by Sable, last at X Y Z), so its speed can't be read" instead of Sable's bare "Body has been removed". The seven private copies of the speed read (black hole, catch-up, orbit, Anchor black hole, mass pull, Anchor hold, held player tests) now call it; they read the same numbers as before.
- `DeckGoneGameTests.aGoneDecksSpeedSaysItWasDrivenAway` (main suite, `debug/`): a deck's speed and turning, read after it is removed, each fail with that line.
- Fault check (in the ship's hold, `--faults`): the removed check dropped (both reads), the turning read past the check, the deck's name blanked.
- Closes: n1116z-speed-helper-gone
- Not seen in a client: a test helper.

## Decisions pending (for the owner)
- (Decided alone: tests.) The check sits in one shared helper in `HeldDecks` and the private copies call it, rather than each copy checking on its own; the line names the vessel and where Sable last had it.
