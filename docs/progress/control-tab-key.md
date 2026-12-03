## Client: the Control tab gets its own key, "Open Control Tab", unbound at first (2026-12-03, control-tab-key)
- From row(s): n1202k-ui-terminal-key (the other tabs get new keys left unbound, and the open tab's key closes it); the Control Panel plan's PR 5 (`cp-trial-rows`: the decide-and-log rule holds for this phase, so each choice below is a Running Decisions row).
- **What changed:**
  - `client/input/ModKeyMappings.CONTROL_TAB` (`key.void_reclaimer.control_tab`, "Open Control Tab"), in-game context, unbound, registered after the Codex tab's key.
  - From the game (`ClientReplicatorController`): it opens the AI's screens on Control through `AiTabs.route`, as the Body's and the Codex's keys open theirs.
  - From the Replicator's screen (its recipes, the Body tab or the Codex) it opens Control; from the Inventory (`BodyInventoryScreen`) too, which now opens every tab key's target through `AiTabs.screen` (the Replicator's start for Body and Codex, `ControlScreen` for Control) instead of always the Replicator's screen; from Control itself it closes, as K does.
  - The Codex's Replicator page lists the key beside K and the Codex tab's key (`BuiltinCodex`, the generated `codex/replicator.json`); `en_us.json` by `runData`.
  - `docs/design/ui.md` ("Terminal keys") says so.
- **Tests:** `KeyLabelCaseTest` passes with "Open Control Tab"; `BoundKeysInTextTest` checks the Codex page's new key is one of ours. No new test: the routing is `AiTabs.route` and `AiTabs.closes`, tested already (`AiTabsTest`), and the rest is a screen's key handling, seen in the client.
- **Seen to fail:** 2 of 2 faults caught (`tools/fault.py`): the generated label made "Open control tab" (`KeyLabelCaseTest`: "keys named in lower case: [control_tab ...]"); the Codex page's key renamed `key.void_reclaimer.control_tabs` (`BoundKeysInTextTest`: "keys names no key mapping of ours").
- Client look: the key bound by hand to `;` in the worktree's `run/options.txt` (put back to unbound after): at GUI scale 3 and 2, with JEI's list shown and hidden (Ctrl+O), `;` opened the terminal on Control (Control lit) from the game, from the Replicator's recipes, from its Body tab (lit before the press) and from the Codex, and from the Inventory; `;` on Control closed it, as K does; K then reopened it on Control.
- **Known issues:** none.

## Decisions pending (for the owner)
- (n1203j-da-control-tab-key-name) The key is named "Open Control Tab" and left unbound at first, as "Open Body Tab" and "Open Codex Tab" are (wording; n1202k-ui-terminal-key gave the other tabs unbound keys).
- (n1203j-da-control-tab-key-codex) The key is listed on the Codex's Replicator page, after K and the Codex tab's key, where the terminal's keys are listed, not on a page of its own.
