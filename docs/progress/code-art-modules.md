## 2026-12-23: the first modules and the Spinner are drawn in code (`code-art-modules`)
- The 13 body modules an art service had made come from the model kit now, as the other 45 do: the Core Mk I and II, the four Solar Cores, the Dust Sensor, the Matter Harvester, the Mechanical Drill, the Nanite Swarm, the Salvage Tool and both Storage Pods. Same places on the body, same names, nothing else changed.
- The Solar Cores were one model four times. Each mark has its own shape: one patched sail, two wings, a fan of five, a flower of eight.
- The Cores read as a family: one gear, two, then the three and four of the later marks. The Mk I parts are rusty and patched, the later ones clean.
- The Salvage Tool is a toothed cutting wheel, so it can't be taken for the Heavy one's arc. Storage Mk I is one barrel, Mk II two.
- The Spinner's side shows thread wound on a brass spool, its end the shaft's hole. Both are in `tools/art/faces/make_faces.py`.
- With these, no picture or model an art service made is left in the mod but the Colossus's (`docs/art/ASSETS.md`).
- Tests: `test_models.js` holds the 13 to their specs; `truth.js` loaded all of them in GeckoLib, no quad apart; `make_faces.py --check`.
- Looked at on both marks of the Drone, the Diver and the knight, drawn from the game's files.
- Client look: all three bodies in the arena with these modules on (each Solar Core, both Cores, the tools, the pods), and the Spinner lying each way, on 2026-12-23.
- Known issues: none. Their idle animations (gears that turn) are in the files and are not played: no module plays its own today.

Decisions pending (for the owner):
- n1223b-code-modules: the 13 modules and the Spinner redrawn in code. Default: all of them, one shape a Solar Core.
- n1223b-idea-module-idles: play the modules' own small movements in the game (gears turn, feelers sway, sails follow). Default: not built.
