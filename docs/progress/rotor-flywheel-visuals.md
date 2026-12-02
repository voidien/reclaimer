## Machines: the rotors turn under Flywheel (2026-12-01)
This is row n1201d-perf-rotor-flywheel on the Running Decisions page; the owner answered "Add Flywheel visuals". It reverses the earlier choice in `docs/design/machines-and-materials.md` that a plain renderer draws the rotor whether Flywheel is on or not.
- **Why:** our `MachineRotorRenderer` replaced Create's `renderSafe`, which draws nothing where Flywheel can draw. So under Flywheel, where Create's own shafts cost the frame nothing, every machine rotor in view was still drawn on the CPU every frame. The perf sweep put that at 3 to 5 µs a machine.
- **What changed:**
  - **New `client/render/MachineRotorVisual`.** It is a subclass of Create's `SingleAxisRotatingVisual`, as Create's own shaft visuals are, and it turns the rotor on the graphics card. The overstress flash and the block-breaking cracks work as they do on Create's shafts. The model runs north to south, so it is turned from south to the machine's axis.
  - **Its light.** Create's visual lights a shaft with the light inside its own block, but a solid machine has none, so the rotor would draw black. This one takes the light outside the machine's brighter end, as the renderer always did. It also asks Flywheel for light changes in the sections of both end blocks as well as its own. So a rotor whose end pokes into the next section still changes when the light there does.
  - **New `client/render/MachineRotorLight`.** It holds that light, and the renderer and the visual both use it:
    - `brighter` takes the more block light of the two ends, and the more sky light, each on its own.
    - `sections` lists the sections the rotor reads, each once.
  - **The model is cut out now** (`"render_type": "minecraft:cutout"` in `machine_rotor.json`). Flywheel bakes a visual's mesh by the render type its model names, and solid when it names none. Most of the axis texture is see-through, and drawn solid those texels came out black. The first client look showed that; it is fixed here. The renderer always drew the model cut out, so it looks the same as before.
  - **All eight machines get the visual beside the renderer**, in `VoidReclaimerClient.machineRotor`: the Electrolyzer, Spinner, Cloud Siphon, Kinetic Drive Base, Quantum Receiver, Solar Tracker, Solar Tracker Mk II and Steam Turbine. By Flywheel's default, the renderer is skipped only where the visual draws. Where Flywheel does not draw, the renderer draws as before:
    - with its backend off (`/flywheel backend flywheel:off`);
    - in a Ponder scene, whose level Flywheel cannot draw in.
  - **Docs.** `docs/design/machines-and-materials.md` says all this. In `docs/debug-commands.md`, the framecost and `perf_solar` lines now say two things:
    - the rotor's renderer line shows only where Flywheel does not draw;
    - the rotor's visual runs on Flywheel's workers, as the propeller's does, and framecost does not time those.
- **Measured** with `/vrclient framecost 300` in `perf_solar` (50 Solar Trackers in view), at the same spot. The headless test client renders in software (Mesa), with frames capped at 120 a second by vsync, so its numbers are software-rendered:

  | Run | Flywheel backend | `render/MachineRotorRenderer` | Ours, mean | Whole frame, mean | The game's drawing, mean |
  |---|---|---|---|---|---|
  | Before (the branch's base, 990a2929c) | `flywheel:indirect` | 146.8 µs mean, 245.0 µs worst, 50 calls a frame (2.9 µs a machine, 1.74% of the frame) | 766.8 µs | 8.45 ms | 5.18 ms |
  | After | `flywheel:indirect` | not run | 599.5 µs | 8.56 ms | 5.91 ms |
  | After | `flywheel:off` | 147.4 µs mean, 50 calls a frame | 669.0 µs | 8.41 ms | 4.77 ms |

  - The renderer's 147 µs is gone from our share of the frame.
  - The whole frame is held at the vsync cap, so it hardly moves.
  - The game's own drawing rose 0.7 ms in the one run after. Software GL runs Flywheel's graphics work (the indirect backend's culling and draw) on the CPU, and that work appears in the game's drawing. Before, Flywheel had nothing of ours in this scene to draw. A real graphics card does that work itself. This is one run each, and these numbers are noisy.
- **Tests:**
  - `MachineRotorLightTest` (unit, 3 tests):
    - each kind of light comes from whichever end has more;
    - a rotor in the middle of a section hears only of that section;
    - a rotor ending at a section's edge also hears of the section past it, to the east, the west and below.
  - `MachineRotorModelTest` (unit, 1 test): the rotor model is cut out.
  - The visual itself runs only in a client, so it has no GameTest. The client look below is its check.
  - Faults: 5 of 5 caught (`tools/fault.py`, unit):
    - The block light taken from the dimmer end (`Math.min`): `eachKindOfLightComesFromWhicheverEndHasMore` failed, expected block 12 and got 3.
    - The sky light taken from one end only: the same test failed with no sky light at all (192).
    - The section of the positive end left out: `aRotorEndingAtASectionsEdgeHearsOfTheSectionPastItToo` failed (the east section missing).
    - The section of the negative end left out: the same test failed (the section below missing).
    - The model's `render_type` line removed: `theRotorIsCutOutSoFlywheelDrawsItsSeeThroughTexelsAsNothing` failed.
  - `./gradlew fastTest` passes, run after merging `origin/main`.
- **Client look:** the test client, in `perf_solar`, Flywheel's backend `flywheel:indirect`. The shots are in `build/client-shots/` of the `reclaimer-w6` worktree.
  - **Before (the base) and after, from the same spot.** The rotors stand on the trackers' tops and turn: two shots 0.4 s apart differ in 5,901 pixels, all over the trackers. They are lit, not black. The cut-out arm shows as an outline, as the renderer draws it, once the model was cut out; before that fix it drew black.
  - **A light change.** A stone roof was put over the trackers after their visuals were made, then taken away. The rotors went darker under it and bright again: a rotor's mean colour went from 36 37 51 to 28 29 40 and back to 37 38 52. With Flywheel off, the renderer drew the roofed rotor at 28 29 39, the same.
  - **Two horizontal trackers** (`axis=x` and `axis=z`) show their rotors on the right faces and turning, with Flywheel on and off.
  - **With `/flywheel backend flywheel:off`**, the renderer draws every rotor again, 50 calls a frame. The backend was put back to `flywheel:indirect` afterwards.
  - The client log has no error from our code.

## Decisions pending (for the owner)
- (n1201f-da-rotor-visual-untimed) **`/vrclient framecost` does not time the rotor's visual.** I decided this alone, as a debug aid.
  - Why: the visual runs on Flywheel's worker threads, which framecost does not time. The propeller's visual is the same.
  - What you see: with Flywheel on, the rotor renderer's line is listed under the covered paths that did not run. With Flywheel off, the line times the renderer as before.
  - To undo: add a probe on the visual's update and tick. That probe would have to be safe to call from several threads.

## Ideas for the owner
- (n1201f-framecost-flywheel-backend) **Name Flywheel's backend in the framecost report's header.**
  - The header already lists which performance mods are loaded.
  - Machine rotors, the propeller and Create's own kinetics cost the CPU only when Flywheel is off. A report sent without the backend can't be read correctly.
  - It would be one read-only line (`BackendManager.currentBackend()`).
