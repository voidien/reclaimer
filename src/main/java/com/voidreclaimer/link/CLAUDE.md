# Remote control (`link`)

Read `docs/design/plans.md` ("Remote control") and `docs/design/replicator-and-tools.md` first. A body, its items and its shells are saved in several places at once, so most bugs here are save order. The rules reviews caught being broken:

- **The player file and a chunk save at different times.** So anything moving items between the player and a body in the world can lose them or double them in a crash. Put them in the crash-safe copy first (a shell's snapshot, so its outbox), then end the old holder. For that reason `Replicator.leftBy` computes without changing anything, and `Replicator.settle` ends the job.
- **`saveAll` does not save a shell.** `HomeBody` keeps the raw tag, not a parsed record: `BodySnapshot.load` refuses what it can't read, and a throwing attachment read is lost. `BodySnapshot.take` comes before the teleport, or a drop lands at the shell.
- **`getDataStorage().save()` only queues** the write to an IO worker. `Links.saveLevelDataNow` waits for it.
- **Prove it across a crash.** A change to items or save order gets a restart-test pair (`<name>BeforeRestart` and `<name>AfterRestart`, run with `tools/restart-test.sh`; the `gametest` skill). Read an existing pair first, such as `aShellsQueuedItemsOutliveACrash`. `TestPlayers.rejoin` is a clean logout, not a crash. A test player needs `player.hasChangedDimension()` after a teleport, or vanilla leaves it invulnerable.
- **`HostRole` and `ShellOrder` are fixed sets** (`CLAUDE.md`). An unknown saved value reads as a shell and a hold, so a body is never lost.
- **The list's place for a dormant shell is as old as the last level save** (`Links.seen`, from `Outboxes`). A shell in a hold or pushed can be far from it. Note a shell (`Links.note`) before reading reach from its entry, as `hop` does.
- **A far menu (`FarMenus`) looks its block up through itself,** never `player.level()`: the machine can be in another level, or not near. It has no body slots, and `clicked` and `quickMoveStack` do nothing, so no item moves to or from the body; a button may act. Its `stillValid` reads the network (`Signal.fromBody`) once a second.
