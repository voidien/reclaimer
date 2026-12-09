## Relics: ship wrecks hold heavy parts (2026-12-09, heavy-parts-in-wrecks)

- `api/relic/RelicDesign` gains an optional `heavy_parts`, a list of block states (data first, none by default): a built shape stands them inside the wreck on its floor, one block each, in order (`relic/HeavyParts.spots`, pure): an empty spot over a hull or trim block with a block above it within 12, picked by the wreck's own random after everything else drew from it, so a design without heavy parts is built exactly as before. A template design places none (its blocks are its own).
- The built-in ship designs name theirs (row n1207c-heavy-what): a transport an engine assembly; an ark an engine assembly and a reactor housing; a great ark two engine assemblies, a reactor housing and a cargo crane. A skiff is too small, and the earlier minds' wrecks (probe, node, overseer, great mind, hulk) and the Earth crash sites hold none; the lattice, a ship of the minds' shape, none either.
- Tests: `HeavyPartsTest` (the same seed gives the same spots; a spot is empty, on the floor, under the roof; none asked none given, never more than room); `HeavyPartsInWrecksGameTests.aShipWreckHoldsItsHeavyPartsTheSameEveryTime` (five seeds: an ark holds its engine and reactor in order, in the same places each build, never in a hull block; a transport one; a skiff and every mind design none).
- Old designs load as they were: the field is optional, and a block no mod registers costs that entry alone, with a logged line (`ModCodecs.eachOnItsOwn`), never the whole design. Unit test `RelicHeavyPartsCodecTest` (boots the game, so it is on fastTest's exclude list); `HeavyPartsTest.noPartsDrawNothingFromTheWrecksRandom` shows a design without heavy parts draws nothing more from the wreck's random.
- Seen to fail (tools/fault.py): FAULTS_LINE
- Docs: `docs/design/relics.md`, `docs/design/extension-points.md` (the relic design's new field).
- Not seen in a client: owed to the stretch's batch client look (a wreck with its parts).
- Old wording: none.
- Known issues: none.

## Decisions pending
- n1208j-heavy-parts-per-wreck (open): how many heavy parts each ship wreck holds. Default taken: transport 1 engine; ark engine and reactor; great ark 2 engines, a reactor and a crane; skiff none. Options: keep; one more each; only the large ones.
- n1208j-da-heavy-spots (decided alone): heavy parts stand on a wreck's floor inside it, anywhere a free spot under a roof is, picked by the wreck's random; why: generic for any built shape a pack adds, and the same in every chunk.
- n1209k-da-heavy-unknown (decided alone): a heavy part naming a block no mod registers is dropped alone with a logged line, not the whole design; why: a design is pack data read at each load, nothing saved; this keeps the rest of a pack's design loading (rule 9).
