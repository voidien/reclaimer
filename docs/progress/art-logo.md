## Art drop of 2026-11-03: the mod logo
- The owner's "VOID RECLAIMER" pixel logo is the mod list logo: `src/main/resources/logo.png`, cut from the 1024 px original at its 4x pixel grid to 256x256, with `logoFile` and `logoBlur = false` in `neoforge.mods.toml`, so the mod list draws it sharp (checked in the client, NeoForge 21.1.265).
- `tools/art/asset_list.py` takes a row path from the repo root (`src/...`) and has an "owner art" status for art the owner hands over directly; the `mod_logo` row now reads it.
- The rest of the drop (three GUI kits and fifteen Blockbench models) waits on the owner's picks. The Mech model in the drop is the one already in the mod: the same 64 boxes, bones and 9 animations at the mod's scale of 0.39.
