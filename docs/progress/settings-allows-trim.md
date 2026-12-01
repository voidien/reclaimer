## Tools: the project settings drop the GitHub and deleted-tool permissions, and the commit-commands plugin is off (2026-12-01)
Answers n1201a-r-settings-allows (both boxes: "Remove the GitHub and deleted-tool permissions" and "Also turn off the commit-commands plugin").
- **What changed in `.claude/settings.json`:**
  - The seven `gh pr ...` and `gh run ...` allows are gone. The guard refuses every GitHub call anyway (GitHub suspended the account on 2026-11-03), so they allowed nothing and misled whoever read them.
  - The `tools/pr.sh` allow is gone: that tool was deleted when the forge replaced GitHub.
  - The commit-commands plugin is turned off (`false`, not removed, so turning it back on is one word). The owner said on 11-07 never to use its /commit or /commit-push-pr; with the plugin off, nobody can pick them by mistake.
- **Not changed:** the other allows (Gradle, the test tools, `tools/land.sh`, the read-only git commands, `git push origin --delete`) and the other plugins.
- **Tests:** none run the settings file; it was checked to be valid JSON.

## Decisions pending (for the owner)
- None.
