## Debug tools: the dockmaster keeps a vessel let go across a restart (2026-12-13, dockmaster-restart)
- The base scene's dockmaster (`compat/cc/BaseSceneComputer.DOCKMASTER`) no longer docks again a vessel it let go when it restarts before the vessel is away (a server restart, a chunk reload; found by `base-vessel-jump-test`, where the computer booted after the test's release). A release writes the vessel's name to `dock.leaving` on the computer; a restarted dockmaster with that file and nothing docked watches the vessel leave, as after a release, and powers the clamp once it is away (the file is deleted then, on a `dock` message, and at a start with the clamp docked). Tests: `BaseSceneProgramTest.aReleaseKeepsTheVesselsNameOnDiskUntilItIsAway` and `aRestartedDockmasterWatchesTheVesselLetGoLeaveBeforePoweringTheClamp`, on CC's own Lua VM; 2 of 2 faults caught. A scene built and let go before its computer first boots (only the GameTest server does that) still docks again: no file was written.
- Known issues: none.

## Decisions pending (for the owner)
- None.
