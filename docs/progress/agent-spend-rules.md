## Docs, agents spend on building, not checking (2026-12-05, agent-spend-rules)
- **Why.** The session of 2026-12-04 evening to 2026-12-05 noon cost about $67 (API-price estimate: 55 agents about $50, the main conversations about $17) for 21 merges, none of them game code. Checks took 39% of agent spend, fixes 21%, rechecks 13% and builds 14%. 19 checks found 4 must-fix problems; the should-fix and nit findings still became 8 separate fix PRs. The checks' ideas added 95 Running-page rows in one round. A `decisions` mod port was lost to a reboot that cleared `/tmp`. Asked, the owner said to "implement those changes and any that save tokens and produce more work".
- **The rule** (`CLAUDE.md`, the owner's standing rules, "Agents"; the detail and evidence: `docs/agent-tiers.md`, "Spend on building, not checking"):
  - a tool, test or docs change under about 100 lines is written in the main session;
  - such a branch gets one check at most, and none under about 100 lines;
  - only must-fix findings are fixed, in the same branch before it lands, with no recheck; the rest become "Left:" lines in the note;
  - a check reports findings only, and any agent reports one idea at most;
  - work that must outlive a reboot is committed in its worktree or kept in `~/Projects/reclaimer-audit/`.
- **Room.** The Agents bullet in `CLAUDE.md` no longer lists the tiers one by one. They were a true duplicate of the table in `docs/agent-tiers.md`, which keeps every one. The file is at 26,935 of 27,000 characters.
- **The agent types.** `builder`, `explorer` and `reviewer` now ask for one idea at most. `builder` also commits as it goes, and `explorer` reports findings only when it checks.
- **The trial.** The Sonnet tiers' trial is extended to 2026-12-12 under the new rule. The two days of 12-04/05 trip two of its measures (fix-up merges, problems a check finds per branch), but nearly all of that came from should-fix and nit findings, which the old process landed as separate PRs.
- **Also.** `docs/progress/section-summaries-first-run.md` no longer says that its validator rules went on the Running page. At the owner's word, they didn't.
- **Not seen in a client:** docs only.

## Decisions pending (for the owner)
- None.
