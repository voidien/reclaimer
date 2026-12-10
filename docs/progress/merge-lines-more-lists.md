## Tools: two more lists merge by lines (2026-12-10, `merge-lines-more-lists`)
- The owner's "Build it" on `n1209n-idea-merge-lines-more-lists`: `.gitattributes` marks `src/test/resources/config_defaults.txt` (25 changes in two weeks, nearly all added lines) and `tools/restart-batch.txt` `merge=lines`, the line-set merge of `docs/debug-tools-backlog.md` (`tools/merge_lines.py`), so two lanes that each add a line there no longer stop on a hand merge. Checked one by one: `tools/debug_lookup_words.txt` stays out (a branch adds synonyms to an existing line, which the line merge would keep in both forms), and so do the tables.
- Tests: `tools/test_merge_lines.py`, each list exists and git reads it as `merge: lines`. Fault check: the restart list's mark taken away was caught.
- Closes: n1209n-idea-merge-lines-more-lists
- Not seen in a client: a tool change only.

## Decisions pending (for the owner)
- None.
