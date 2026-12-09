# locate-hollow: `/void_reclaimer asteroid locate hollow|ice_cave|geode`

From n1209e-idea-locate-hollow (the owner, "Build it", 2026-12-09).

## Done
- `asteroid/HollowLocator`: the hollow giant nearest a point (any, only ice caves, or only geodes), searched over 48 columns of cells
  each way at the heights the world builds, by its cavern's middle; the crack's mouth (the first point outside the giant going out
  from the cavern along the crack's line); the cache cell through `IceCaches.cacheOf`, so it follows wherever the cache is placed.
  Pure and read-only.
- `ModCommands`: `asteroid locate hollow`, `asteroid locate ice_cave`, `asteroid locate geode`: kind, dust kind, the giant's middle,
  the cavern's middle (green, click to paste a `/tp`), the crack's mouth, the cache cell and its open face or "no cache", and the
  distance. Listed in `docs/debug-commands.md`; noted in `docs/design/machines-and-materials.md`.

## Tests
- `HollowLocatorTest`: the mouth is just outside the giant with the crack open a block back; the nearest of each kind, any kind is
  the nearer of the two, nothing nearer was missed, a geode has no cache, none at a share of 0.
- `HollowLocateGameTests.theLocateCommandFindsAHollowGiantsCavernAndCrack`: the command's line names the cavern and mouth the locator
  finds, and the generator leaves both open.
- Seen to fail (`tools/fault.py`, 7 of 8 caught, baselines green): the mouth returned as the cavern, the kind filter turned round, the
  nearest taken as the farthest (`HollowLocatorTest`); the line's mouth taken from the cavern ("the line's mouth is -307363 -200
  270684, not ..."), the crack carved 0 wide ("the crack a block in from its mouth ... is not open"), `geode` and `hollow` wired to the
  wrong kind ("the line names ...ice_cave"/"...geode") (the GameTest). Not caught: `ice_cave` wired to any kind, as the nearest hollow
  giant in the test's world was an ice cave; the `hollow` and `geode` faults cover the same wiring.

## Known issues
- None.

## Decisions pending
- n1209m-da-locate-hollow-words: the three words `hollow`, `ice_cave`, `geode` are literals beside the `<size>` word, and the line's
  cavern is a click-to-paste `/tp`, as vanilla's `/locate` does: one teleport instead of a search.
