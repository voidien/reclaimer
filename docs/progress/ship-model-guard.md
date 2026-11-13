# ship-model-guard: tools/ship.sh refuses a model's name (i135)

**Done (2026-11-13):** `tools/ship.sh` stops a branch when a commit on it, the merge title or the body names a model: a `Co-Authored-By:` line for Claude or Anthropic, or Claude followed by one of the four model family names. It prints the lines, each marked with its commit, `title:` or `body:`, and says how to take them out. A `Claude-Session:` line is fine. Nothing was merged or pushed when it stops. Main's last 400 commits carry no such line, so no branch is stopped that wasn't already against the rule.

i135 asked that handoffs take the commit footer from `HANDOFF.md`, not from the harness's attribution reminder. The handoff mod (`~/.claude/mods/handoff`) is shared by every project and only asks the model to sum up the conversation, so it is left as it is. The guard catches the line whatever a handoff says.

**Tests:** `tools/test_ship.sh` has a new case: a commit with a `Co-Authored-By:` line naming a made-up model stops the ship and shows the line, an amended commit with only `Claude-Session:` goes on, a body or a title naming a model stops it, and the clean branch lands. A body that only mentions the trailer in prose lands: the trailer must start a line. Faults, each caught: the refusal turned off (`if false`), the body left out of the scan, the title left out of the scan, and the pattern no longer anchored to the start of a line.

## Decisions pending (for the owner)
- **i135 is a guard in `tools/ship.sh`, not a change to the handoff mod.** The mod is shared by every project; the guard holds whatever a handoff or a reminder says. Running page row `n1113e-i135-guard`.
