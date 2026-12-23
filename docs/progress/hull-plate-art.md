## 2026-12-22: the hull plates have their new art (`hull-plate-art`)
- Light Alloy is smooth and pale, the Hull Plate is riveted grey steel, the Armored Plate is dark iron with a copper band. The five paints are the same riveted plate painted over: plum, teal, warm white, near-black, and slanting yellow and black stripes. The Wired Hull Plate is a Hull Plate with a cyan cable set into its sides and a copper socket on its top and foot (the owner's answers n1222b-q-look and n1222b-q-paints, and their yes at the briefing of 2026-12-22 to use the art run now).
- The art comes from the owner's Retro Diffusion run of 2026-12-22: the picked takes are kept in `tools/art/plates/takes/`, and `tools/art/plates/make_plates.py` draws the textures from their light and dark in our own colour ramps. Another look is other ramps there and one run; `--sheet OUT.png` draws them all to look at.
- `ASSETS.md` marks these files "RD art (plate script)", so a run for placeholders leaves them alone.
- The cracks of worn plates are unchanged: they are drawn over whatever plate is there.
- Tests: `tools/verify.sh` runs `make_plates.py --check` with the art tools' tests; it fails when a plate texture is not what the script makes.
- Known issues: none.
