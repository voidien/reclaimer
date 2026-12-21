# Agent tiers

The owner's rule of 2026-12-03, in chat, after the token audit of that day (`~/Projects/reclaimer-audit/token-audit-1203/`: `proposal.md`, corrected by `adversarial_check.json`). It replaces "every agent runs on Opus at high effort" (2026-11-12). The rule itself is in `CLAUDE.md`, "The owner's standing rules", "Agents"; this page holds the table, the evidence, the trial and how to spawn.

**Every spawn names its model and effort** (Agent tool: `model` and `effort`; Workflow `agent()`: `opts.model` and `opts.effort`). Leaving them out inherits the session's: in the audited week 170 of 741 agents ran at the session's xhigh ($777) although the rule said high.

**Which version a name starts (owner, 2026-12-21: agents run on the newest Opus and Sonnet).** Name the family, `opus` or `sonnet`, never a version: Claude Code starts its newest one, and the Agent tool's `model` takes only family names. Since Claude Code 2.1.354 that is Opus 5.6 and Sonnet 5.6 (checked 2026-12-21: a `sonnet` agent reported `claude-sonnet-5-6`, and a main session set to `opus` runs `claude-opus-5-6`), at the prices of 5.5. After a Claude Code update, `grep -o '"model":"claude-[^"]*"'` on an agent's transcript shows what it ran on. Haiku is pinned to 5.5 in `summarizer`, since its price holds for that version only. The tiers below were measured on 5.5. Anthropic's notes say an effort level does not mean the same amount of thinking on 5.6, so a tier changes on our own results, not on the version.

## Spend on building, not checking (owner, 2026-12-05)

The session of 2026-12-04 evening to 2026-12-05 noon spent about $50 on 55 agents and about $17 in its main conversations (API-price estimates by `tools/mission/cost.py`) for 21 merges, none of them game code. By role: checks 39%, fixes 21%, rechecks 13%, builds 14%, the rest 13%. Two Opus-high checks ran on every tool branch; 19 checks found 4 must-fix problems, 26 should-fix and about 60 nits, and every finding became a fix agent, a recheck and a second ship (8 of 9 features landed as a build PR and then a fix PR). The checks' ideas put 95 idea rows on the Running page in one round. A `decisions` mod port ($3.05) was lost when a reboot cleared `/tmp`. The owner's answer, "implement those changes and any that save tokens and produce more work":

1. **Small changes stay in the main session.** A tool, test or docs change under about 100 lines is written there, with no agent: an agent starts with 55-110k tokens of context, about $0.50 before its first step, and its result still has to be read.
2. **One check at most for a tool, test or docs branch, none under about 100 lines.** The check runs once, on the tier the table below gives (Opus high after a Sonnet or medium build). Gameplay, saved-data, networking and API changes keep their xhigh review (rule 9); nothing about those changes.
3. **Only a must-fix finding is fixed, in the same branch, before it lands.** The builder (or one fix agent) fixes it and `tools/ship.sh` lands the branch once; no recheck, since the fix is gated by `tools/verify.sh` and its fault check like any code. Should-fix and nit findings go into the branch's progress note as one line each ("Left: ..."), and a should-fix that is a real bug gets a `docs/known-issues/` file instead of a PR.
4. **A check reports findings only; any agent reports one idea at most,** the one that saves the most time, in its result (rule 10 still applies: the idea is said, not built). The session that spawned it decides whether it goes on the Running page.
5. **Work that must outlive a reboot is committed in its worktree** (a WIP commit on its branch is fine) **or kept in `~/Projects/reclaimer-audit/`,** never only under `/tmp`, which a reboot clears.
6. **A workflow lane is build, then (if due) one check, then land:** at most three agents a feature, and usually one. The pattern is under "How to spawn".

## The table

