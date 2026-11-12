## Fabricator: the goggles say "N kept for a missing mod" (i141)

- **The line.** A Fabricator that keeps saved things it can't read (a job, a job's items or the output's items, from a mod
  that has gone) now says so on Create's goggles and in Jade, in yellow: "N kept for a missing mod". So a player sees why
  items seem gone before breaking it, which loses them. With none kept there is no line.
- **How the client knows.** The client is still sent none of the unread things. The update tag carries their count alone
  (`unread_held`, written only when above zero, never saved); `addMachineLines` shows the larger of that and
  `unreadHeld()`, so the server and the client build the same line. The Fabricator's own check every `SYNC_TICKS` sends
  the change.
- **Test:** `FabricatorGameTests.theGogglesSayWhatIsKeptForAMissingMod`: no line and no count with nothing kept; with two
  kept, the server's line says 2, the update tag holds no `unread_output`, and a block entity loaded from that tag holds
  nothing unread yet says 2; a save holds no count. Seen to fail with the count sent as 0, and with the unread things
  left in the update tag.
- `docs/design/replicator-and-tools.md` ("Saved jobs") says it.
- **Not seen in the game:** the line under real goggles and in Jade. `/void_reclaimer fabricator unreadable <pos>` shows it.

## Decisions pending (for the owner)

- **The Fabricator's "kept for a missing mod" line (i141):** yellow (the caution colour), on the goggles and Jade only,
  not on the Fabricator's screen; one number for everything kept (whole jobs and single items together); the words are
  "N kept for a missing mod". Default taken: as written. Say if the screen should show it too, or if it should say
  that breaking the block loses them.
