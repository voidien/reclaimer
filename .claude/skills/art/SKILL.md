---
name: art
description: Work on Void Reclaimer's art: block faces, icons and models drawn in code (the way for all new art), Retro Diffusion promotion, models and animations through bbgeo, the style guide, placeholder textures and the art-staging courier branch. Use for any texture, model, animation or art-tool work.
---

Read `docs/design/art.md` too. Every placeholder is listed at the end of its phase (`CLAUDE.md`, workflow rule 3).

## New art is drawn in code (the owner, 2026-12-22)
Settled: andesite and brass, drawn by our scripts, icons too; no new paid run is prepared and nothing waits for one (`docs/design/art.md`, top). Add a face to `tools/art/faces/make_faces.py`, an icon to `make_icons.py`, a plate or paint to `tools/art/plates/`, a model to `tools/art/models/`; run the script, look at its `--sheet`, then `python3 tools/art/asset_list.py`. The section below is for the art that came from Retro Diffusion before, and for a run the owner asks for themself.

## Art workflow (the owner works on a phone in Termux and on a PC)
- **Generate and pick:** the owner runs `tools/art/rd_generate.py` with their own Retro Diffusion key (never ask for it, store it or commit it; it lives only in their environment). Results stage in `art/rd/` (gitignored). `art/rd/index.html` is a single self-contained page: tap a variant to promote it, or mark Keep current or Redo, add notes, and copy the commands it builds. With the RD MCP server attached, show the free estimate and ask before every paid call.
- **Promote:** `--promote asset=N` copies a picked variant into the mod, size-checked, and records it in `docs/art/promoted.txt`. `asset_list.py` reads that file, so regenerating `docs/art/ASSETS.md` and `assets.csv` marks those files as `RD art (promoted)`. `--status placeholder` then skips them.
- **Getting their work to you:** `art/rd/` is gitignored, so the owner pushes it on a throwaway branch with `git add -f art/rd` (see `tools/art/README.md`, "Moving staging between devices"). The branch `art-staging` on the forge (remote `forge`, Forgejo) is only a courier: never merge it, and never commit `art/rd` to `main`. To use what is on it, `git fetch forge art-staging`, then `git checkout forge/art-staging -- src` for the promoted files (and `-- art/rd` plus `git reset -q art/rd` to look at the variants). Then make a normal branch and PR.
- **Models:** `--promote <asset>` (keeps our skeleton), `--from-group` / `--scale-like` (cut parts out of one whole model), `--promote-as entity/NAME` (standalone model plus converted animations). The owner chose RD's Blocky or Blocky Lite 3D styles only.
- **Models made in code:** `tools/art/models/` (a spec a model, checked and drawn with `node tools/art/models/kit/check.js ID`; read `kit/HOWTO.md` there first). The way for modules, blocks and small entities; a model with a spec is changed there, never in the exported files.
- **Style:** `docs/art/style.json` is the source for the style guide and the per-category palettes (`python3 tools/art/style_guide.py`; a test checks they are current). `--setup-styles` makes RD custom styles from 1 to 4 reference images in `docs/art/style/<category>/` (the owner picks those later).
- **Tests:** `python3 tools/art/test_rd_generate.py` (against a fake RD server; Node is used for the picker's command builder; CI runs it), `test_rig_check.py`, `test_anim_slice.py`. Mutation-check new ones like any other test.
- **Old request sheet:** `art-handoff/ART_REQUESTS.md` and its zip predate the RD tools (the Mass Driver blocks it lists are now the launch complex); the asset list is the current source.

## Placeholder art
- `docs/art/ASSETS.md` + `assets.csv` list every asset with Retro Diffusion prompts (regenerate with `python3 tools/art/asset_list.py`). `--promote <asset>` converts an RD `.bbmodel` into a part's GeckoLib model (`tools/art/bbgeo.py`): it keeps our skeleton, scales to fit and bakes rotated face UVs (GeckoLib 4.9.3 only supports geometry 1.12.0 cleanly). `GeoModelLoadTest` loads every `.geo.json` and animation through GeckoLib's own loader and checks the bones. `--from-group`/`--scale-like` cut parts out of one whole model; `--promote-as entity/NAME` writes a standalone model plus converted animations (GeckoLib reads only `post`, so step keys become holds). The style guide lives in `docs/art/style.json` (regenerate with `tools/art/style_guide.py`; a test checks it is current).
- Remaining placeholder textures are 16 x 16 programmer art, written by small Python PNG scripts (zlib + struct, no PIL). Every placeholder must be listed in `PROGRESS.md`.