| Task | Model, effort | Tag | Why |
|---|---|---|---|
| Review of a gameplay, saved-data, networking or API change (`reviewer`) | Opus xhigh | `opus-xhigh` | About 95% of review findings were real (39 of 46 fixed, 5 agreed). The two biggest catches, the BLOCKER in `review:tilted-crew-view` and heavy.sh on btrfs in `check:queue-safety`, both ran at xhigh. Reviews are 2.4% of spend. |
| Verifying findings (audit and perf `verify:*`) | Opus high | `opus-high` | Judgment pays most here: the perf survey kept 3 of 12; one perf find had 5 of 21 refuted. Never a cheaper verifier than the finder. |
| Reproducing a bug, design, plan, judge, critic, adversarial (`attack:`, `probe:`) | Opus high | `opus-high` | Judges caught false claims in drafts that became owner-facing rows; attacks on the guard are security work. |
| Audit and perf finders (`find:`, `audit:`, `gap:`, `triage:`) | Opus high | `opus-high` | The adversarial check split them from plain lookups ($110 of the $235 research spend): a cheap finder only moves work to the verifier. |
| Building gameplay, saved-data, networking or API code | Opus high | `opus-high` | 25 of 25 reached main, yet every reviewed build still had real defects, and 5 builders caught spec errors. Always followed by the xhigh review. |
| The one check of a branch built on Sonnet or at medium, when it is due (over about 100 lines; see above) | Opus high | `opus-high` | So that the cheaper build's defects are seen; this is also how the trial is measured. |
| Client and UI builds (control tab, `cp-*`, holo views) | Opus medium | `opus-medium` | 24 of 27 landed; the failures were process (ship refusals, the heavy queue, the guard). 12 of 27 had to notice a wrong spec, so not Sonnet. |
| Other checks (after an Opus-high build), one a branch | Opus medium | `opus-medium` | 40 of 45 checks found something, mostly untested branches and note claims: mid-level judgment. |
| Landing, fixing review findings, finishing | Opus medium | `opus-medium` | Judgment shows when findings must be weighed; all 7 stalls were heavy-queue waits that no model avoids. |
| Tool, test, docs and debug-command builds | **Opus medium** (Sonnet high until the trial ended, 2026-12-05) | `opus-medium` | 54 of 55 landed; `tools/verify.sh`, `tools/fault.py` and `tools/ship.sh` gate them mechanically. |
| Kit-restyle steps (`vkit-*`) | **Opus medium** (Sonnet high until 2026-12-05) | `opus-medium` | The same pattern step after step, a detailed plan and a client look: the best place to try Sonnet on UI. |
| Plain read-only lookups (`read:`, `map:`, `scout:`, `gather:`, `extract:`, `look:`, `measure:`, `shots:`; the `explorer` type) | **Sonnet medium** (kept after the trial) | `sonnet-medium` | The biggest single bucket by runs (101). Finders are not in it. |
| Records, page rows, CI records, splitting rows | **Sonnet medium** (kept after the trial) | `sonnet-medium` | 11 runs, all returned, under 1% of output. |
| Section summaries (the `summarizer` agent, the `section-summaries` skill) | Haiku 5.5 low, Sonnet medium retry for the refused sections only (owner, 2026-12-04) | `haiku-low`, `sonnet-medium` | One batch at a stretch's end: the packs and the result are files, the agent has only Read and Write, and the validator (`tools/mission/summaries.py`) refuses what the records do not say. Packs stay under 60K tokens an agent. |
| A hard issue, stuck after an Opus try | Fable 5.2 medium | `fable-medium` | The owner's rule of 2026-11-12, unchanged. |
| The main session | the owner's choice | | Not part of this rule. |

## The audit's headline numbers (the Omen, 7 days to 2026-12-03)

