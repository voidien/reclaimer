## Debug: framecost names Flywheel's backend (2026-12-02)
From row(s): n1201f-framecost-flywheel-backend (the owner's Build it on the Running page, 2026-12-02)
- Closes: n1201f-framecost-flywheel-backend
- **What changed:** the head of the `/vrclient framecost` report file now has a line naming Flywheel's backend, under "Performance mods loaded". It is read when the report is written, from Flywheel's own API: `BackendManager.currentBackend()`, named by `Backend.REGISTRY.getId`, and `BackendManager.isBackendOn()`. No Flywheel code is copied.
  - With a backend that draws (`flywheel:indirect`, `flywheel:instancing`), the line says the machine rotors, the propeller and Create's kinetics are drawn by Flywheel's visuals on its own threads, which framecost does not time. It also gives `/flywheel backend flywheel:off` as the way to time their renderers.
  - With `flywheel:off`, it says their renderers draw them on the client's thread, and are timed.
  - "Not loaded" is decided by Flywheel's API classes being absent (a `LinkageError`), not by `ModList.isLoaded("flywheel")`. Two reasons: Flywheel is nested inside Create's jar, and the mod list is already wrong about Sodium in this same header (below). In practice Create requires Flywheel, so this case should not happen.
  - The wording is a pure function, `FrameCost.flywheelLine(backend, on)`, so it is unit tested. The Flywheel read is in `client/debug/FrameCostClient.flywheelLine()`.
  - `docs/debug-commands.md`'s framecost row lists the new line.
- **The Sodium line (n1201f-framecost-sodium-line), looked at but not fixed:** it is the line just above the new one, not the same line, so it is left alone here.
  - The cause is not found. The w12 test client's log lists "Sodium 0.8.13+mc1.21.1 (sodium)" in FML's discovery list, after a JarJar warning ("Attempted to select a dependency jar for JarJar which was passed in as source: sodium"). Its report the same day still read "Performance mods loaded: modernfix, ferritecore, immediatelyfast".
  - Sodium 0.8.13's NeoForge jar is an outer jar with modId `sodium` (72 classes, its own mixins) that nests `net.caffeinemc.sodium-neoforge-0.8.13+mc1.21.1-mod.jar`, which also declares modId `sodium`. A dev run gets the outer jar from Gradle and the inner one through JarJar. The discovery list is not proof that `ModList` holds the mod at run time.
  - A fix would test for a Sodium class (as the Flywheel line now does) or log `ModList.get().getMods()` once in a client to see what is there. An idea below.
- **Tests:** `FrameCostTest.theFlywheelLineNamesTheBackendAndSaysWhetherItsRotorsAreTimed` (unit): a drawing backend is named and says its rotors are not timed and how to time them; `flywheel:off` says they are timed; "not loaded" never says "not timed". The Flywheel read itself runs only in a client, so it has no GameTest; the client look is its check. `./gradlew fastTest` passes, run after merging `origin/main`.
- **Faults: 4 of 4 caught** (`tools/fault.py`, unit), each failing the new test:
  - on and off swapped (`return !on`): `flywheel:indirect` came out as "(off: ...".
  - the "not loaded" line saying "drawn by Flywheel, not timed here": the test's `assertFalse` on "not timed".
  - the backend's id left out of the drawing line: it read "Flywheel backend: (machine rotors...".
  - the `/flywheel backend flywheel:off` hint dropped: "says how to time the renderers" failed.
- **Client look:** the test client in this worktree (`vrtest`, deep space), three `/vrclient framecost 60` runs, the report files in `run/logs/` here:
  - Flywheel on (`framecost-2026-12-02_17.00.26.txt`): "Flywheel backend: flywheel:indirect (machine rotors, the propeller and Create's kinetics are drawn by Flywheel's visuals on its own threads, not timed here; /flywheel backend flywheel:off to time their renderers)", under the performance mods line.
  - After `/flywheel backend flywheel:off` (`framecost-2026-12-02_17.00.44.txt`): "Flywheel backend: flywheel:off (off: machine rotors, the propeller and Create's kinetics are drawn by their renderers, timed here)".
  - Put back with `/flywheel backend flywheel:indirect`: the third report reads `flywheel:indirect` again. The client log has no error from our code.
  - The same runs read "Performance mods loaded: modernfix, ferritecore, immediatelyfast", with Sodium in the game: n1201f-framecost-sodium-line seen again.

## Decisions pending (for the owner)
- (n1202h-da-flywheel-line-file-only) **The Flywheel backend line goes in the report file's head only, not in chat.** I decided this alone (a debug aid's wording and layout).
  - Why: the file is what gets sent, and the header already lists the performance mods there. Chat keeps its heading and ten rows as before.
  - To undo: add the same line to the chat lines in `FrameCostClient.report`.
- (n1202h-da-flywheel-line-wording) **The Flywheel line's wording says whether the rotors are timed under the backend**, not just the backend's id. I decided this alone (wording).
  - Why: a report reader sees at once why `render/MachineRotorRenderer` is under the paths that did not run, and how to time it.
  - To undo: keep only "Flywheel backend: ID" in `FrameCost.flywheelLine`.

## Ideas for the owner
- (n1202h-framecost-sodium-by-class) **Tell the performance mods in the framecost header by a class of theirs, not by the mod list.** The mod list says Sodium is not loaded when it is (n1201f-framecost-sodium-line), so a report sent from a Sodium game misleads. A `Class.forName` check on a Sodium API class, as the Flywheel line now does with a `LinkageError`, does not depend on how a nested jar was picked. First, one client run that logs `ModList.get().getMods()` would say what the list really holds.
