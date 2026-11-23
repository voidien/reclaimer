## The data-core disk tests read their counts from `FoundScripts` (2026-11-23, `disk-test-counts`)
Built from the owner's answer of 2026-11-23 on the Running page: idea `t1122b-disk-test-counts`, "Build it (recommended)".

`CCDataDiskGameTests` said by hand how many files a disk of three logs lists (8, then 9, and 10 now), what the README's `Programs saved: N of M` reads and the whole file list after four logs, so every new found script on the ship kind broke two tests that had nothing to do with it, and only the full GameTest run in `verify.sh` showed it (a fault run of the new test does not).

- **The change.** Two helpers in `CCDataDiskGameTests`: `programsAfter(level, kind, logs)` (the scripts `FoundScripts` holds for the kind that come with one of the first `logs` logs, in the order the disk lists them: by log, then name) and `filesAfter(level, kind, logs)` (the README, `log-01.txt` to `log-NN.txt`, then those programs). The two tests now compare the disk's listing to that: the core of two ship logs (`filesAfter(SHIP, 2)`, and unchanged under the computer while the archive grows), the core put back after a third log (`filesAfter(SHIP, 3)`), a mind shard (`filesAfter(MIND, 1)`), the first three logs' programs, the whole list after four, and `Programs saved: N of M` with N from `programsAfter` and M from `FoundScripts` as before. The content checks (`shelter.lua` starts with `-- shelter`, and so on) stay, since they read what a file holds, not how many there are.
- **What they still check.** The shape the rule fixes, written out by hand: the README first and the logs in order (`README.txt`, `log-01.txt`, `log-02.txt` ...) before any program, a log or a program shown only once its log is decoded (the third log's programs are not on a disk of two), a disk of one kind holding none of another's, the README's two counts. The numbers and names of the programs come from the data folder, so a script added to a kind (or removed) changes the expected list and not the test.
- **Shown by running it.** With a new script `ship/3/zz-extra.lua` put into the data folder (and removed again afterwards), both tests still pass. See below.

Seen to fail (`tools/fault.py`, 2026-11-23): the baseline run of both tests was green first (the change is in the tests, so that run is the check that they pass), and then the faults are in the disk, `ArchiveDisk`.
- The last decoded log's programs left off the disk (`ArchiveDisk` counts `script.order() < archive.count(kind)`, not `<=`): both tests fail, "the core's files are [README.txt, log-01.txt, log-02.txt, short.lua, the-count.lua], not [...]" with the furnaces and stoke programs of the second log in the expected list.
- Every kind's scripts shown on a disk of one kind (`FoundScripts.all(manager)` for `FoundScripts.of(..., kind)`): both fail, the ship disk listing the mind kind's `advisory.lua` and `roll-call.lua`.
- The README's "Programs saved" taking the total for the count saved (`scriptTotal` twice): `anOldProgramShowsOnTheDiskWithItsLog` fails, "the README reads: Data Core ...".
- 3 of 3 caught. And the point of the change: with a new script `ship/3/zz-extra.lua` put into the data folder (and taken out again), both tests pass (`GT EXIT 0`); the old ones named ten files by hand and so would not have.

Client look: not applicable, a GameTest and a data-driven listing; the disk is read by a computer, not shown to a player.

- Closes: t1122b-disk-test-counts
