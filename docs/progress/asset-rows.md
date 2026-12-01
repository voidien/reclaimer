## Art: every texture has a row in the art list, and a test keeps it so (2026-12-01)
- Answers the audit page's row n1201a-r-asset-rows ("Fix it next, with a test", the recommended option).
- **The missing rows:** 12 textures had no row in `docs/art/assets.csv`, so the art to-do list (the art page, `rd_generate.py`) left them out. They now have rows in `tools/art/asset_list.py`, and the script was run again (`assets.csv` and `ASSETS.md`). All 12 come out `placeholder`, as the script decides by itself.
  - Item icons under "Tools & modules": the Cloud Collector, Gravimeter, Mag Boots, Cortex and Survey Probe.
  - Block faces under "Blocks": the RCS Thruster's side, back and nozzle, the Helm's particle texture (only its break and walk particles; the Helm itself is a GeckoLib model), and the three wear cracks (overlays drawn over a worn block, so their notes say everything but the cracks stays transparent).
  - The "Missing module models" rows of the Gravimeter, Cloud Collector and Mag Boots now carry a real prompt (their item's description) instead of the bare id, because that list borrows each module's item prompt.
- **The test:** `TexturesListedTest` (a unit test, in fastTest) walks every PNG under `textures/` in `src/main` and `src/generated` and fails, naming `docs/art/assets.csv` and each texture, when one has no row. Its message says the fix: a row in `asset_list.py`, then run the script.
  - No kind of texture is left out: HUD and GUI sprites, holo textures and body skins are all art the list tracks, and what is drawn in code (the black holes) has no texture. A `.png.mcmeta` is animation timing, covered by its PNG's row.
  - It reads the CSV the way Python's `csv` module writes it (quoted fields with commas and doubled quotes), with a small test of its own.
  - `build.gradle` makes `docs/art/assets.csv` an input of the test tasks, so a change to the list alone runs the test again.
- **Tools count as modules in the list:** the "Missing module models" rows were read from `module("...")` alone, so the four tools with no model (the Repair Arm, Mining Laser, Tractor Beam and Cutting Torch) had no row; `asset_list.py` now reads every `DeferredItem<ModuleItem>` made by `module(...)` or `tool(...)` (36 missing, was 32). The list is written with CRLF line ends again, as on `main`.
- `docs/design/art.md` says that every texture needs a row and names the test.
- **Tests:** fastTest passed. Two faults with `tools/fault.py`, after a green baseline, both caught:
  - The `wear_crack_2.png` row's file changed to `wear_crack_9.png`: `everyTextureHasARowInTheArtList(): these textures have no row in docs/art/assets.csv, so the art to-do list leaves them out: add each to tools/art/asset_list.py ...`.
  - The reader no longer opening a quoted field: `theReaderKeepsQuotedCommasInOneField(): expected: <[A, one, two "three", x.png]> but was: <[A, one,  two three, x.png]>`.
- Not seen in a client: a test and the art list only, no player text.

## Ideas for the owner
- (n1201c-standin-debug) **`debug` names the fitted parts that draw the stand-in shape**, once the module stand-in lands, so a check of the art to come starts from the game rather than the list.

## Decisions pending (for the owner)
- Decided alone (tools/tests): the test, what it covers (every PNG under `textures/`, none exempt) and the wording of the 12 new rows' prompts and notes. The prompts describe today's placeholders and what each texture is for; edit them in `asset_list.py` before an RD run if you want other looks.
