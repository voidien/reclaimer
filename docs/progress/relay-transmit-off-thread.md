## CC: a Relay's modem no longer loses a rednet message that comes in while it sends (2026-11-29)
- **What changed:** `RelayPeripheral.transmit` was a main-thread Lua call (`@LuaFunction(mainThread = true)`). While a computer waited on it, its program yielded with the filter `task_complete`, and CC's `parallel` (the bios runs the shell beside `rednet.run`) skipped that program for every other event, so a `rednet_message` that arrived during the send was lost. In `CCRelayModemGameTests.aRealComputerHearsAnotherOverTheRelayNetworkWithRednet` the second computer answers once, so when the first missed that answer it sent "ping" for ever: the flake of the full CI on 1b821104c (`cc-rednet-relay-stuck`, stuck 901 ticks). A player's rednet program on a Relay could lose messages the same way. Now `transmit` checks its channels on the computer's thread and hands the send to the server thread without waiting (`MinecraftServer.execute`), as CC's own modem does not wait either: called on the server thread (the GameTests' direct calls) it sends at once, and from a computer before the next tick.
- **Known issues:** deletes `docs/known-issues/cc-rednet-relay-stuck.md`.
- **Tests:** TO DO before the ship: a GameTest where a message reaches a computer while it is inside its own `transmit` calls, and is still heard.
- **Fault checks (`tools/fault.py`):** TO DO: put `mainThread = true` back; the new test must fail.

## Decisions pending (for the owner)
- None.
