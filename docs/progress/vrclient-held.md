## Debug: /vrclient held prints the client's copy of the hold beside the server's (vrclient-held)

2026-12-10, a read-only client debug command under the owner's standing yes (idea answered "Later" on the Running page; in `docs/debug-tools-backlog.md`, "The rest").

- Closes: n1201d-vrclient-held

## What was built
- `/vrclient held` (`client/debug/HeldProbe`, registered in `ClientResetEvents` with the other `/vrclient` commands): the local player's hold as the client holds it, in `debug held`'s own words (`space/hold/HoldReadout.lines`, which already leaves out its server-only lines on a client), headed "Client's copy: ", then `void_reclaimer debug held` sent as the player would type it (only with cheats on), so the server's copy prints right under it. No new payload, nothing changed on either side.
- Rows in `docs/debug-commands.md` (its own, and the task index's "why a body is or is not held"); the backlog line is gone.

## Tests
- Client only, so no GameTest reaches it. Client look: in the headless client (`vrtest`), unheld: "Client's copy: Dev: not held" then the server's "Dev: not held"; held in the station scene's frame by `debug hold @s`: both copies name Test Station, face up, the same exact up and feet, and already differ where the client keeps its own (fall 0.00 against the server's 138.03 over 74 ticks; "brought in: nothing" against a small push), the kind of split the command is for. Read from the client log's chat lines and a crop of the chat (`build/client-shots/vrclient-held-held.png`).
- No fault check: there is no automated test of a client command to break; the look above is the check.

## Decisions pending (for the owner)
- Decided alone (tools, tests and debug aids): the server's copy comes from sending `debug held` as a typed command (the reply prints under the client's lines) rather than reading the integrated server's player from the client thread, which would read another thread's state.

Client look: chat lines of `/vrclient held` read in the headless client, unheld and held (above).
