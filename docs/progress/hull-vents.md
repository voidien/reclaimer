## 2026-12-22: hull vents, grilles and pipe runs (`hull-vents`)
- Three blocks for the look of a hull (the owner's answers on details of 2026-12-22: "Vents and grilles" and "Pipe runs with bends and joints"). None does anything else.
- Hull Vent: a full block with tilted louvres facing you as you set it. Hull Grille: a thin panel of bars for any face, which you see through.
- Hull Pipe: pieces bend and branch as you lay them. A new piece joins the pipe you click and any open end beside it; a wrench opens or shuts the arm it points at. It carries nothing, and says so.
- 4 vents, 8 grilles or 12 pipes for a plate or so in the replicator, and recipes at a crafting table (row n1222k-details).
- Made in code: the four textures (`tools/art/plates/make_plates.py`).
- Tests: `HullDetailGameTests.pipesJoinAsTheyAreLaid`.
- Faults: 7 planted, all caught.
- Client look: vents and grilles in a wall. Pipes: a run along a wall joins into one line, with corners, a branch and open ends.
- Known issues: none.
