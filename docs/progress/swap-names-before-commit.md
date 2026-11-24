## A section swap's chat line names the modules, not Air (2026-11-24, `swap-names-before-commit`)
A fix to `swap-names-modules` (`cbcfccc2d`, the Omen's, row `n1124c-swap-returns-modules`), found by the T14 reading its diff for the Omen at 12:10.
- The bug: `Bodies.installSection` read the returned modules' names after `commit`, and `commit` gives each returned stack back with `Inventory.add`, which moves the item into the inventory and leaves the stack it was given at count 0; the game's `ItemStack.getItem` of an empty stack is Air, so `getHoverName` read "Air". Only a stack put straight into the source slot kept its name. A throwaway GameTest showed it plainly: a Dust Sensor reads "Dust Sensor" before `Inventory.add` and "Air" after it. The line would have read "Air and Air returned: fit them once their sections are in." The tests counted the modules and checked the lang keys, none read the line.
- The fix: the names are taken from `change.returned()` before `commit`; the chat line is still sent after, and only for a swap that went through.
- `BodyGameTests.mechTorsoSwitchesTheLayout` now reads the swap's real chat line (`TestPlayers.recordPackets`, `ClientboundSystemChatPacket`) and wants it to name the modules the swap returns (Thruster Mk I and Dust Sensor, read before the swap) and not Air.

Seen to fail: two faults were caught by `mechTorsoSwitchesTheLayout`: the names read from an empty stack, as the bug had them (the chat said "Air and Air returned: fit them once their section..."), and the line not sent at all (the chat was empty).

Not seen in a client: the line itself; the Omen's client look of it is owed (the row `n1124c-swap-returns-modules`).
