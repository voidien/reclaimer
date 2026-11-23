## The death screen says what the way back will take (2026-11-23, death-trips)

Built from the owner's answer of 2026-11-23 on the Running row `n1123e-death-trips` ("Build it: one line, 'Your body's wreck holds 42 stacks; this Drone carries 18'"). The playtest's death had left a wreck of 42 stacks to a Drone that opens 18: three flights, and nothing said so before the first.

**What changed:**
- **The line.** After a death that leaves a wreck, the death screen says under its two buttons: "Your body's wreck holds 42 stacks; this Drone carries 18" (a wreck of one stack reads "1 stack"). A death that leaves no wreck draws no line: a black hole's edge, or the game rule that keeps inventories.
- **The numbers** are the server's, counted at the death and sent in the payload the screen already gets (`DeathShellsPayload.wreckStacks` and `carryStacks`): the wreck's item stacks, the old body's sections among them, as its salvage line counts them, and the main-inventory slots the new starter body opens (`InventoryLock.openSlots`, 18).

**The small choices, taken alone** (one row on the Running page, `n1123i-death-trips-choices`):
- The line sits **under the buttons**, not with the AI's line above them: on the smallest window the AI's line already ends where the Respawn button starts.
- It shows for **any** wreck, also one the new Drone can carry in a single flight.
- It says "this Drone" whichever card is chosen: a Backup Core or a Remote Shell changes where the mind wakes, and the new Drone is still the body the death left.

**Tests:** `RespawnCardsTest` (no wreck, no line; one stack in the singular), `DeathShellsPayloadTest` (the two numbers survive the wire), and the GameTests `MainWreckGameTests` (the payload's wreck count is the wreck's own, and the new Drone's is 18) and `BlackHoleEdgeGameTests` (no wreck, a count of 0).

**Fault checks** (`tools/fault.py`, six, each caught and read):
- The wreck's count not passed on (`Links.onMainBodyDeath`): "the screen was told the wreck holds 0 stacks, and it holds 48".
- 36 sent for the new body's slots: "the screen was told the new Drone carries 36 stacks, not its 18".
- A count of 42 sent after a black hole's edge: "no wreck was left, and the screen was told of one".
- The payload writing the new body's count where the wreck's goes: `DeathShellsPayloadTest` saw the two differ after the wire.
- The line shown for a count of 0: "no wreck, no line".
- The singular key given for 0 stacks, not 1: `RespawnCardsTest` got the plural key for one stack.

**Client look:** a full preset Mech carrying 24 stacks, killed by command at the test arena (a 640 x 360 GUI). The death screen reads, centred under "Title Screen": "Your body's wreck holds 52 stacks; this Drone carries 18" (the 24 stacks and the Mech's sections and parts). The AI's line stands above the buttons as before, and `quick.sh gui` finds no overlap. Not looked at: a window so small that the chat's last lines reach it, and the screen with Backup Core cards on its left.

- Closes: n1123e-death-trips
