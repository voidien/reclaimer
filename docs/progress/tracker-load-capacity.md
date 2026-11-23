## Fix: a Solar Tracker gave one more tracker's stress at every load of the world (2026-11-23, tracker-load-capacity)

**Found in:** the playtest of 2026-11-23 (the run from the Starship to the first Dyson launch). The two Solar Tracker networks of the 11-22 rigs read 1,024 and 1,280 SU where one tracker gives 256. One stop and start of the client later they read 1,280 and 4,096 (a Mk II's 2,048 had doubled).

**Cause:** Create saves a network's capacity with each member. When a saved source loads, Create takes its saved capacity back out of what the network remembers, at the speed the source says it gives at that moment (`KineticNetwork.addSilently`, read in Create's bytecode). A Solar Tracker did not know its light until its first look, a tick later, so it said 0: nothing was taken out, and its own capacity was added again on top. Every load of the world left one more tracker's worth of stress in the network, for good: free stress that grew with each session.

**Fix:** a tracker reads its light in `initialize()`, before Create adds it to its network (`machine/SolarTrackerBlockEntity`; the Mk II is the same class). A tracker just placed starts turning there too, as it did on its first look. The Steam Turbine saves whether it runs and the Quantum Receiver reads the saved sphere, so neither had the fault; `docs/design/machines-and-materials.md` says what a new rotation source must do.

**Defaults taken alone (on the Running page, `n1123c-tracker-load-choices`):**
- A world saved before the fix keeps the stress it had gained until that tracker is picked up and placed again, which makes a new network. Nothing takes it back out by itself: Create keeps that number to itself, and no world but the test worlds has it.

**Tests:** a restart pair, `aTrackerGivesNoMoreStressAfterARestart` (`SolarTrackerGameTests`; in the CI's restart list): a tracker placed, the server stopped and saved, and after the start its network carries 256 SU, not 512.

**Not seen in a client:** the fix itself; the fault was seen in one (above), and the restart test runs the same stop and start.

Seen to fail: one fault, one caught (the light not read in `initialize()`: "after a restart the tracker's network carries 512.0 SU, wanted 256.0"), after a green baseline.
