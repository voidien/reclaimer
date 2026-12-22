## Bodies: the Diver's rigs (2026-12-22, `diver-rig`)

- **What it is:** the Diver, a deep-sea diving suit for a size class of scale 0.68 (0.41 x 1.22 blocks), as rig files for both marks: model, texture, paint layer, animations and `body_rigs/diver_mk1.json` (salvaged) and `diver_mk2.json` (clean). Files only: no chassis, size class or renderer points at them yet. Branched from `models-entities`.
- **Made by the model kit** from `tools/art/models/specs/entity/`: `_diver_page.js` is the approved page model without its packs (563 cubes compared with the page's, none different), `_diver.js` turns it into a rig, `_diver_moves.js` holds the moves.
- **Moves:** idle, a longer idle (it knocks on its side window, looks over its shoulder, stamps a boot), walk, run, flight forward, back and to each side, braking, out of power, and a working layer that moves the arms only. The boots are placed on the ground and the legs worked out from them, at 4.317 and 5.612 blocks a second. The air line and tanks follow late; the hatch's wheel clicks round.
- **The kit gained** `coat` on a cube (the paint layer) and `rig` in a spec (the `body_rigs` file); both are in `HOWTO.md` and `selftest.js`.
- **The mount audit** (`BodyRigMountsTest`) now measures a module along the way its mount is turned and between the middles of two modules; the salvaged Diver's pairs may differ more, as its halves come from two suits.
- **Tests:** the four rig tests cover both marks, and `DiverRigTest` holds the boots to the ground, every loop to its seam, the working layer to the arms and the paint to its plates. Each seen to fail (`tools/fault.py`, on the Mk I): a walk that takes too long (its boots slide), an idle whose hips start turned (a boot wanders, and the move jumps at its seam), a working layer that moves the chest, a paint layer in colour; and a leg no socket hides. The kit's own test: 8 of 8 faults in the paint layer and the body file caught.
- Client look: the Mk II standing on the arena floor from the front, the side, above and three quarters, twice some seconds apart. Not seen in a client: the Mk I, walking, running, flying, the tool swing and the paint layer (contact sheets only); the shell's own PR looks at them.
- **Known issues:** none in the game, as nothing uses the files.
- **Left:** a chassis, size class and items for the Diver; the renderer drawing `paint` (`rig-paint`); the four packs, with a rule that hides the hatch, wheel and air line under one. The rig has 33 or 34 bones and the packs add about 24, so all four in one file would pass the 56 the task set. The knight's lane changed the same kit lines: this version also takes its `rig` function and its texels' `coat`, so keep this one when the two meet.

## Decisions pending (for the owner)

- (n1222y-q-diver-walk-speed) The Diver walks and runs at a player's usual speeds, which on such short legs is a quick patter of about six steps a second. A size class pace of about 0.7 would make it a slow, heavy waddle. Built: the usual speeds. Recommended: 0.7, set when the Diver gets its size class, with the walk made again for it.
- (n1222y-q-diver-paint-plates) Paint covers the barrel, the cuffs, the shins and the back of the helmet: about 20% of what is seen on the clean suit and 15% on the salvaged one, where rust shows through. Recommended: keep.
- (n1222y-q-diver-socket-names) The Diver's sections are named suit, helmet, left and right arm, leg and tank, and pack. Saves will hold these names once it has a chassis. Recommended: keep.
- (n1222y-q-diver-core-shows) With the helmet off, the lit core stays on its neck, so the body never looks dead. Recommended: keep.
- (n1222y-q-diver-both-arms-work) A working tool moves both arms by turns, since either mitt may hold it, so with one tool the empty mitt moves too. Recommended: keep until a look in the game.
- (n1222y-da-kit-coat-and-rig) The model kit can write a paint layer and a body's rig file from a spec. Recommended: keep.
