## 2026-11-17: `formation` runs on a real computer beside a real Helm (CC track, item 11)
A test-only PR after `formation` (the follower, merged as `ac7a90f01`): the real-computer half of "shipped Lua is tested both ways".

- **What it checks.** GameTest `aRealComputerKeepsPaceWithTheNearestVesselWithTheScriptFormationAndSaysWhenItLosesIt` (`CCRealComputerGameTests`, computer id 5_226_012, batch `cc_real_formation`, spot 429_000, main suite): a real computer beside the Helm of `holdHull`'s vessel (ion engines and RCS jets, charged, nobody at the Helm) runs `formation 1`, with a second vessel nine blocks east, named, sent north at 2 blocks a second. The script says "Keeping pace with" the lead's name, and the follower's own thrusters bring its speed to within half a block a second of the lead's; then the lead is removed and the script says "Lost" it and that it is out of range or gone.
- **Why a real test.** The unit tests give the program a stand-in Helm, which cannot show that `matchVelocity()` is accepted by a Helm nobody flies, that the Helm's thrusters then do the work, or that `getAutopilot().vessel` carries the name the script says.
- **Docs.** `docs/CC_PERIPHERALS.md` (the `formation` row) and `docs/design/ships-and-stations.md` (item 11's "Not yet").
- Not seen in a client: a test only.

### Decisions pending (for the owner)
- None.

### Ideas for the owner
- None.
