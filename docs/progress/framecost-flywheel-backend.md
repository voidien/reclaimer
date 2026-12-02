## Debug: framecost names Flywheel's backend (2026-12-02)
From row(s): n1201f-framecost-flywheel-backend (the owner's Build it on the Running page, 2026-12-02)
- Closes: n1201f-framecost-flywheel-backend
- **What changed:** the head of the `/vrclient framecost` report file now has a line naming Flywheel's backend, under "Performance mods loaded". It comes from Flywheel's own API: `BackendManager.currentBackend()`, named by `Backend.REGISTRY.getId`, and `BackendManager.isBackendOn()`. No Flywheel code is copied.
  - It is read twice: when the measurement starts (in `FrameCostClient.begin`, carried to the report by its callback) and when the report is written. If the two differ, the line names both ("flywheel:indirect at the run's start, flywheel:off at its end (switched during the run, ...)"). Otherwise it says "..., at the run's start and end".
  - Framecost times only our own code, so the line never says Create's kinetics are timed. With `flywheel:off` or Flywheel not loaded: "our machine rotors and the propeller are drawn by their renderers, timed here; Create's own kinetics count only in the whole frame".
  - With a backend that draws (`flywheel:indirect`, `flywheel:instancing`): "where Flywheel draws them, our machine rotors and the propeller's blades are drawn by its visuals: their draw calls count in the frame's whole time, not as a path here; /flywheel backend flywheel:off to time our renderers". Two hedges are in that wording:
    - Flywheel's draw calls and uploads run on the client's render thread inside Flywheel's own hooks, not on its workers. The machine rotor's visual turns it on the graphics card with no update each frame. So their cost is in the frame's whole time, just in no path of ours.
    - "Where Flywheel draws them": `render/MachineRotorRenderer` still draws, and is timed, where Flywheel cannot draw (a level it does not support, a Ponder scene). The propeller's renderer is registered with `skipVanillaRender(false)`, so its path runs and is timed under Flywheel too; only its blades move to the visual.
  - "Not loaded" is decided by Flywheel's API classes being absent (a `LinkageError`), not by `ModList.isLoaded("flywheel")`. Two reasons: Flywheel is nested inside Create's jar, and the mod list is already wrong about Sodium in this same header (below). In practice Create requires Flywheel, so this case should not happen.
  - The head's two lines (the performance mods, then Flywheel's) come from a pure helper, `FrameCost.drawnBy(loaded, atStart, atEnd)`, with the wording in `FrameCost.flywheelLine(atStart, atEnd)` and the reading as a `FrameCost.FlywheelBackend(id, on)`. `FrameCostClient.scene()` passes in what it reads (`flywheelBackend()`).
  - `docs/debug-commands.md`'s framecost row lists the new line. Its older sentence "not Flywheel's workers (the propeller's and the machine rotors' visuals)" now says only our own code on the client's thread is timed: not Create's renderers, and not Flywheel's visuals, whose draw calls run on the client's thread and count in the whole frame but in no path.
- **The Sodium line (n1201f-framecost-sodium-line), looked at but not fixed:** it is the line just above the new one, not the same line, so it is left alone here.
  - The cause is not found. The w12 test client's log lists "Sodium 0.8.13+mc1.21.1 (sodium)" in FML's discovery list, after a JarJar warning ("Attempted to select a dependency jar for JarJar which was passed in as source: sodium"). Its report the same day still read "Performance mods loaded: modernfix, ferritecore, immediatelyfast".
  - Sodium 0.8.13's NeoForge jar is an outer jar with modId `sodium` (72 classes, its own mixins) that nests `net.caffeinemc.sodium-neoforge-0.8.13+mc1.21.1-mod.jar`, which also declares modId `sodium`. A dev run gets the outer jar from Gradle and the inner one through JarJar. The discovery list is not proof that `ModList` holds the mod at run time.
  - A fix would test for a Sodium class (as the Flywheel line now does) or log `ModList.get().getMods()` once in a client to see what is there. An idea below.