- $3,624 at API list prices (a stand-in for plan use): main sessions 42%, workflow agents 38%, other subagents 21%. Opus 5.5 was 93% and Sonnet 0%.
- Cache rewrites after a 5-60 minute gap, when an agent's 5-minute prompt cache expired during a heavy-queue or Gradle wait: about 105M tokens, about $525, 14.5% of the week. Hence `tools/heavy.sh --wait` (heavy-wait-warm) and the 4-minute limit.
- Every agent starts with about 51k tokens (workflow median 51,357); the Artifact tool's definition alone is about 11.5k. Hence the lean types below.
- 19 duplicate verifies, 24 extra ships and 25 repeated fault runs in 25 hours; the heavy lock ran 907 minutes against 3,073 queued. Hence ship.sh skipping a verify that already passed for the same tree (ship-skip-verified).
- Savings, as corrected by the adversarial check: process changes $570-950 a week, tiers $150-250 (naming the effort on every spawn alone is about $58, not the proposal's $100-175), about $750-1,100 in all (about 25%).

## Lean agent types

`.claude/agents/builder.md` (writes code: Bash, Read, Edit, Write, Glob, Grep, Skill, WebFetch, ToolSearch, StructuredOutput) and `.claude/agents/explorer.md` (read only: the same less Edit and Write). Both leave out Artifact (about 11.5k tokens), ArtifactData, ArtifactComments, SendFeedback, ReportFindings, ListAgents and SendMessage. A decision a builder finds goes in its result; the session that spawned it puts it on a page.

From https://code.claude.com/docs/en/sub-agents.md (read 2026-12-03, Claude Code 2.1.332 here):
- `tools` is a comma-separated string or a YAML list; left out, the agent inherits every tool. An entry that names no tool is skipped (only a list where nothing resolves fails to launch), so listing `StructuredOutput` and `ToolSearch` is safe either way.
- `model` and `effort` in the frontmatter are fallbacks: a per-call `model` or `effort` beats them, and `CLAUDE_CODE_EFFORT_LEVEL` beats both (this machine sets neither it nor a cache TTL variable).
- `experimental: { cacheTtl: 1h }` gives one agent type a 1-hour prompt cache (v2.1.248 or later; ignored while the plan is on usage credits). `FORCE_PROMPT_CACHING_5M`, `CLAUDE_CODE_SUBAGENT_PROMPT_CACHE_TTL` and the `subagentPromptCacheTtl` setting override it, so leave those unset. The builder has it: the adversarial check put the net gain of a 1-hour cache for build roles at about $69-103 a week each, after the dearer writes.
- The `reviewer` keeps `model: opus` with `effort: xhigh`.

**Unproven** (no Workflow tool in the lane that wrote this): whether a Workflow `agent()` with `agentType: 'builder'` honours the `tools` list and the `cacheTtl` field, and whether it still gets its StructuredOutput tool. The workflow reference says `agentType` resolves "from the same registry as the Agent tool" and "composes with schema (the custom agent's system prompt gets a StructuredOutput instruction appended)", which suggests yes; `StructuredOutput` is listed in `tools` in case the list filters it. Check it on the first workflow that uses a lean type: the agent's transcript (`agent-<id>.jsonl`) shows its tools in the first request and its cache writes as `cache_creation.ephemeral_1h_input_tokens`.

## How to spawn

```js
// a tool build, on the lean builder type
const r = await agent(`Build ... in the worktree /home/void/Projects/reclaimer-wN ONLY. Commit as you go (a WIP commit is fine),
  so the work survives a reboot. Do not land it. Report at most one idea.`, {
  label: 'build[opus-medium]:my-slug',
  model: 'opus', effort: 'medium', agentType: 'builder',
  schema: RESULT_SCHEMA,   // includes linesChanged
})
// one check, only for a branch over about 100 lines: Opus high, because the build ran at medium
let musts = []
if (r.linesChanged >= 100) {
  const c = await agent(`Check the branch my-slug ... Report findings only (must, should, nit), no ideas.`, {
    label: 'check[opus-high]:my-slug', model: 'opus', effort: 'high', agentType: 'explorer',
    schema: CHECK_SCHEMA,
  })
  musts = c.findings.filter(f => f.severity === 'must')
}
// fix only the musts, in the same branch, then land once; should and nit findings go into the note as "Left:" lines
await agent(`In /home/void/Projects/reclaimer-wN on my-slug: ${musts.length ? 'fix these must-fix findings: ...; then ' : ''}add the
  should/nit findings as "Left:" lines in the note, and land it with tools/ship.sh.`, {
  label: 'land[opus-medium]:my-slug', model: 'opus', effort: 'medium', agentType: 'builder',
})
```

An Agent tool call passes the same: `subagent_type: "builder", model: "sonnet", effort: "high"`, with the tag in its description. Pass the rule on in the prompt: the 4-minute limit (`tools/heavy.sh --wait`), rule 10 (one idea at most), commit-as-you-go, and the debug-tools lookup.

**Heavy or light, in every lane prompt (2026-12-03, n1203u-da-lane-light-lock).** Compiles, unit tests (`fastTest`) and unit faults go through `tools/light.sh`, which runs beside the heavy job. Only clients, GameTests, GameTest faults, `runData`, verify and ship go through `tools/heavy.sh`, and a PR's look and its GameTest faults share one heavy script. Never write "every Gradle step goes through heavy.sh". The vanilla kit 3 lane of 12-03 was told just that. It took 13.1 h: 59% of that time it waited for the heavy lock, which was full for 8 hours with five lanes on it; 29% went to running heavy jobs, and 12% to the model's own steps. 40 unit-only jobs waited 148 min for 36 min of work. A lane whose plan fans out gets a second worktree once the lock has room. A faster model would not have shortened it.

## The trial (ended 2026-12-05)

**Ended by the owner on 2026-12-05,** after a spend review of 12-04/05. The build tiers failed two undo measures: 8 Sonnet-high tool builds all reached main, but 8 fix-up merges named them (undo at 2), and two checks a branch found more than 3.3 problems on most of them. Most of those were should-fix and nit findings that the old process landed as separate PRs, but there were also 4 real must-fix problems (3 in `mission-ended-known-wait`, 1 in a `decisions` mod port). So tool, test, docs, debug-command and kit-restyle builds moved to Opus medium. The lookup and record tiers met every measure (no wrong fact from a lookup reached a build or a row), so Sonnet medium stays for them, no longer on trial. The table and the steps below are kept as the record.

On trial: Sonnet high for tool, test, docs, debug-command and kit-restyle builds; Sonnet medium for plain lookups and records. Everything at Opus is not on trial. Every Sonnet build is followed by its check at Opus high.

| Measure | Baseline (7 days, all Opus) | Undo that tier if |
|---|---|---|
| Builds reaching main | tool class 54/55 (98%); UI class 24/27 (89%) | Sonnet builds under 85%, or 2+ stalls not caused by the heavy queue |
| Problems the Opus-high check finds per branch | 2.2 (99 in 45 checks) | above 3.3, or a behaviour bug (not a test gap or note line) in 2+ trial branches (baseline: 1 in 55) |
| Fault chains | 46 of 46 caught | any unexplained surviving fault that lands, or a fault check skipped |
| Re-ships per branch | about 22% for UI | above 35% |
| Spec errors | UI builders flagged 12/27 | a check or review finds a Sonnet `vkit-*` builder that followed a wrong spec into code |
| Fix-up merges naming a trial branch within 3 days | 0 | 2 or more |
| Lookups, judged by whoever reads them | no complaints | a lookup's wrong fact reaches a build or a page row |
| Cost per landed branch, by tier | the class median in `agents.csv` | not at least 25% lower |
| The owner's spot check | none | the owner reads 3 trial PRs and finds any worse than usual |

Undo is per tier, back to Opus medium: a failed build measure moves tool, test, docs, debug and kit builds to Opus medium; a failed lookup measure moves lookups and records to Opus medium. A tier that passes stays, without "(trial)".

### Reading it at the end

1. Copy `~/Projects/reclaimer-audit/token-audit-1203/` to a new folder (for example `token-audit-1205/`), so the baseline stays.
2. In the copy, set `OUT` at the top of `process-waste-scripts/analyze.py` to the copy, then run `python3 process-waste-scripts/extract.py process-waste-scripts/files.jsonl` and `python3 process-waste-scripts/analyze.py`. They read the last 7 days of transcripts, so run them on 2026-12-05 and compare the two trial days against `waiting_agents.csv`, `starts.csv` and `cache_expiry.csv` (agent starts, wakes, idle time).
3. `adversarial-scripts/main_context_cap_sim.py` re-runs the main-session context figures.
4. The census and quality tables (`summary.json`, `agents.csv`, `quality_agent_runs.csv`, `quality_by_type.json`) were made by agents whose scripts are not in the folder: rebuild them by the definitions in `README.md` and `README-quality.md`, filtered by the tier tag in each label, and fill the trial table above.
5. `~/Projects/reclaimer-audit/collect.py REPO OUTDIR` collects the merges from git (builds reaching main, fix-ups naming a trial branch).
6. Report each measure, pass or undo, to the owner, with `/usage` before and after.
