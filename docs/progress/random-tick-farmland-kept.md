## GameTests: the random-tick readout's farmland stays farmland (2026-12-06, random-tick-farmland-kept)
- **What changed:** `RandomTickReadoutGameTests.debugRandomTickSaysABlockNearAPlayerTicksAndOneFarFromEveryPlayerDoesNot` set bare, dry farmland and read it two ticks later with `randomTickSpeed` 3. A random tick on dry farmland with nothing growing on it turns it to dirt (vanilla `FarmBlock`), and dirt does not random-tick, so now and then the near block read as "minecraft:dirt ... does not" (seen in readouts-monolith's verify on 2026-12-06: "farmland a few blocks from a player does not read as random ticking: [minecraft:dirt at 699000 80 0 ..."). Wheat now stands on both farmland blocks (a crop is in `maintains_farmland`, so dry farmland under it stays), and the cleanup takes the wheat too.
- **Tests:** the test itself.
- **Seen to fail:** with `SPEED` raised to 4096 for the check (`tools/fault.py`), the test without the wheat fails reading dirt, and with the wheat the farmland stays farmland (the run then fails only on the verdict line, whose text names `randomTickSpeed 3`, as it should at 4096). `tools/fault.py`: 2 of 2 caught, 2026-12-06.
- Not seen in a client: a test's blocks only.
- Left: nothing.
- Old wording: none.

## Decisions pending (for the owner)
- None.
