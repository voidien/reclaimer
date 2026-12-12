## Tools: the playtest-triage skill (2026-12-12, skill-playtest-triage)

- The weekend's zips will reach a session that did not build the play-test tools. `.claude/skills/playtest-triage/SKILL.md` says what to do with them: one `playtest_report.py --all` report kept out of the repo, read section by section (At a glance, Problems, Bundles, the players, the marks), each finding matched against `docs/known-issues.md` and §9d's known lines before it counts as new, reproduced with `mp.sh` and the debug commands, then a note, a known issue each, small fix PRs and Running-page rows for design questions. `HANDOFF.md`'s play-test line points at it in place of the report's command (the skill carries it). A workflow tool, decided alone.
- Tests: `ContextSizeTest` checks the skill's front matter (fastTest).
- Decisions pending (for the owner):
  - (n1211w-da-skill-playtest-triage) a skill for reading the play test's bundles, and HANDOFF's play-test line pointing at it (tool; decided alone).
- Not seen in a client: docs only.
- Ref: `skill-playtest-triage`.
