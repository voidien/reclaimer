## 2026-11-19: oxygen, PR 2: the Greenhouse
**What:** the second half of oxygen (build order step 7), from the Oxygen Calls page (https://claude.ai/artifact/UPESsdZeXcHGvdZgzx71pY) taken as recommended by the briefing of 2026-11-19. The plan is in `docs/design/plans.md`, "Oxygen". The Spire burns oxygen since `oxygen-spire`; the Greenhouse is its second source, beside the Electrolyzer.

**Built:**
- **The block** (`machine/GreenhouseBlock`, `GreenhouseBlockEntity`): a glass dome over a planted bed. Not kinetic, no power.
- **What it makes,** once a second (`machine/GreenhouseRules`, pure):
  - 25 mB of Oxygen Gas in full sun (config `greenhouse.greenhouseOxygen`), from 25 mB of water (`greenhouseWater`);
  - less in proportion in dimmer light, read as a Solar Panel reads it (`machine/Sunlight`), and aboard a ship by how its top faces the sky;
  - on Ruined Earth a share by the sky era: 0.25 ruined (`greenhouseEarthRuined`), 0.5 healing (`greenhouseEarthHealing`), all of it restored;
  - nothing with a block on its top, short of water, with its oxygen tank full, or switched off (toggle `greenhouse`).
- **Tanks:** two of 8 000 mB (`greenhouseTank`). Pipes and buckets fill the water (new fluid tag `#void_reclaimer:greenhouse/water`: plain and Purified Water) and take the oxygen; neither goes the other way. Broken, it keeps both on its item (`void_reclaimer:tanks`).
- **Reading it:** a right-click says what it made and holds; goggles and Jade show the sun's share and what it makes, or why it makes nothing, then the tanks.
- **Computers:** `GreenhousePeripheral` (`getOxygenMade`, `getRate`, `getSunShare`, `getWater`, `getOxygen`, `getCapacity`; `docs/CC_PERIPHERALS.md`).
- **Unlock:** Replicator, Starship, with the Spire. Price 30/20/40/20 dust and a plate, 40 s: a placeholder.
- **Art:** placeholder top, side and bottom textures (`tools/art/asset_list.py`).
- Docs: `docs/design/machines-and-materials.md` "Greenhouse", the plan's PR 2 done, the tag row in `docs/design/extension-points.md`, the Starship row of `docs/progression.md`.

**Tests:**
- `GreenhouseRulesTest`: the sun's share, the sky eras, a second's water and oxygen, short of water, short of room.
- GameTest `GreenhouseGameTests.aGreenhouseInTheSunTurnsWaterIntoOxygenForAPump` (batch `greenhouse`, x 333 008): in deep space it makes its full 25 mB a second; lava and oxygen are refused and Purified Water taken; a save keeps both tanks; switched off it makes nothing; a real Create pump draws its oxygen into a Fluid Tank and leaves its water.
- GameTest `GreenhouseGameTests.aGreenhouseWithItsTopCoveredMakesNothing` (x 333 408): a stone on its top, and over 2 s neither tank moves.
- GameTest `GreenhouseGameTests.aGreenhouseOnRuinedEarthWorksByTheSkyEra` (batch `greenhouse_earth`): in Earth's open sky a quarter under the ruined era, all of it restored.
- `CCPeripheralGameTests.theGreenhouseIsAPeripheral`.

Seen to fail (`tools/fault.py`, 10 of 10 caught):
- the light over it not read ("a covered top still sees a share of 1.0");
- Earth's sky era left out ("under the ruined sky it worked at 1.0 and made 25 mB, wanted 6");
- the water tank taking any fluid ("it took lava");
- pipes draining its water, not its oxygen ("the pump drew 1675 mB of Water into its tank");
- the water saved under another key ("a save kept 0 and 25");
- the switch ignored ("switched off it made 25 mB");
- half the rate ("in full sun it made 13 mB at a share of 1.0, wanted 25"), and in `GreenhouseRulesTest`, working short of water;
- Purified Water missing from the tag's JSON ("it would not take Purified Water");
- the computer's `getOxygenMade` reading 0 ("getOxygenMade 0").

**Defaults taken alone** (rows on the Running page): the Earth shares 0.25 and 0.5, water used one to one with oxygen, the placeholder price.

Client look (2026-11-19, the stretch's client pass): two set at 0 64 4 and 2 64 4 in deep space, the second with a stone on its top. The placeholder textures draw (glass sides over a planted bed, a leafy top; no missing texture in the log). A right-click reads "Greenhouse: making 0 mB of oxygen a second; water 0 mB, oxygen 0 mB, of 8000 mB each" while dry; with 4,000 mB of water set in, the open one held 125 mB of oxygen about 5 s later (25 mB a second) and the covered one none.
