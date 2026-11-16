## 2026-11-16: CC track, item 4: a Relay's message costs a few FE
The owner answered the Running page's row `n1116m-cost` ("Should a message cost the sending relay Forge Energy?") with "A few FE from the sender's buffer for each message", and the note "Not excessive". Built as the answer: it overrides my default of no cost.

- **The cost:** each `transmit` (and so each `rednet.send`) takes the new config `relayModemMessageFe` (5, 0 to 1,000,000) from the **sending** Relay's own buffer, whether any computer hears it or not, as a radio's power is spent on air. 5 is a quarter of a Relay's own 20 FE a tick, so a script sending every tick costs a Relay a quarter more, and 0 makes messages free as they were. The receiving relays pay nothing.
- **The stop, a default taken alone:** a Relay that could not pay for the message and still hold the energy for its next tick of upkeep sends nothing (`RelayPower.canSend`, `RelayBlockEntity.spendOnMessage`). Without it a chatty script would take a Relay below one tick and put it out, and a dark Relay waits for 20 ticks of energy to light again (`RelayPower.RESTART_TICKS`): a ship's link depends on its relays, and that was my reason for the default of no cost. A Relay too small to hold a message and a tick can send one when it is full. The Relay does not say why it sent nothing: CC's own modem does not answer either.
- **Where:** `link/RelayPower.canSend` (pure), `RelayBlockEntity.spendOnMessage`, `compat/cc/RelayModems.transmit` (after the lit check, before the reach is worked out), `Config.RELAY_MODEM_MESSAGE_FE`. `docs/CC_PERIPHERALS.md` and the CC track in `docs/design/ships-and-stations.md` say so. No save change: `stored` was a saved field already.
- **Tests:** `RelayPowerTest` (a message needs its cost and a tick, never the last tick, a free one always goes, a full small buffer can pay, one dearer than the buffer never goes); `CCRelayModemGameTests.aMessageCostsTheSendingRelayAFewEnergyAndNeverItsNextTick`, a real lit Relay: a message takes exactly the configured energy, heard or not; a script sending until the Relay stops leaves it between one tick and one tick plus a message, lit, and a refused message takes nothing. The test removes its block and row on every path, as the others do (a stray row breaks `RelayGameTests`' chain test).

## Known issues
- None new.

## Decisions pending (for the owner)
- **Does a message have to leave a Relay its next tick?** (Running page row `n1116m-reserve`.) I added the stop above to the owner's answer, so a chatty script cannot put a Relay out. The cost of it: a Relay low on power stops sending a little before it would have gone dark by itself. It is one line (`RelayPower.canSend`) to drop if the owner wants a message to take whatever is there.

## Ideas for the owner
- None new.
