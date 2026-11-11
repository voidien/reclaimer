## `api.gravity.PulledMass`: an addon's block can be a pulled mass (2026-11-11)

The owner's yes on the "Stretch Calls 11-11" page: a pulled-mass interface in `api.gravity`, like `GravitySource`.

- `api.gravity.PulledMass`: `pulledMass()` plus the static `add` and `remove`. `MassPull` keeps and pushes any block entity that implements it; `ArtificialMassBlockEntity` is now one of them and nothing else about it changed.
- `debug mass` lists an addon's mass with its pulled mass ("running" while it has any).
- `MassPullGameTests.anAddonsPulledMassPullsItsVesselHeldToOneBlock`: an unplaced test block entity aboard a deck, through the API alone.
- `docs/design/extension-points.md` has the row; `station.MassPull` joins the classes the api reaches (in method bodies only, so an addon compiles).

## Decisions pending (for the owner)

- **An addon's pulled mass is held to 0..1 of an Artificial Mass block** (`MassPull.held`), as the block's own setting is, so one addon block can never outweigh ours; a heavier pull takes more blocks. Say if an addon block should be allowed more (a config cap, for example).
