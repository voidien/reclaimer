## Fix: a body keeps the parts it can't read
- The full mod review (2026-11-06) found that a body's saved part from a mod that has gone was dropped on load: a section's or module's item read leniently as empty, so the socket emptied and the part was gone for good at the next save, and an item waiting to be handed back that failed lost the whole waiting list. Extensibility rule 9 says unknown ids are kept, not dropped.
- `ModCodecs.keepingUnread(entry, what)`: a list read entry by entry, where an entry that can't be read is kept as its saved tag (`ModCodecs.Kept`) and written back after the rest. The log says "cannot be read and is kept as saved".
- `BodyData` keeps them in `Unread` (sections, modules, pending), which every `withX`, `BodyRules` and `BodySplit` pass on (`join` takes both halves'). A section's and module's item is now strict, so a bad item keeps its whole entry. `STREAM_CODEC` doesn't carry them: the client never saves.
- When the mod comes back, a part whose place another part took meanwhile is handed back (pending), never written over: `decode` keeps the first entry for a socket or mount and hands back the rest.
- Tests: `KeepingUnreadTest` (unit, JSON and NBT) and the GameTest `BodyGameTests.aGoneModsPartsAreKeptAsSaved`: a gone section on a filled socket, a gone thruster on a free mount and a gone item waiting are kept, written back exactly as saved, kept through a change of tool, `normalize` and `join`; with the mod back, the thruster returns to its mount and the other two are handed back.
- Fault checks (`tools/fault.py`): a section's item lenient again, a returning part written over its socket, and unread entries not written back each fail the tests.

## Decisions pending (for the owner)
- **Replicator and Fabricator job items** (`ReplicatorJob`, `FabricatorJob`, which use `ModCodecs.eachOnItsOwn` and drop what they can't read) are left for a second PR. A cancelled job's unread items have nowhere to go; the default is a stash on the player's Replicator data, written back like the body's. Say if they should instead go into a wreck or a crate.

## Ideas for the owner
- **A `debug body unread` line**, or the count in `debug body`: how many saved parts a body is keeping that can't be read, so a missing addon is easy to spot.
