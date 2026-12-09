# Derelict relics

Wrecks of ships that fled Earth and of earlier AIs, and you learn which is which. There is no special risk in them. The owner's answers (2026-11-02, https://claude.ai/artifact/54dgGwmcbTSYujM1XQJSRC) are in `docs/design/plans.md`; this file is how they are built.

## Where they lie
- **Deep space:** about one in every 2,000-block square, anywhere in deep space's height (64 blocks from its floor and ceiling; the owner's note of 2026-11-13, config `relics.heightRange`; worlds made with the old setting keep wrecks within 160 of spawn's height). One 2,000-block region holds at most one relic, at a place worked out from the world seed alone (`relic/RelicField`, pure). So a chunk, the beacon list and the Relic Scanner all agree without anything saved, and a relic never depends on which chunk loaded first. Each is a one-time find, and space goes on for ever, so there are always more further out.
- **Ruined Earth:** crashed, half in the ground: ships that never got off. The planet is only 1,024 blocks across, so Earth has its own rate, `relics.earthRegion` (512), about four on the planet, clear of the arrival ground. A design says where it lies in `dimension`, and only the crashed ones lie on Earth.
- **Distance:** a design says how far from spawn it can lie, so small wrecks lie near spawn and bigger, richer ones far out. None lie within the clearance around spawn.

Placed in `applyBiomeDecoration`, after the rock, so a wreck can lie buried in an asteroid. Each chunk writes only its own blocks.

## What they are
- **Picking a design:** each draws its own lot from the spot and its own name, tilted by weight, and the best wins (`relic/RelicPick`), so a pack adding a design takes only its share of spots and a half-generated wreck finishes as itself.
- **`void_reclaimer:relic`, a server-only datapack registry (`api/relic/RelicDesign`):** its kind, a weight, how far from spawn, how damaged, what it holds, and its shape.
- **A shape is one of two things:** a structure template (`data/<ns>/structure/`, an ordinary `.nbt` from a Structure Block, so anyone can build one in game), or a shape made by code from hull parts (`api/relic/RelicShape`, a registered interface), different every time. Random damage goes over both.
- **A wreck from a template (`relic/RelicTemplates`):** a design's `shape` gives `template` instead of `built`, and only `max_length`, which tells the Relic Scanner its size. Such a design needs no palette. The template turns into the same list of blocks a built shape does, so damage, each chunk writing its share, and every chunk agreeing on the prize locker work the same for both, and all with one list worked out from the wreck's seed. Its air is written, so a wreck buried in rock keeps its rooms; a gap (a Structure Void) leaves what is there. Whatever has a block entity survives damage, what takes a loot table gets the design's loot, chests too, and the first of them the prize. Block entity data in the file loads first. Its entities are left out, and a template with several palettes uses one by the wreck's seed.
- **Three drawn by hand, the sort of thing parts can't make:** the escape pod (small, ship, no core), the comms buoy (small, AI, no core) and the cargo section (medium, ship, with a core). They are text in `tools/relic_templates/`, layer by layer, and `python3 tools/relic_templates.py` writes the `.nbt` files, the same as a Structure Block would. They are damaged lightly (0.15), as a drawn shape is worth seeing whole.
- **Sizes:** mostly 10 to 20 blocks long, the biggest about 60, and some huge at 100 or more, far out.
- **Later, by the owner's note:** real Sable ships. Not now.

**Telling them apart:** ship wrecks have hulls and seats, AI wrecks have cores and arrays, and a few are unclear until a log says. There is no label and no scan for it.

## At a relic
- **Lockers** hold most of the loot, from the design's loot table. One locker of each wreck holds its prize instead, so what a wreck gives doesn't grow with how many lockers it has.
- **The Data Core** is cut out with the Salvage Tool, which is the only way to take it whole: anything else breaks it, leaving one Data Shard.
- **The hull** breaks with the Salvage Tool for dust. Blocks with no recipe to refund from get their value from a data map (`void_reclaimer:salvage_value`). Scrap has a value in the same map, and using it breaks a stack down, as many as fit whole.

