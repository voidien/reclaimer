## A real computer runs an old program from a data core in a real disk drive
The CC track's list (`docs/approved-ideas.md`, n1113v, the owner's answers of 2026-11-14) says the real-computer GameTests extend "plus one through a real disk drive and data core". `CCDataDiskGameTests` read the disk through a recording stand-in; this is the real thing, test only.

`CCDataDiskGameTests.aRealComputerRunsAnOldProgramFromADataCoreInARealDiskDrive`: a CC Computer block beside a CC Disk Drive that holds a data core of the GameTest pack's `probe` kind, with two of its logs decoded (so its program, saved with log 2, is on the disk). The computer's `startup.lua` finds the drive by its type, asks for its mount path with `disk.getMountPath` (the drive mounts a disk when a computer asks, as the stand-in test notes), and runs `<path>/probe` through the shell with the terminal in a window; the test reads the window from `out.txt` and wants exactly `probe`. So the file the archive makes, the mount the drive gives a real computer and CC's shell all work together. The Computer and Disk Drive helpers are written out in the test (the real-computer ones are private to `CCRealComputerGameTests`, which the Omen is editing).

Faults (`tools/fault.py`, 2 of 2 caught): a program saved on the disk as an empty file (`ArchiveDisk.files`), and the programs left off the disk altogether.

## Ideas for the owner
- `CCRealComputerGameTests` and `CCDataDiskGameTests` each carry a copy of the start-a-computer helper (the folder, the window, `out.txt`): one shared `CCComputers` helper in `gametest/` would end that. Not done while two sessions edit those files.
