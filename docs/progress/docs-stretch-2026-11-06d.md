## Docs: the stretch's decisions on one page; fold the last two fixes
- **Done:** the 12 decisions pending from the 2026-11-06 stretches (the Station Anchor's chest and bonuses, `HoloDisplay.Mode`, `basic_body`, the fourth Backup Core and the rest) are on the decisions page "Anchor and Datapack Calls", https://claude.ai/artifact/KhE3W9rsgJfqwopuTSvWNK, with options to tick for each. `python3 tools/progress_fold.py` folds the notes of `monolith-power-percent` and `siphon-full-no-drain`.
- **Full CI** (`tools/ci-local.sh`) was green on c33fa5bb, before the two fixes. They each passed `tools/verify.sh`.

## Ideas for the owner
- **The phone mod's `send` reports an error after it has sent.** `~/.claude/mods/phone/hooks/register.ts:474` returns `result: {sent, topic}`, an object, where the tool's result must be a string, a list or nothing. So the message goes out, and then the call fails with "does not match its output shape". Line 453 returns an object too. Dropping `result`, or making it a string, would fix it. Not changed: it is your mod.
- **The decisions mod could warn about a page it won't watch.** It watches a page only if its code uses the `answers` collection and lists its questions in `const SECTIONS=[...]`. The first version of today's page copied the older Fabricator page (`picks`, `GROUPS`), and `/decisions` silently said there were no pages. A line on publish ("this page has `db` but no `answers` collection, so it isn't watched") would catch it.
- **A decision-page template in one place,** such as a small skill under `.claude/skills/`. Sessions now copy whichever old page they find first.

## The owner's answers: Anchor and Datapack Calls (2026-11-06)
The 12 decisions pending from the 2026-11-06 stretches, answered on https://claude.ai/artifact/KhE3W9rsgJfqwopuTSvWNK. They settle those 12 entries in "Decisions pending".
- **As built, kept:** a datapack chassis's `basic_body` is enough; a datapack's override body wins over the code's; the outcome enums share one "Fixed sets" entry; with an Anchor and a Core in range the faster sets the Replicator speed; an unreadable Replicator job is refunded at the front of the queue.
- **Station bonuses at an Anchor:** all of them, scaled: the Replicator and Helper Drone charging at half a Core's bonus (the Replicator's 1.5 against 2 already is), the Uplink Seat's range and charge bonus at a quarter. To build.
- **Unnamed stations:** an Anchor's station is "Anchor" with a random word before or after it, and an unnamed Core's station changes to match. To build.
- **The Anchor's chest comes with A2.** Its storage starts small (1 to 5 slots) and grows with the station's size, up to about 128 slots. The Station Core gets storage too, starting bigger and with a bigger cap. Hoppers and Helper Drones can use both.
- **Right-click:** shows status as built, and opens the Anchor's screen once A2 adds one.
- **`HoloDisplay.Mode` becomes a registry** with a client renderer hook, so addons can add display modes. To build; it leaves "Fixed sets".
- **The Electrolyzer's item gets a tooltip line per kept fluid.** To build.
- **A fourth Backup Core:** the owner ticked both "it waits off the list" and "it takes the next free slot at once". Read as: it waits off the list, and joins the moment a slot frees, not at its next load. To build; confirm the reading.
