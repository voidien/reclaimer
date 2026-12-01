## Debug: `debug lookups` also traps a lookup through the chunk's future (2026-12-01)
- Part of known issue L213. The lookup trap (`debug lookups`, `mixin/ChunkLookupTrapMixin`) hooked only the return of `ServerChunkCache.getChunk`, so a caller that asked through `getChunkFuture` and was answered with Sable's empty chunk was never named. Sable answers both the same way: its hook on `getChunkFutureMainThread` gives a done future of the empty chunk for a plot chunk nobody holds.
- **The fix:** the mixin also hooks the return of `getChunkFuture(int, int, ChunkStatus, boolean)` (its 1.21.1 signature, read in the NeoForge 21.1.265 sources) and hands the future to `LookupTrap.caughtFuture`. Asked on the main thread, the answer is in when the lookup returns and is looked at then, as `getChunk`'s is. Asked on another thread, the main thread answers later as one of its chunk tasks, so the caller is read at once from the asking thread's stack and recorded only if the answer that comes is the empty chunk. With the trap off it still reads one flag and does nothing else. Read-only: it never changes the future the caller gets.
- `docs/debug-commands.md` says what the command now covers.
- **Tests:** `LookupTrapGameTests.aLookupThroughTheChunksFutureIsCaughtFromEitherThread` looks up an unheld plot chunk through its future from the main thread, then from a thread of its own while the main thread runs its chunk tasks, and checks each answer is Sable's empty chunk, each is recorded against the test's own method as missing (counts 1, then 2) and the first chunk is the one asked for. The class's GameTests passed (a green baseline of all three) and fastTest passed. Two faults with `tools/fault.py`, both caught:
  - The mixin's new hook doing nothing: `the main thread's lookup through the future was recorded as []`.
  - The answer to another thread's lookup not recorded: `the other thread's lookup through the future was recorded as [Hit[caller=com.voidreclaimer.gametest.LookupTrapGameTests.lookAhead:...`, the main thread's hit alone.
- L213 is narrowed, not closed: what is left is a lookup re-run on the main thread for another thread being recorded only on return, and the GameTest scanning from the far end of Sable's plot region.
- Not seen in a client: a debug command's coverage, no new player text.

## Ideas for the owner
- (n1201d-lookups-thread) **`debug lookups` says which thread asked**, as a `(main)` or `(other thread)` mark on each caller line, so a lookup made off the main thread (a CC computer's, a mod's worker) stands out from the tick's own.

## Decisions pending (for the owner)
- Decided alone (tools/tests): a lookup through the future asked on another thread is recorded when its answer comes, against the asking thread's method read when it asked; one asked while the trap was on is recorded even if the trap is switched off before the answer.
