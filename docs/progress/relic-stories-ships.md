## Relics: three ship stories, the survey ship, the ore freighter and the lots ship (2026-12-08, relic-stories-ships)

- The ambience plan's `relic-stories-ships` (IDEA-007, the owner's answers n1207a-story-templates and n1207d-*: stories in wrecks first, fitted to the lore). Stacked on relic-story-props, whose four props they place.
- Three hand-drawn templates in `tools/relic_templates/` (`survey_ship.txt`, `ore_freighter.txt`, `lots_ship.txt`, written to `.nbt` by `tools/relic_templates.py`) and three built-in designs in `BuiltinRelics`, each with two lockers (one holds the prize) and a data core, for the story log a later PR (relic-story-logs) ties to it:
  - **The survey ship** (medium: from 2,500 blocks, weight 3, 15 long, the medium loot and prize): a bridge of three Smashed Instruments and a seat, a chart room of three Crossed-Out Charts, a sensor mast, windows down both sides.
  - **The ore freighter** (medium, weight 3, 21 long): drill heads at the bow, the crew's cabin, an open hold of 36 Cargo Racks behind bars with a little metallic and silicate rock still clamped (half loaded), the core aft.
  - **The lots ship** (large: from 6,000 blocks, weight 2, 25 long, the large loot and prize): forty seats in five rows of eight and the pilot's, and a pod bay of eight Empty Pod Cradles, every pod gone (The Lots).
- Their signal: the ships send distress by default; once relic-signal-kinds has landed too, the ore freighter's should be industrial (`BuiltinRelics.signalOf`), a one-line follow-up.
- Tests: `RelicGameTests.eachShipStoryCarriesItsProps` (each design is registered and drawn from its template; whole, the survey ship has 3 instruments and 3 charts, the freighter 36 racks and 5 metallic rock, the lots ship 8 cradles and 41 seats; each has two lockers or more, one core, and a block of `#void_reclaimer:relic_props`).
- Seen to fail: 2/2 GameTest faults on the generated designs (the lots ship drawn from the escape pod, the ore freighter from the survey ship), each caught as "not drawn from its template".
- Docs: `docs/design/relics.md` ("Stories, signals and rare finds").
- Not seen in a client: the three wrecks, for the stretch's batch client check after the merge (`/void_reclaimer relic build survey_ship`, `ore_freighter`, `lots_ship`).
- Known issues: none. The showcase's relic room (`debug/showcase/space/RelicExhibit`) shows only the designs it lists, so the three are not in it; adding them means new slots, a later debug-tool PR.

## Decisions pending (for the owner)

- (n1208k-story-ship-numbers) Numbers: the survey ship and the ore freighter medium (from 2,500 blocks, weight 3 each, as the cargo section), the lots ship large (from 6,000 blocks, weight 2), with their sizes' loot and prizes. Default: these.
- (n1208k-story-ship-shapes) Art: the three wrecks' shapes as drawn (15, 21 and 25 blocks long; the freighter's hold half loaded with rock; the lots ship's forty seats and eight cradles). Default: these until changed.
- (n1208k-freighter-signal) Story: the ore freighter sends industrial, as the plan's freighters do, once signal kinds have landed. Default: industrial, in the follow-up.
