## Tests: `KeyDefaultsTest` catches default keys that share a key (2026-11-12)
The owner's yes to idea i101 (`docs/approved-ideas.md`, "Tests and CI"); struck there.
- `KeyDefaultsTest` reads `ModKeyMappings.java` and fails when two of our default keys share a key where both can act (the Helm's keys and the body's never act together, as `SeatKeyContext` has it), or when one takes a key vanilla uses in the game, unless the share is in the test's `KNOWN` list with its reason.
- It also fails when a key is written in a shape it can't read, so no key is skipped silently.
- Eight shares are listed as known: Left Alt for the Module Wheel and the body's free look; Q and E for roll against vanilla's drop and inventory keys (at the Helm and in flight, where our code makes vanilla's step aside); X against vanilla's load-hotbar key (twice); P against vanilla's social screen.
- No change to the game.

## Ideas for the owner
- **Left Alt does two things away from a Helm** (found by `KeyDefaultsTest`): it opens the Module Wheel on a body with tool mounts, and it is the free look. With tool mounts, holding it opens the wheel and the free look never starts. If free look should work on such a body too, one of the two needs another default key.
