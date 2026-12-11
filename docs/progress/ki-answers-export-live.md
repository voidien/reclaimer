## Known issue closed: export_answers ran against the live page (2026-12-11)

- Deleted `docs/known-issues/answers-export.md` and rebuilt `docs/known-issues.md`. That issue said `export_answers` had never run against a live claude-artifacts server, and that a pass would delete the file. On 2026-12-11 it ran on the Running Decisions page (slug `6d9c1358-11e4-4359-adbb-7ccd1d5f373c`, version `1796967919-a8ad`) into a new scratch folder. It reported "Saved 3627 of 3627 listed documents of \"answers\" ... in 4 pages", with no MISMATCH note, and `tools/decision-page/build.py answered` read the folder: 0 of 4 open rows answered.
- Tests: none needed (docs only). `tools/known_issues.py` rebuilt the list, and `tools/verify.sh` checks that the list matches the files.
- Known issues: none. The `decision-page` skill still describes its fallback (a general-purpose agent calling `db_get` for each open row). I left that text alone, since the fallback does no harm.
- Ref: `ki-answers-export-live`.
