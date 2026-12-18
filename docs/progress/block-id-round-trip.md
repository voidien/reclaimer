## Control Panel: a block entity's id is checked through a real save and load (2026-12-17)

Known issue `block-identity` (the `block-identity` review): `BlockIdentity.keepsAttachments` checked only that a save writes the id, so another mod's block entity whose `loadAdditional` skips `super` would get an id lost at the next restart, and `BlockFinder.find` would then miss a block that never moved.

- `control/BlockIdentity.keepsAttachments`: the save is loaded into a fresh block entity of the same type and must read the id back (`keeps`); a load that throws off a level, or a type that makes no fresh block entity, trusts the save alone, as before, so no block is wrongly refused. A class that passes is not asked again (`KEPT`), as a failing one was not (`UNSAVED`).
- Unit test `BlockIdentityTest` (four cases), faulted twice and caught; the existing `BlockIdentityGameTests` run the real round trip on a chest, a generator and Create's depot.
- Docs: `docs/design/ships-and-stations.md` (block identity); the known issue's file deleted.

Not seen in a client: no player text changed.

## Decisions pending
- None.
