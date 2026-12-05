## Tools, the first real run of the section summaries is recorded (2026-12-05, section-summaries-first-run)
- **The run.** At the end of the 12-05 stretch, after the fold (`b5ab5e79d`), `summaries.py pack --due` gave 17 sections in one part, and one `summarizer` agent (label `summarize[haiku-low]:sections`) wrote them all.
- **Model and tools.** Its transcript shows `claude-haiku-5-5` on all 4 of its turns, so the pinned full id was taken and no older Haiku answered. Its tools were Read (4 calls) and Write (2 calls), plus the harness's own hand-back. It ran no command and used no network.
- **Cost.** `tools/mission/cost.py` on the transcript (the figure Mission's card shows): about $0.02. That was 7,425 output tokens, 82,019 cache-write tokens, 138,449 cache-read tokens and a largest context of 82,021, all at the Haiku 5.5 rates in `prices.json`. The Opus-high read below cost about $0.23.
- **Kept and refused.** `store` kept all 17 and refused none (`refusals --by-rule`: no refusal in the last 30 days). Afterwards `check` refuses Tooling: "sentence 2 says 180, the records say 181". The installer fix (`2430f0a93`) landed after the store, so that paragraph went stale by one merge. The next `pack --due` picks it up. It was not rewritten by hand.
- **Opus-high read of 3 stored paragraphs** (Ships, Tooling, Other, each against its pack). Every sentence is backed by its pack, and all 8 are word for word the pack's template sentences, so the writer added nothing of its own and nothing false. What is wrong is what is missing, and the validator cannot see that:
  - **Ships** leaves out the week's most important trend (49 problems found against 11 fixed) and the 56 changes landed. It also opens with a test move ("Tests, ship and station GameTests move to ships") instead of the real fixes in the pack.
  - **Tooling's** newest change is a docs merge cut off mid-title with "…", which reads as nothing on a phone. None of the pack's 11 Mission Control merges is named. The pack also shows 4 approved rows while its planned count is 0, because the approved rows are flagged `guessed` and the planned count takes only the notes tracked for the section.
  - **Other** is a single sentence, and every merge in its pack is `guessed`.
- **Validator rules the read suggests** (each its own PR, per the skill; not built, and not put on the Running page, at the owner's word of 2026-12-05):
  - refuse a quoted title that ends in "…", or have the packs carry full titles;
  - when found_week is at least twice fixed_week, require that pair in the paragraph;
  - require at least 2 sentences when the pack offers 2 or more templates;
  - never pick a "Docs," or "Tests," merge as the newest change of a section that isn't Tests;
  - fail a pack whose planned count disagrees with its approved rows.
- **Ideas from the read:**
  - when every kept sentence is a template, show the templates and skip the agent: the same text at no cost;
  - ask the writer for one sentence naming a real merge that is not the newest, which is where an agent adds something.
- **The skill.** `.claude/skills/section-summaries/SKILL.md` loses its "First run (until recorded)" paragraph, as that paragraph asked.
- **Not seen in a client:** docs only.

## Decisions pending (for the owner)
- None.
