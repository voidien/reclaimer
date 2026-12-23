## 2026-12-23: every icon that was a placeholder is drawn in code (`code-art-icons`)
- 82 item icons and the 5 dust icons are drawn by `tools/art/faces/make_icons.py`, with the paint box of the block faces and a dark line round each (the owner, 2026-12-22: art by code first, icons too). A module's icon shows the thing itself, not a coloured square.
- `tools/verify.sh` runs `make_icons.py --check`.
- The asset list has no placeholder left. Two kinds of row were wrong and are put right: the module models of the October run were finished art, and the scripts' HUD panel, core mark and holo pictures are good as they are.
- The dust icons keep their four different outlines, which tell them apart without their colour.
- Client look: 82 icons in item frames, none blank or missing.

## Decisions pending (for the owner)
- **n1222k-code-art-icons:** the placeholder icons are replaced at once; tick any that should look different.
