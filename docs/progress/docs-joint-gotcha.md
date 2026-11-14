## 2026-11-13: Docs: a speed set as a Sable joint is made is lost, and the merge counter
- **The gametest skill** (`.claude/skills/gametest/SKILL.md`): a ship given a speed in the same tick a Sable joint is made to it does not move at all; wait a few ticks after the joint, then push. Found by tug PR 4's test and the tug bench (both wait 5 ticks now).
- **`HANDOFF.md`'s merge counter:** 4 code merges since the full CI on 2ac78f7d (080f9e5c, cc9fcbd7, d2a5a9f5, 8f7834d7). Tug PR 5 set it to 2 just before the T14's cc9fcbd7 landed beside it, so each later bump stayed one short.
