## The truss line is a Ponder scene (2026-11-23, truss-scene)
**Asked by:** the owner's answer on the Running page, 2026-11-23, row `n1123j-truss-scene`: "Build it: a scene with the two belts and one pipe feeding the three Spouts" (a change from the recommended option, which was Later).

**Why:** the satellite line has a scene since this morning. The truss line is a different shape, and the playtest's fifth and sixth legs (`playtest-truss-line`, `playtest-after-lattice`) worked it out from the recipe and then met four things nothing said: it does not fit on the Frames' belt, its Spouts run dry every few trusses, an empty Deployer or Spout holds the belt, and a pipe laid over a Solar Tracker stops the machines that tracker turns.

**Built:**
- A second scene on the Dyson Shell Truss Module, "Making Dyson Shell Truss Modules on Two Belts" (`MachineScenes.trussLine`, structure `truss_line`, 18 long and 7 deep, drawn small like the payload line's).
- **The truss belt:** 15 stations over a belt 17 long: Deployer, Deployer, Spout, Solar Tracker, Press, three times, with a tracker at the head and a funnel over the end against a Scaffold block standing for the launch ring. The three rounds are outlined in green, blue and green.
- **The Frame belt** in front, five blocks nearer the camera: the one-pass line of six stations with a tracker at its head, ending on a Depot. A click mark shows a Frame put on the truss belt's start.
- **The Coolant feed** behind and one block up: a Fluid Tank, a Mechanical Pump with its cogwheel and a tracker of its own, and a pipe run with a branch down into each Spout. No pipe stands over a tracker; the three trackers in the row are outlined in red while the scene says why.
- Seven lines of words: why two belts; what a round is; that Frames are clicked onto the truss belt's start; that an empty Deployer or Spout holds the belt and a Spout holds one bucket; that one pump feeds the three Spouts from a tank a bucket fills; that a pipe goes beside the trackers and never over one; and the funnel against the ring.
- `tools/ponder_structures.py` has the structure and a small `pipe(*sides)` for a Fluid Pipe joined on named sides. `docs/ponder-catalog.md`; `docs/design/machines-and-materials.md`, "Ponder scenes".

**Tests:** `PonderCatalogTest` (the scene and its structure are listed). The words are data, written by `./gradlew runData`.

Client look: `/ponder` on the Dyson Shell Truss Module, then D for the second scene. All seven lines come in turn and none is cut (the fifth's box reaches the right edge of a 1280-wide window, as the payload line's does). The first layout was wrong and was turned round after the look: Ponder's camera looks from the low z side, so the Frame belt I had put "in front" at a higher z was hidden behind the truss line, and the pipe ran across the stations' faces. Now the Frame belt stands five blocks nearer the camera with its Depot at its end, the truss belt behind it, and the pipe behind and above that, with a copper bend down into each Spout; the tank, the pump, its cogwheel and its tracker show at the belt's start, and the red outline is on each tracker in the row while the sixth line shows.

**Defaults taken alone (on the Running page, `n1123k-scene-choices`):**
- Nothing rides the belts and no fluid moves: the scene shows where things stand and says what to do, as the payload line's does.
- The Frames cross by hand (a Depot, then a click), as in the playtest; the scene does not join the two belts.
- The feed starts at a Fluid Tank filled by bucket, which leans on `tank-bucket` of the same day; the playtest used an Item Drain.
- No numbers for how long a Spout lasts or what a tracker loses: the amounts are recipe and config values.

**Known issues:** none.

- Closes: n1123j-truss-scene
