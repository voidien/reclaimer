## Tests: the real-computer dock test gives the computer time to boot first (2026-12-18, real-dock-boot-time)
- A red main (GitHub run 50231673727 on 79f7789eb, the Aeronautics GameTests): `AeronauticsGameTests.aRealComputerDockedHearsOfTheDockAfterItsRestart` read "listening from tick -1, docked at 73": the real CC computer's first boot had not run its `helm.listen()` before the clamp took the vessel, though both boots and the kept end then came right (`boots 2, heard [2 approachDock docked]`). The flight docks about 73 ticks in and the test gave CC's thread 3 ms a tick until then, about 0.2 s of real time for a boot, which a slow runner did not have.
- Root cause fixed in the test: until the computer counts as listening, each tick waits the game's own 50 ms, then 3 ms as before; the server still ticks, so a call CC hands the main thread is served. Nothing in the game changed.
- Not seen in a client: a test change.

## Decisions pending
- None.
