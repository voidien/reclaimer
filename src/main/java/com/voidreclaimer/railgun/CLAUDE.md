# The Cargo Railgun (`railgun`)

Read `docs/design/ships-and-stations.md` (the Probe Launcher and the Cargo Railgun) first. A crate in flight is items in no chunk, so every change here is a save-order change. The rules a review caught being broken (#478, #484):

- **Never drop a row that vouches for chunk or entity data in `LevelEvent.Save`.**
  - `getDataStorage().save()` only queues the write to an IO worker.
  - Autosave skips chunks saved in the last 10 s.
  - In singleplayer, Esc saves and then pauses the rolling save.

  A Catcher keeps the ids of the flights it caught in its own NBT, so the stacks and the id share one chunk write.
- **An entity reaches the disk only at an autosave or a chunk unload.** So stacks moved out of a chunk into a new crate (`RailgunEnd.spill`) travel as a due row with a fixed id (`RailgunFlights`).
- **`addFreshEntity` can be refused** by a cancelled `EntityJoinLevelEvent`. `CargoCrate.make` returns whether it joined, and the flight stays unfinished if it didn't.
- **`isPositionEntityTicking` goes true before the entities load.** Check `level.areEntitiesLoaded` too.
- **A flight read back from the disk arrives again** (its `doneAt` isn't saved). `CargoCrate.make` returns the crate of its id if one is there, and `arrive` looks for that crate before a Catcher takes it, so a crate that came down isn't caught too.
- **Restart tests cover each case:** a crate in flight, caught, spilled, not doubled, and one that crashed beside a Catcher charged since (`aCrateInFlightOutlivesACrash` and the rest, all in CI's restart list). A change here adds a pair or extends one (the `gametest` skill). `probe/ProbeFlights` follows the same rules.
