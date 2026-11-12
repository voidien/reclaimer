## Datapacks: a warning at server start for an id that names nothing (i104)

- **`registry/DatapackChecks`**: as a server starts it looks up every id these entries name and warns once in the log for
  each that does not exist, with the entry and the field it is written in: a Replicator recipe's `category` and `milestone`,
  a fabricating recipe's `milestone`, a chassis's `size_class`, a space weather's `milestone`, `exposure` and effect types,
  a hint's `when`, `until` and `after`, a codex entry's `after` and `category`, a relic's `loot` and `prize`. For example:
  `Replicator recipe pack:drill names the milestone void_reclaimer:frist_dust in "milestone", which does not exist`.
  It only warns: the entry stays as loaded.
- **Our own data is clean.** `ExtensionGameTests.onlyTheTestPacksDanglingIdsAreFound` runs the check on the GameTest server
  and expects exactly the two ids the test pack leaves dangling on purpose (a hint's condition, a codex entry's category),
  so a typo in our own recipes or chassis now fails a test. `DatapackChecksTest` (unit) covers the line and the optional
  fields.
- **Seen to fail:** a typo put into a generated recipe's milestone was found by the GameTest (`tools/fault.py`).
- `docs/design/extension-points.md` has the list, and says a new id field joins the check.
- **Not seen in a real server log** (the GameTest server's log shows the two warnings).

## Ideas for the owner
- **More ids for the start-up check:** it does not yet look at ids that name items or blocks (an asteroid vein's `block`, a
  monolith shape's `block`, a codex entry's `icon`), a milestone criterion's dust `kind` or `dimension`, a relic's `kind`,
  or a module's weather list. Each is a few lines in `DatapackChecks.problems`; say if they are wanted.
- **A command for the same list** (`/voidreclaimer debug datapack`), so a pack maker can check after `/reload` without
  restarting: the check runs only at server start today.

## Decisions pending (for the owner)
- **A dangling id only warns** (my default): the entry stays loaded exactly as before, so no pack that works today breaks.
  The other way is to drop the entry, or to refuse to start; say if either is wanted.
