## `debug ledger`: what an owner who was away will be told, without a second account (2026-11-22, `ledger-debug`)
Two ledgers tell a player at login what happened while they were away: the Station Anchors that ran low or out (`AnchorMissed`, the owner's answer to `n1118g-anchor-offline`) and the Backup Cores that went (`CoresGone`, `n1118g-core-gone-offline`). Both are written only for an owner who is offline, so the one step neither offline PR could be looked at in a client, the toast itself, needed a second account. `debug ledger` writes them for a player who is here and shows what they hold (`t1119e-ledger-debug`, "Build it" on the Running page, 2026-11-22).
- Closes: t1119e-ledger-debug

- **`debug ledger [player]`**: what both ledgers hold for the player, line by line, and how login will tell it.
- **`debug ledger anchor_missed [player] [clear]`**: writes four made-up Anchor lines (two that ran out, two that ran low, `Debug Anchor A` to `D`, in a place below any world) and sends the toasts login sends, now, through the same call. Three come one by one, the ones that ran out first, and one counts the other (`AnchorMissed.SHOWN` is 3, so the count of the rest is seen too). The lines stay, so the next login tells them again (log out and in to look at the real path); `clear` takes them back.
- **`debug ledger cores_gone [player] [clear]`**: writes the places of the Backup Cores on the player's list (and the ones that wait for a slot) into `CoresGone`, as a black hole would for an owner who is away. Nothing is told; **at the next login those cores leave the list** (the death screen's), unless `clear` takes the places back first. It refuses a player with no core on the list. The blocks are not touched.
- **`[player]`** is a player who is online (`EntityArgument.player()`), the source by default. While a player is here nothing else writes either ledger for them, so `clear` takes only what these wrote.
- **Code.** New `debug/LedgerDebug` (the command's node, the made-up lines, the readout text), registered in `ModCommands` beside `playercaches`. `AnchorMissed` gained public `take` and `tell` (login now calls them: it was the same two steps in its handler) and a public `write`; `CoresGone`'s `write` and `take` are public. Nothing else changed.
- **Docs.** `docs/debug-commands.md`: one table row (`DebugCommandsListedTest`).
- **Tests.** `LedgerDebugTest` (7): the made-up lines are more than login tells one by one and of both kinds, in the given world, each in a place and with a name of its own; the ledger keeps all of them and a clear takes them back; the count of toasts in words; the readout. `LedgerDebugGameTests` (2), through the real command and the real login (a test player removed and joined again from its saved file): `anchor_missed` sends the four toasts in login's order (`empty_away`, `empty_away`, `low_away`, `more_away`), the ledger holds four, `clear` empties it, the player argument writes for the one named, and a real login then tells the same four and empties the ledger; `cores_gone` refuses a player with no core, a login with nothing written keeps a placed Backup Core listed (the control), the command writes its place without touching the list, `clear` takes it back, and a login after it finds the core off the list, the ledger empty, nothing told and the block still there.

Seen to fail (`tools/fault.py`, 2026-11-22): 15 of 15 caught, each by its own message. The GameTests `LedgerDebugGameTests` passed first ("All 2 required tests passed").
- `MADE_UP` made 3 (no more than login tells one by one): 3 `LedgerDebugTest` tests failed (the count of the rest, the "and one for the other 1" toast line, the made-up anchors).
- The ran-out and ran-low kinds swapped (`i % 2`): 2 failed (`Debug Anchor A: ran out` was `ran low, at 30%`).
- A low anchor with no charge left: 2 failed (`ran low, at 12%` was `at 0%`).
- Every made-up anchor at one place (`new BlockPos(0, BELOW, 0)`): 2 failed (the ledger merges them, 4 expected and 1 kept).
- The toast count not capped at `AnchorMissed.SHOWN`: 2 failed (`4 toasts for the first Anchors`, no "and one for the other").
- The "and one for the other N" clause left out: 1 failed.
- `anchor_missed` writing only the ran-out lines: the GameTest says it did not say how many Anchors the ledger holds.
- `anchor_missed` not sending what login sends (`AnchorMissed.tell` made 0): the GameTest says it sent `[]`.
- `clear` reading the ledger instead of taking it: the GameTest finds lines left in the ledger.
- `cores_gone` not writing the core's place: the GameTest finds `[]`.
- `cores_gone clear` reading instead of taking: the GameTest finds places left in the ledger.
- `anchor_missed` always for the sender, not the named player: the GameTest says it wrote for the wrong one.
- `cores_gone` collecting no places (the list loop does nothing): the GameTest says it did not say how many places it wrote.
- The command not registered (`ModCommands`): both GameTests fail with "debug ledger did not run: Unknown or incomplete command".
- `AnchorMissed.take` leaving the entry in the ledger (`ledger.getData` in place of the `without` write): the GameTest finds lines left after `clear`.

Not seen in a client: the toasts themselves (their look, order and how long they stay) and a login in a real client. The tests read the payloads the server sends. Nothing covers a core that waits for a slot (`list.waiting()`), since the test has no full list.
