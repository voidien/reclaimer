---
name: section-summaries
description: Write Mission Control's per-section summary paragraphs with a cheap agent. Use at a stretch's end, after the fold, when tools/stretch-status.sh prints "Section summaries: N due".
---

Mission Control shows a short written summary for each section of the work (owner, 2026-12-04). A paragraph goes stale when the section's landed, problem, planned, approved or test-run records change; `tools/stretch-status.sh` then prints `Section summaries: N due (the section-summaries skill)`. The tool is `tools/mission/summaries.py` (`docs/debug-commands.md`); it asks no model anything and refuses a paragraph that says something its records do not. The model costs are on `docs/agent-tiers.md`.

Use it once at a stretch's end, after the fold, never in the middle of work. Everything goes through files in `$SCRATCH/summaries/` (your own scratchpad folder, not its top), so that only one line of each agent's answer reaches this conversation.

1. `python3 tools/mission/summaries.py pack --due --out $SCRATCH/summaries/packs.json`. It says `part 1 of N` when the packs are over 60,000 tokens: then write each part with `--part K --out $SCRATCH/summaries/packs-K.json` and use one agent for each part, in the next two steps.
2. Spawn one agent: `agentType: 'summarizer'` (the Haiku, low-effort agent with only Read and Write), label `summarize[haiku-low]:sections`, model and effort named in the call (`claude-haiku-5-5`, low). Its task is two paths: the packs file to read and `$SCRATCH/summaries/result.json` to write. Note the agent's id from the result.
3. `python3 tools/mission/summaries.py store --batch $SCRATCH/summaries/result.json --agent <id>`. It prints `kept ...` for each paragraph it keeps and `refused SECTION: reason` for the rest (also in the store's `refusals.jsonl`); the older paragraph stays for a refused section.
4. Only if some sections were refused: write the reasons to `$SCRATCH/summaries/refused.txt`, run `pack --due --out $SCRATCH/summaries/retry-packs.json` (what is still due is those sections), and spawn **one** retry agent on Sonnet 5.5 at medium effort (`agentType: 'summarizer'`, with `model` and `effort` named in the call, label `summarize[sonnet-medium]:retry`) with the retry packs, the reasons file and `$SCRATCH/summaries/result-retry.json` as its three paths; store its batch the same way. Never a second retry: a section still refused keeps its older paragraph, and its reason is in `refusals --by-rule`.
5. `python3 tools/mission/summaries.py check`. It checks every stored paragraph again; a refused one is a rule worth reading in `refusals --by-rule`.

**First run (until recorded).** The first real run has not happened yet (`docs/progress/section-summaries-run.md`), so the first stretch's end that runs this also records, in its own progress note: the model in the agent's transcript (it must be `claude-haiku-5-5`; if the full id is refused or an older Haiku answered, pin `haiku` in the spawn call or fall back to Sonnet medium, and say which), the tools in the transcript (Read and Write only), the token cost on Mission's card for the run, the sections kept and refused with `refusals --by-rule`, and an Opus-high agent's read of 3 stored paragraphs against their packs. The PR that carries that record deletes this paragraph.

Report one line in the stretch's report: sections kept, sections refused and the rule most refused. A paragraph that reads wrong to you is not rewritten by hand: it is a validator rule to add (`tools/mission/summaries.py`), on its own PR.
