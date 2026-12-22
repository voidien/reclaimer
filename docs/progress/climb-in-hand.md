## 2026-12-22: A right-click climbs into a parked body, and Y docks (`climb-in-hand`, the overhaul's new bodies)
- A right-click on your own parked body climbs into it (`Climbs.climb`). Docking, which that click did where the chassis took your body, is the separation key's alone (Y at first), beside the frame as before. Sneak and right-click still scraps, and a wreck is salvaged as it was.
- `#void_reclaimer:shell_tools` keeps the click for what works on a body: the Repair Arm as the active tool, and now a name tag in the hand, or a click with one would climb in instead of naming.
- One press climbs once. The use key repeats while held, so a drill swept over a parked body would have climbed, and a button held on would have climbed back. A body takes only a press that began on it, and that press then does nothing more (`client/input/UsePress`).
- Jade says at your own parked body "climb in" with the use key, "dock this body in it" with the separation key where its chassis takes yours, and how much dust was left in it (`link/ParkedBodyLines`). The server sends it, as a client does not know whose a shell is.
- Words: the six shell tooltips, the separation key's name ("Dock, Separate or Rejoin Body") and the Codex's body page tell of the climb and of Y. No hint, goggles line, Ponder scene or crosshair prompt spoke of docking by click.
- CC is as it was: no function docks by click, and none is added.
- Tests: `DockingGameTests.aRightClickClimbsIntoAParkedBodyAndTheKeyDocks` (was the click that docked), `UsePressTest`; `ColossusDockGameTests`, `LinkLedgerGameTests` and `CargoCrateGameTests` follow the click's new meaning.
- Seen to fail: 7 of 7 faults caught.
- Client look: a click took a Drone into a parked Mech with the view, the hotbar slot and the hand right, in first and third person; Y docked and undocked; Jade's lines and the Codex's body page read right.
- Not seen in a client: a picture just after the click from a Mech back into its Drone (the server's facts show that climb went through), and a button held for two seconds. An old wreck in the test world stood in the parked Drone's place and took those clicks; the look is to run again on clear floor.
- Known issues: a dock says "Parts that no longer fit your body were returned to your inventory" when it only hands over what the docked body carried. That is older than this change (`Docks` passes those items through the body's pending list).

## Decisions pending (for the owner)
- (n1222y-q-climb-name-tag) A name tag in the hand names a parked body, as the Repair Arm mends it, and does not climb. Default taken: the name tag joins the tag `#void_reclaimer:shell_tools`, which a datapack can change.
- (n1222y-da-climb-press) A right-click held down climbs at most once, and a tool held and swept over a parked body does not climb. Default taken: that.
- (n1222y-da-climb-prompt) What a click does is said by Jade and the tooltips only: the game has no prompt under the crosshair. Default taken: none built; without Jade a player learns it from the shell's tooltip and the Codex.
- (n1222y-da-climb-words) The words: "climb in", "dock this body in it", "Dust left in it", and the key's name "Dock, Separate or Rejoin Body". Default taken: these.
