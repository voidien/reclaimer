## hole-edge-log-once: a shell that cannot wake is logged once (2026-11-27)

Row `n1127d-hole-edge-log-once` on the Running Decisions page, the owner's answer of 2026-11-27 ("Build it"), from the
known-issues sweep (`ki-sweep-1127c`).

- **What was so:** `Links.onDeath` cancels a linked shell's death and queues a wake. When the wake fails (a home body that
  cannot be read, on a broken save) the player stays in the shell, and inside a black hole's edge the edge kills it again the
  next tick: "lost a shell and could not wake" was logged twenty times a second.
- **Now:** `link/LostShellLog` remembers the shell each player was last warned about; the warning is logged once for a shell,
  names the shell, and is logged again only after a wake, another shell or a restart.
- **What it does not do:** the shell is still stuck inside the edge. The known-issues line stays, reworded.
- **Test:** `LostShellLogTest` (three cases). No GameTest: the failing wake needs a broken save.

Faults caught: 1 of 1 (`LostShellLog.first` answering true always: "the same shell was logged again on tick 0"; two tests failed).

Not seen in a client: a server log line on a broken save only.
