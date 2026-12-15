## CC: assist budget, a token cap a conversation (2026-12-15, assist-budget)
- The owner's idea 10 of the assist brainstorm, approved in the stretch's briefing with the cap off by default: `assist budget 300k` (also `300000`, `1.5m`, `12.5k`) sets `assist.budget`, the most tokens one conversation may use; `assist budget off` removes it; `assist budget` shows the cap and what the conversation has used. Anything else is refused (`> no budget "lots". Give tokens, such as 300k or 1.5m, or off.`) and the cap is left as it was.
- Counted: every token a request is billed for (sent, written to the cache, read from it, and the reply), added as soon as each answer comes back and saved in the session file beside the messages (`used`), so a turn dropped on an error still counts what it cost. `assist new` deletes the file, so the count starts again; a session saved before this change reads as 0 used.
- With a cap set, the banner adds `> budget: 9k of 300k tokens used.`. Once the count reaches the cap nothing more is sent: `> budget reached: ... "assist budget" raises it; "assist new" starts over.`. A turn stopped after a tool round is kept, ending in its results, as at the round limit; a new message that was never sent is not kept.
- `assist help`, `help assist` and Tab (`budget`, then `off`) know it.
- Tests: 4 more in `AssistProgramTest` (parsing and the short counts; the command; the stop before a new message; the stop between tool rounds), the dropped-turn test now also checks the count is kept, the completion test in `LuaProgramsTest`, and `CCRealComputerGameTests.aRealComputerKeepsTheAssistBudgetAndItsCount` (id 5_226_046) on CC's own settings and files. Faults: see the ship log.
- Not seen in a client: `assist budget` and its lines go in this stretch's batch client look.

## Decisions pending (for the owner)
- Decided alone (`n1215j-da-budget-counts-all`): the cap counts every token billed, cache reads included, as the owner's "300k" example reads; cache reads cost less, so the cap is cautious about cost.
- Decided alone (`n1215j-da-budget-per-conversation`): the count is per conversation (until `assist new`), kept in the session file, not per computer or per day.
- Decided alone (`n1215j-da-budget-stop`): at the cap the daemon stops before the next request, never cutting a reply off; a turn stopped between tool rounds is kept like the round limit's.
