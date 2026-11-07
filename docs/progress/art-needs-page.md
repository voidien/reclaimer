## Tools: the art list covers everything the mod draws (2026-11-07)
The owner asked for one page of all the art still needed. `docs/art/assets.csv` (the list `rd_generate.py` reads) had missed what was added since 2026-10-29, so `tools/art/asset_list.py` now lists:
- **Item icons:** `core_mk3`, `core_mk4`, `helm`, `helper_drone`, `void_alloy`, `incomplete_quantum_receiver`, and the 16 Shuttle and Titan section icons. Those sections are parts of one whole model each, so they need icons only.
- **Block textures:** the 12 asteroid ores, the 4 rich asteroid veins, and the faces of the Chemical and Ion Thrusters, Cloud Siphon, Docking Clamp, Holo Projector, Kinetic Drive Base, Launch Controller, Magnetic Barrel, Payload Chamber, Quantum Receiver and Station Core (the Uplink Seat shares the Station Core's faces).
- **Holo-displays:** `holo/panel.png` and `holo/glow.png`. The panel's note says `HoloTexturesTest` needs its marks texel opaque white.
- **Missing module models:** now read from every `module(...)` in `ModItems` without a `geo/module` model. That gives 28 modules (sensors, compressors, plating, cores mk3/mk4 and others), none of them drawn on the body.
- **A new group, "Entity and block models (GeckoLib)":** Titan, Shuttle, Mining Probe, Mass Driver, Station, Mech Suit, the Test Starship, the Spire tower and the Helm block. Each row gives its texture size, what uses it, `--promote-as` and its animation names.
  - The owner's own RD models count as owner art.
- **Future phases:** the rows for the Helm, Mass Driver, Spire, asteroid ores and Cloud Collector are gone, because those now exist.
- `ASSETS.md`'s hand-written "At a glance" counts were stale. A generated "Counts (generated)" table replaces them.
- The art README and skill now name the `forge` remote for the `art-staging` courier branch; GitHub is suspended.
- The list grew from 428 rows to 526. The new rows are mostly placeholders; 28 modules and 16 future rows still have no file.
- `test_rd_generate.py` passes (44).
- The page built from the list: https://claude.ai/artifact/TkNAvQeh65PSQAYCdrAK2s (private). For each group it gives what the art is, the output, how it comes into the mod, its cost and a command. It also has a row picker that writes one command per job kind, and a short list of animations to keep for each model. Prices come from `rd_generate`'s own offline table. Still needing art, 240 rows: $67.23 with Blocky or $52.43 with Blocky Lite. Everything, 418 rows: $130.99 or $86.12.

## Decisions pending (for the owner)
- **The six whole models from 2026-10-29 count as owner art.** These are Titan, Shuttle, Station, Mining Probe, Mass Driver and Mech Suit: your own RD art, so the list never marks them as needing a redo. Change `OWNER_ART` in `asset_list.py` if any should be redone.
- **Few animations per model.** On the page, "Keep it to" is my suggestion:
  - three for each body rig;
  - two for each whole model;
  - none for modules;
  - fly and carry for the helper drone.

  Nothing is deleted until you say so.
- **The "still needing art" command includes the 13 Future phases rows.** They cost $4.69 with Blocky. `--status` matches by "contains", so "missing" also picks "missing (future)". The page says so; the row picker leaves them out.

## Ideas for the owner
- **Models for the 28 invisible modules (2026-11-07):** 28 fitted modules, the sensors, compressors, plating and cores mk3/mk4 among them, work but draw nothing on the body. The art page's "Missing module models" section runs them all as Blocky Lite drafts for $3.04 (about $14 with Blocky). I would check each in game as it comes in.
- **Three overlaps the T14 found on the HUD at ca4efd7d, to fix next (2026-11-07):**
  - At GUI 640x360 and smaller, the "Helm linked" hint covers the docking readout.
  - The "Anchor Hadar" label sits over a distance number.
  - At GUI width 640, Jade's lines run off the right edge.

  Each is a small client fix with a look in the test client.
