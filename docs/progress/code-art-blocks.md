## 2026-12-23: every block face that was a placeholder is drawn in code (`code-art-blocks`)
- 134 block faces that were flat coloured squares waiting for a Retro Diffusion run are drawn by `tools/art/faces/make_faces.py` (the owner, 2026-12-22: "Anything that was waiting for a rd pass, let's make sure we get art by code first"). Machines are andesite with a sunk panel, brass bolts and their own colour in the lens, band or coil; wrecks are rusty; ores are shaded lumps in the finished rock faces.
- The paint box is `tools/art/faces/paint.py`; `tools/verify.sh` runs `make_faces.py --check`, which fails when a face is not what the script makes.
- The asset list says "made in code" for them, and for the bare Cover Frames, the trims, the housing, the vents and the Plate Carver's icon. The 4 rock faces and the hull plates keep their earlier art.
- Things stay where they were on each face, so no model changed.
- Client look: 94 faces side by side in the game, each block told from its neighbours at a glance. One fault: the wreck plate's rust repeated over a big wall, mended in `look-touches`.

## Decisions pending (for the owner)
- **n1222k-code-art-faces:** every placeholder block face is replaced at once, in the andesite and brass look; tick any that should look different.
