## CC item 5: a data core or a log shard is a disk in a CC disk drive (2026-11-13)
The CC track's item 5 (owner-approved 2026-11-08): wreck data cores and log shards as disks, a wreck's logs read as read-only files. It is also the carrier the earlier AIs' programs (item 11) will ride on, by the owner's answer of 2026-11-11.

- **`compat/cc/ArchiveMedia`** (new): CC's `IMedia` as a `MediaCapability` item capability on the data core and the log shard, registered only when CC is loaded (`CCCompat.Sources.registerCapabilities`). The label is the item's name; `createDataMount` gives a `TextMount` of `ArchiveDisk.files(level, stack)`.
- **`relic/ArchiveDisk`** (new, no CC class): the disk's files as plain text. `README.txt` first, then `log-NN.txt` for each log of the stack's `relic_kind` that the world's archive has decoded (`Archives.logs` and `Archive.count`), each the log's title, a blank line and its text, as the Journal reads them (`Milestones.logTitle` and `logText`). A carrier with no kind, or of a kind with no logs, gets the README alone, saying it carries no logs.
- **`compat/cc/TextMount`** and **`BytesChannel`** (new): a read-only flat mount in memory over bytes it copied at the start, so a computer reading on its own thread never reaches back into the game. Writes are refused by the channel.
- Tests: `ArchiveDiskTest` and `BytesChannelTest` (unit), and `CCDataDiskGameTests.aDataCoreInADiskDriveIsADiskOfTheLogsTheWorldHasDecoded`, which uses CC's own disk drive block, hands a recording stand-in computer the mount the drive makes, and reads the files: a core of the ship kind with two logs decoded, a log decoded since (seen after reinsertion only), a shard of another kind, an empty archive, a core with no kind, the label, and a write refused. Mutation checks, each caught by the GameTest: the log-order filter, the kind filter, a channel that takes writes, and the shard left out of the capability registration.
- Docs: `docs/CC_PERIPHERALS.md` ("Data cores and log shards as disks"), the item's line in `docs/design/ships-and-stations.md`.

### Decisions pending (for the owner; defaults taken alone)
- **A disk shows only the logs the world has decoded**, not the logs the carrier would give when decoded. A core read in a drive never spoils its logs: decoding at a Monolith is still what unlocks them. The other way: show every log of the kind on the disk (the carrier is then a spoiler and decoding is only for the Journal), or only the next log to come.
- **The disk is as the archive stood when it went into the drive**, not live: the mount is a snapshot because a computer reads off the server thread. The other way: a live mount that asks the archive on each read (needs a thread-safe archive read).
- **Any core or shard is accepted by the drive**, a bare one (no kind, from the creative tab) as well, with a README that says it carries no logs. The other way: only carriers with a kind are disks.
- **No file names the kind or the log's id**, only the order (`log-01.txt`), so no player-visible text says the story's kind ids. The other way: put the kind and the milestone id in the README for scripts to key on (item 11 may want that).

### Ideas for the owner
- Item 11's old programs can sit on the same disk as extra files (`/startup.lua`, `/programs/dock.lua`) once the first is written; a core of the ship kind would carry the docking autopilot, a core of the mind kind the orbit keeper.
- A pocket computer's `disk` is not touched here; the disk drive is the whole of it.
