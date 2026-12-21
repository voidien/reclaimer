## 2026-12-21: Agents on the newest Opus and Sonnet (`agent-models`)

- The owner's request of 2026-12-21: our agents run on Opus 5.6 and Sonnet 5.6. The agent files name a family (`opus`, `sonnet`), which Claude Code 2.1.354 starts at its newest version, so `builder`, `explorer` and `reviewer` needed no change. Checked: a `sonnet` `explorer` agent reported `claude-sonnet-5-6`, and the main session, set to `opus`, runs `claude-opus-5-6`.
- `docs/agent-tiers.md` says which version a name starts, and how to check it after an update. The section-summaries retry names `sonnet` instead of a version (the skill, `docs/debug-commands.md`). `summarizer` stays pinned to Haiku 5.5, which has no newer version.
- Effort levels are unchanged. A level does not mean the same amount of thinking on 5.6, so the tiers, measured on 5.5, change only on our own results.
- Prices: 5.6 costs what 5.5 does (Anthropic's model pages, read 2026-12-21), so `tools/mission/prices.json` changes only its note.
- Tests: `test_one_million_of_each_part_costs_the_listed_price` also prices both new versions. Faults 2 of 2 caught (the `sonnet`, then the `opus` family matching 5.5 only).
- Not seen in a client: docs and tools only.
