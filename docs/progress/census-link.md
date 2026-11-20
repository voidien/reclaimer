## `link census` counts the main body waiting in the link (2026-11-19)

The approved idea `n1117h-census-counts-link` (the owner, 2026-11-19, the ideas page). `link census` counted the world and the player only, so a link, a hop or a wake looked as if the main body's items were lost while they waited in the link.

- `ItemCensus.inLink(player)`: the main body in the link's home tag, counted as a body snapshot is; nothing when the player isn't linked. A main body that can't be read is still counted, from its saved items (the inventory list and `BodyData.savedItems` of the body): each that can be read by kind, the rest behind `unread `.
- `link census` adds it to the total it keeps and compares, and prints it on a line of its own while the player is linked ("In the main body, waiting in the link: N items."), a literal debug line beside the translated first one.
- `LinkSwapGameTests` drops its own `homeCensus` helper for `ItemCensus.inLink`.
- Test: GameTest `LinkSwapGameTests.theCensusCountsTheMainBodyWaitingInTheLink`: nothing in the link before it; linked, the command's total is what it was before plus the shell's body; a main body made unreadable (a wrong `active_tool`) with a gone mod's item added counts the same plus that item behind `unread `; after the wake the total is what it was before the link. `aLinkAndAWakeSwapTheBodiesAndNothingIsLost` now checks through `inLink`.
- Seen to fail: 4 of 4 faults caught (`tools/fault.py`): `inLink` counting nothing for a readable main body (both GameTests), the command leaving the link out of its total, the unreadable body's own items left out, a gone mod's item left out.
- Not seen in a client: a chat line only, its total checked by the GameTest.
- Docs: `docs/debug-commands.md` (`link census` and the census paragraph); `docs/approved-ideas.md` drops the row.