## Heavy parts and crawlspaces (IDEA-008, the owner's answers of 2026-12-07 on https://claude.ai/artifact/XReHfnNPGRGPjB9tNjmiS6, rows `n1207a-roles`, `-heavy-salvage`, `-drone-after`, `-tool-classes` and `n1207c-*`, and one in chat; planned, not built)
- **Heavy parts:** some ship wrecks hold an **engine assembly**, a **reactor housing** or a **cargo crane**, too heavy for a Drone. Only the **Heavy Salvage Tool** cuts one free: a new tool module, Mech and up (its power draw and recoil), opened with the Mech at Expansion; the Salvage Tool keeps working for every body. A cut part drops as an item where it stood, like any block a tool breaks. It gives **rare components (power cells, superconductors) with a chance of an artifact part**; amounts are the owner's. A player's own wreck never holds a heavy part. Towing a loose heavy block home with the Tractor Beam is a later step.
- **Crawlspaces:** some wrecks have one-block passages only a Drone fits, with a **small cache** behind: components and a chance of a schematic. The Data Core stays reachable by any body.

## Stories, signals and rare finds (IDEA-007, the owner's answers of 2026-12-07 on https://claude.ai/artifact/XReHfnNPGRGPjB9tNjmiS6, rows `n1207a-ambience-plan`, `-story-templates`, `-clues-in-wrecks`, `-wreck-lights`, `-typed-signals`, `-graveyard`, `-phenomena` and `n1207d-*`, and two in chat; planned, not built)
All five parts of the ambience idea are planned, stories in wrecks first. Sound is in `docs/design/ui.md` ("Sounds"); the ruined ring and black-hole interference in `docs/design/plans.md` ("Black holes and the Matter Extractor"); hollow asteroids and crystals in `docs/design/machines-and-materials.md` ("Asteroids"); the old shell and swarm in its "Dyson Swarm expansion".
- **Five stories, fitted to the lore** (the earlier minds, and the villagers who fled Earth): **the survey ship**, the villagers' scientists looking for a new home, charts of worlds crossed out one by one; **the ore freighter**, sent up to mine rock for the furnaces, its hold half loaded, its drills seized; **the watch post**, an earlier mind's station pointed at a dark place (the Watch log); **the lots ship**, an evacuation transport with seats for forty and every escape pod gone (The Lots); **the unfinished order**, an earlier mind's platform stopped mid-job (Handover's "ask what the last order was").
- **Clues, not labels:** a wreck tells its story by what lies in it, and the words stay at the Data Monolith; "no label and no scan" (above) still holds. A small set of new prop blocks (smashed instruments, empty pod cradles, cargo racks, a crossed-out chart), placeholder art, salvageable for scrap and nothing else.
- **Logs:** one new log per story, decoded from that wreck's core as today. Each log's words go to the owner as a draft, word for word, before any is built.
- **Lights (built 2026-12-08, `wreck-lights`):** about one wreck in four keeps a few working lights (nav blinks, emergency red, sparks), `relics.litShare` (0.25); the rest stay dark but for the far amber beacon. `relic/WreckLights` picks a lit wreck from its seed, so every chunk agrees, and hangs two to five lights in empty cells against its outside (a template's written air is not empty), of three blocks: the **Nav Light** (light 7, its texture blinks, so nothing relights), the **Emergency Light** (red, light 10) and the **Sparking Panel** (light 4, client sparks). They are salvageable and drop themselves; no state, so no CC peripheral.
- **Signals:** each wreck beacon gets a kind: **distress** from the ships of those who fled, **industrial** from freighters and platforms, **anomaly** from the earlier minds' wrecks, so the kind hints at the story before you arrive. The Relic Scanner hears the kind, drawn on the Signal Mapper as a bearing arc that narrows as you close in instead of a mark; no new block. Each kind carries a short broken fragment of words that fills in as you close in (drafts for the owner first).
- **The graveyard:** one rare multi-wreck design, counted as one find: the fleet of those who fled, ships that left together and died together, where the Lots and Manifest logs gain a place. About one 2,000-block region in 40, only beyond 20,000 blocks from spawn (config numbers). `RelicField` keeps one relic per region, so the graveyard is one relic of many hulls (a new shape), not many relics.
- **Rare finds after the graveyard:** all four of the file's phenomena (row `n1207a-phenomena`), written where they belong (above).
- **Hidden wrecks (hollow-hidden-wreck, 2026-12-09):** where a hollow giant lies near a region's wreck spot and inside the region's margin, the wreck lies in its cavern instead (`docs/design/machines-and-materials.md`, "Hollow asteroids and crystals"): the same design, one relic per region, its beacon where it lies.
- **Build plan:** `~/Projects/reclaimer-audit/ideas-1207/ambience-plan.json`.

## What they hold
Dust, scrap that salvages to dust, components (plates, motors and circuits in every wreck, power cells from the medium ones and superconductors from the large ones, more of them in bigger wrecks: `component/ComponentLoot`, `docs/design/machines-and-materials.md`, "Components"), schematics that teach old parts only relics give, schematics that teach looks (hull paints and trims), rare old parts with a trade-off, and Void Alloy, 1 to 3 in a normal wreck and up to 8 in the biggest. **Schematics (`relic/SchematicItem`, `relic/RollSchematic`):** one medium wreck in three holds one, and every large or huge one, in its prize locker. Used once, it teaches for good. What it teaches is a milestone with a `taught` criterion, which nothing else can reach, so a recipe or a hull paint that asks for it comes only from wrecks. It comes up as something you don't know yet, and once you know all that a wreck could teach, as Void Alloy. Fugitive Rust comes from ship wrecks, Ark White from the very biggest, Mind Black from AI wrecks, and Hazard Stripes from any.

**Old parts**, each taught by a schematic and made in the Replicator with Void Alloy, all with a trade-off:
- **Runaway Thruster** (ship wrecks): 40% more push than a Mk II and 60% more mass.
- **Ark Cell** (ship wrecks): a core with twice a Mk III's energy and half its sun.
- **Cargo Hold** (ship wrecks): 5 rows of slots and a mass of 3.
- **Cutting Torch** (any wreck): 25 through rock, where a drill does 10, and three times the wear.
- **Mind's Eye** (AI wrecks): an Ore Prospector at twice the range, plus a Relic Scanner's marks for nothing, every 5 seconds, and it drains `relics.eyeEnergy` (0.5) a second while fitted.
- **Seed Vault** (large ship wrecks and up): a mass of 4, and a Spire within `relics.seedVaultRange` (64) of it pulses twice as fast. Its schematic's log is the Greenhouse's story hook (the approved `n1118g-ox-seed-vault`, 2026-11-21): the seeds were kept for glass domes that would grow air again. The Greenhouse still opens on its own, with the Spire (the owner's note on that row).

## Artifacts
Parts from wrecks, one of a kind, as the owner asked (https://claude.ai/artifact/5zcQze4Fny9t8PCv4U2Lsg). Any tool, thruster, core, storage, sensor or body section can be one, from `#void_reclaimer:artifact_bases`, up to the tier a wreck's size allows.

- **Tiers:** Worn, Sound, Fine, Exceptional, and Ancient, which only huge wrecks give. A tier sets how many buffs it has, from 1 to 4, and how strong they are, up to three times.
- **Debuffs** come by chance, up to two, whatever the tier.
- **Traits are data** (`void_reclaimer:artifact_trait`): ten buffs and ten debuffs ship, and a pack adds more. Each says what it adds to which stats (`api.relic.ArtifactStat`).
- **Rolled once:** a trait's multipliers go on the stack as rolled, so a pack changing a trait later doesn't change a part already found. They go on the item's own stats as those are read (`Parts`, `Artifacts.applied`), so every rule of the body picks them up by itself, and a balance change to the item reaches parts already found. One rolled before this keeps the finished stats it carries.
- **How often:** one small wreck in four, one medium in two, and every large or huge one.
- **Tools:** their speed, wear and energy traits are asked for where a tool is used (`Modules.spend`, `Wear.onToolUse`), and an unstable one now and then does nothing: a use goes unspent, and a mining tool fails a break at no cost. A leaky part drains energy a second while fitted (`relic/ArtifactUse`).
- **Known by fitting:** the tier shows when you find one, and its traits once it has been fitted, for good. A part's stat lines still show its rolled numbers before that, so a close look can guess.
- **Never spent by accident:** a Replicator recipe won't take one as an ingredient, and a Blueprint fits a plain part first, then a used one, and an artifact only when there's nothing else.
- **Breaking one down:** pick it up on the cursor in the Inventory tab and press Break Down, then again to confirm within three seconds, for half its recipe's dust, plus 1 Void Alloy for Exceptional and 3 for Ancient. It used to be two uses in the hand, which lost alloy, confirmed on a held button and carried to the next part, so a click in the hand does nothing to one now.

## Finding them
- **By eye:** a dim blinking amber beacon, seen from far beyond the render distance, within `relics.beaconRange` (2,500 blocks). Every three seconds the server tells each body which wrecks in range still blink, worked out from the field, so nothing has to load, and the client draws each in its real direction, at its true depth, so a wall or a rock in front of it hides it: past two render distances it is pulled in along its own line toward the far plane, as a far black hole is (`FarSize.depth`; it was drawn at 0.8 of the render distance until `n1128q-beacon-depth`, 2026-11-28) (`relic/RelicBeacons`, `client/render/RelicBeaconRenderer`). A blink comes every five seconds, each wreck in its own time. A wreck goes dark when its core is out, or for one with no core, when a locker is opened, so a pack's design with neither blinks for ever. Which have gone dark is saved on the level (`RelicsCleared`).
- **The Relic Scanner:** a sensor module, expensive to make and to use, as the owner asked (`relic/RelicScanner`). It takes 4 Void Alloy to make, and a ping, on its own key (J; Separate, which shared it, moved to Y on 2026-11-06, the owner's answer), costs `relics.scanEnergy` (40) with `relics.scanCooldown` (60 s) before the next. A ping reaches `relics.scanRange` (12,000 blocks), far past the beacons, and marks the nearest wreck of each size that still has anything to give, which no beacon can tell you. The marks last until the next ping could be sent, and an ion storm blinds them like any sensor's.

## The archive
- A wreck gives a **Data Core** or, in the small ones, **Data Shards** in its lockers. Both carry their kind, and `relics.shardsALog` (4) shards of a kind make one log. Their tooltips say so (`client/ArchiveTooltips`, 2026-11-21, `shard-tooltip`: the first wreck's prize had said only "Data Shard"): the kind's words ("A crew's records", "An earlier mind's memory", "A village's memory"; never "ship", which `ShipWordsTest` keeps for the logs; a pack's kind shows them from its own lang line `tooltip.void_reclaimer.relic_kind.<namespace>.<path>`, else none), then "4 shards of one kind decode into a log at a Data Monolith", or for a core "Decodes into a log at a Data Monolith", for any item in `#void_reclaimer:archive_items`. Breaking a core with anything but the Salvage Tool leaves one shard.
- They wait in storage until you have a Monolith. Then they go in the archive slot on its screen, and `relics.decodeSeconds` (300) of a lit Monolith decodes one. The clock is the world's, so a decode finishes while you're away with the chunk unloaded, as a village's houses do. While it is loaded, a dark Monolith pushes the finish back, so power matters. Any raised Monolith will do, and what's decoded counts for the whole world (`relic/Archive`, kept on Earth).
- **A log is a milestone** with a `log_decoded` criterion (its kind and its place in that kind's order), so it comes with a toast and joins the Codex's Journal, and a pack adds one with a data file. They come by kind, in story order within a kind. A core of a kind with nothing left stays in the slot, and the screen says so.
- **The last log** has an `archive_complete` criterion: every other log decoded. It points to the next act.
- **A log that finds a black hole** (black holes Phase 3 PR 5, 2026-11-14): one tagged `#void_reclaimer:finds_black_hole` finds the black hole of deep space nearest the Monolith's x and z for good when it is decoded; its HUD mark and the decode's toast tell of it, with no chat line (the owner's answer of 2026-11-14). By default that is "Watch", the third earlier mind's log after Handover, so "Still Calling" now waits on it too (`blackhole/BlackHoleLogs`).
- The drafts are in `docs/design/lore-drafts.md`. Ship wrecks give the villagers' records and the ships' logs, AI wrecks give the earlier minds', and "What We Tell the Children" comes from a trusted village, as a shard in a tribute, since it can't be in a wreck.

## Order of work
1. Blocks and items.
2. The field, designs and code-built shapes, in deep space.
3. Templates and damage.
4. Salvage: cutting the core, and dust from the hull.
5. Loot.
6. Beacons.
7. The Relic Scanner.
8. The archive and logs.
9. Earth.
10. Old parts, schematics and looks, after the owner's picks.
