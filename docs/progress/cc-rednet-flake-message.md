## Tests: the rednet relay test says which computer stalled (2026-11-29)
- **What changed:** `CCRelayModemGameTests.aRealComputerHearsAnotherOverTheRelayNetworkWithRednet` failed once in the full CI on 1b821104c, stuck for 900 ticks, with "the computer has not written out.txt yet", which does not say which computer stalled or why (`docs/known-issues/cc-rednet-relay-stuck.md`). Each of its two computers now writes `found.txt` right after its `peripheral.find("modem", rednet.open)` (whether a modem is open). The wait fails first with both computers' state, for example "ping modem open true, not finished; pong modem open true, finished". Its cause is still to be found, and the known issue says so; the next red run names it.
- **Tests:** the test itself, green.
- **Fault checks (`tools/fault.py`):** 1 of 1 caught: the second computer not answering. The failure read "the computers have not both finished: ping modem open true, not finished; pong modem open true, finished".
- **Decided alone (a test aid):** Running page row `n1129n-da-rednet-message`.

## Decisions pending (for the owner)
- None.
