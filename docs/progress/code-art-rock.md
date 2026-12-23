## 2026-12-23: The asteroid rock is drawn in code (`code-art-rock`)
- The four rocks (carbon, ice, metallic, silicate) were promoted Retro Diffusion art. Code draws them now, in the same colours (the owner's answer n1222k-rd-shading: "Draw the rock in code too", "If they look better keep"): broken lumps with cracks between them, worked out as a height map and lit from the top left.
- The twelve ores and the four rich rocks lie on the same rock, so they changed with it. The plain rock has small glints; under an ore it has none, so the ore stands out.
- `ROCKS`, `ROCK_RAMPS` and `GLINTS` in `tools/art/faces/make_faces.py`. No model, world or save changes.
- Tests: `make_faces.py --check` (in `tools/verify.sh`) compares the files.
- Client look: walls of the four rocks and one of each ore in deep space on 2026-12-23. The rocks repeat without a seam and each ore shows its colour.
- Known issues: none.

Decisions pending (for the owner):
- n1223a-code-rock: the new rock beside the old. Taken: the new one, all four.
