## 2026-12-23: The hull plates are drawn in code (`code-art-plates`)
- Light Alloy, the Hull Plate and its paints, hazard stripes, Armored Plate and the Wired Hull Plate were made from Retro Diffusion takes, their light and dark laid along our own metals. Code draws them now (the owner's answer n1222k-rd-shading: "Draw the plates in code too", "If they look better keep").
- Crisper bevels, a bolt in each corner, soft wear at the lower edge. Armored Plate has a second step and big studs; black paint is a little lighter than the painter's own, so its bolts show. The wired plate's cable is held by copper clips, and its ends show the cable in a copper socket.
- The painters are in `tools/art/plates/looks.py`. The takes are gone from the repo (`tools/art/plates/takes/`, in git's history).
- Same names, sizes and places: no model, recipe or save changes.
- Tests: `make_plates.py --check` (in `tools/verify.sh`) compares the files.
- Client look: a wall of all eight plates and the wired one, near and far, on 2026-12-23. The seams meet and no block stands out.
- Known issues: none.

Decisions pending (for the owner):
- n1223a-code-plates: the new plates beside the old. Taken: the new ones, all eight, with the wired plate.
