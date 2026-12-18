## Tools: heavy-chain, `tools/heavy.sh --chain 'STEP' 'STEP' ...` runs chained heavy steps under one ticket (2026-12-18, heavy-chain)

- `tools/heavy.sh --chain 'STEP' 'STEP' ...` runs the steps, each a shell command in one argument, one after another under one ticket and one hold, stopping at the first that fails with its status. Before, `tools/heavy.sh A && tools/heavy.sh B` took a new ticket at the back for B: on 2026-11-30b a chained ship waited about an hour behind eight jobs queued while the first one ran.
- It is `--batch` with the steps on the line: written one a line to `$lock.chains/PID.batch` (files older than two days are removed) and run by `tools/heavy-batch.sh`, so `go GOFILE` steps work and a step that names `tools/heavy.sh` is refused. A step that is empty, holds a line break or starts with `#` (which a batch would skip or split) is refused with status 2 and no ticket, as is a chain with no steps.
- One job-log line for the whole chain, its command `heavy-batch.sh chain: STEP && STEP ...`, so `--log` and the `--queue` guesses count it as the kind `heavy-batch.sh`, the same as a batch. With two slots, the chain takes the whole machine when any step names a whole-machine job.
- `docs/debug-commands.md`: a "what you want" row and a `heavy.sh --chain` row. `docs/debug-tools-backlog.md`: the n1130y-heavy-chain line is removed.

Tests: `tools/test_heavy.sh`, 12 new checks: a job asking while the first step runs waits for the whole chain; a failing step stops the chain with its status and names the steps that did not run; one job-log line; the five bad steps and the empty chain are refused before anything runs; no ticket is left; the whole-machine rule. Seen to fail: 6 of 6 faults in `tools/fault.py --file` (the job-log text, only the first step written, and each of the line-break, empty, `#` and whole-machine rules removed).
Not seen in a client: a tool only.
Closes: n1130y-heavy-chain
Left: the ship checks that run before the queue (the `Closes:` refusal, the look guard's whole-machine call) read only a plain command's words, not a chain's or a batch's steps. A chained ship that would be refused is still refused by `tools/ship.sh` in its hold, but only once its turn comes.

## Decisions pending (for the owner)
- n1218h-da-chain-form: decided alone, yours to undo: the form is `--chain 'STEP' 'STEP' ...`, one argument per step, run through the existing `tools/heavy-batch.sh`, so it behaves exactly like `--batch` (go gates, the heavy.sh refusal, statuses) and avoids a second runner.
- n1218h-da-chain-log: decided alone, yours to undo: the chain is one job-log line, `heavy-batch.sh chain: STEP && STEP ...`, and not one line per step: it is one hold with one wait, and `--log`'s wait totals stay honest.