- **Tests:** in `FrameCostTest` (unit), all three green; `./gradlew fastTest` passes, run after merging `origin/main`.
  - `theFlywheelLineNamesTheBackendAndSaysWhetherItsRotorsAreTimed`: a drawing backend is named and says "where Flywheel draws them", that the cost counts in the frame's whole time, never "own threads", and how to time our renderers. `flywheel:off` says they are timed. "Not loaded" never says "not timed". No line says Create's kinetics are timed here.
  - `aBackendSwitchedDuringTheRunNamesBothEnds`: a switch names the start's backend first and the end's second, also from "not loaded".
  - `theHeadSaysWhatDrawsTheFrameBesidesUs`: `drawnBy` gives the mods line, then the Flywheel line built from the start's and the end's readings, in that order; no mods reads "none".
  - **Not covered by a test:** the wiring in `FrameCostClient`, the client-only class that reads Flywheel (that `scene()` adds `drawnBy`'s lines, that `begin` reads the backend before the run and hands it to the report). It runs only in a client, so it has no GameTest and no fault; the client look is its only check.
- **Faults: 8 of 8 caught** (`tools/fault.py`, unit, `FrameCost.java`; each failure read):
  - the off line saying "and Create's kinetics too, timed here": "only our own code is timed, never Create's".
  - the drawing line saying "drawn on its own threads, not timed here": "the visuals' cost is in the frame, not free".
  - the "where Flywheel draws them" hedge dropped: "the rotors' renderer still draws where Flywheel cannot".
  - the switch check made `if (false)`: `aBackendSwitchedDuringTheRunNamesBothEnds` got "flywheel:off, at the run's start and end".
  - start and end swapped in the switched line: it read "flywheel:off at the run's start, flywheel:indirect at its end".
  - `drawnBy` leaving out the Flywheel line, and `drawnBy` passing the end's reading as the start's: `theHeadSaysWhatDrawsTheFrameBesidesUs`, "the mods, then Flywheel's backend at the start and the end, in that order".
  - on and off swapped (`!atEnd.on()`): the indirect line lost "where Flywheel draws them".
- **Client look:** the test client in this worktree (`vrtest`, deep space), after the fixes, report files in `run/logs/` here:
  - Flywheel on, `/vrclient framecost 60` (`framecost-2026-12-02_17.10.51.txt`): "Flywheel backend: flywheel:indirect, at the run's start and end (where Flywheel draws them, our machine rotors and the propeller's blades are drawn by its visuals: their draw calls count in the frame's whole time, not as a path here; /flywheel backend flywheel:off to time our renderers)", under the performance mods line.
  - `/vrclient framecost 600`, then `/flywheel backend flywheel:off` straight after (`framecost-2026-12-02_17.14.09.txt`): "Flywheel backend: flywheel:indirect at the run's start, flywheel:off at its end (switched during the run, so the rows of our machine rotors and the propeller cover only part of it)". This is the check of the wiring that reads the backend at the start.
  - Then `/vrclient framecost 60` under off (`framecost-2026-12-02_17.14.10.txt`): "Flywheel backend: flywheel:off, at the run's start and end (off: our machine rotors and the propeller are drawn by their renderers, timed here; Create's own kinetics count only in the whole frame)".
  - Put back with `/flywheel backend flywheel:indirect`. The client log has no error naming framecost or Flywheel.
  - The same runs read "Performance mods loaded: modernfix, ferritecore, immediatelyfast", with Sodium in the game: n1201f-framecost-sodium-line seen again.
  - (An earlier look, before the fixes, at 17.00.26 and 17.00.44, showed the first wording, which said Create's kinetics were timed under off and Flywheel's visuals ran on its own threads.)

## Decisions pending (for the owner)
- (n1202h-da-flywheel-line-file-only) **The Flywheel backend line goes in the report file's head only, not in chat.** I decided this alone (a debug aid's wording and layout).
  - Why: the file is what gets sent, and the header already lists the performance mods there. Chat keeps its heading and ten rows as before.
  - To undo: add the same line to the chat lines in `FrameCostClient.report`.
- (n1202h-da-flywheel-line-wording) **The Flywheel line's wording says whether the rotors are timed under the backend**, not just the backend's id. I decided this alone (wording).
  - Why: a report reader sees at once why `render/MachineRotorRenderer` is under the paths that did not run, and how to time it.
  - To undo: keep only "Flywheel backend: ID" in `FrameCost.flywheelLine`.
- (n1202h-da-flywheel-line-start-end) **The backend is read at the run's start and its end, and a switch names both.** I decided this alone (a debug aid's wording).
  - Why: read only at the end, a report run while someone switched backends (the client look's own steps do) named the wrong backend for most of its frames.
  - To undo: read it only in `scene()` and drop the switched wording from `FrameCost.flywheelLine`.

## Ideas for the owner
- (n1202h-framecost-sodium-by-class) **Tell the performance mods in the framecost header by a class of theirs, not by the mod list.** The mod list says Sodium is not loaded when it is (n1201f-framecost-sodium-line), so a report sent from a Sodium game misleads. A `Class.forName` check on a Sodium API class, as the Flywheel line now does with a `LinkageError`, does not depend on how a nested jar was picked. First, one client run that logs `ModList.get().getMods()` would say what the list really holds.
