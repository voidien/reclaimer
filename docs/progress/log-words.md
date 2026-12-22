## 2026-12-22: Two logs say what opens at them (`log-words`)
- The Starship's log no longer speaks of a frigate-sized body: "The drafts for a hull are complete: a helm, engines, room to stand inside." (row n1222y-q-log-starship). The log of the Dyson Sphere's third tier names the Jump Drive and a core to stand beside it in place of the Titan (row n1222y-q-log-dyson3). Text only: no unlock moved.
- Tests: `MilestoneTextTest.whatALogSaysIsDraftedOpensThere` holds what the two logs name to the milestone of its recipe (Helm, both vessel thrusters, Jump Drive, Core Mk IV). Seen to fail: the Helm opened at Expansion, the Jump Drive at Dyson tier 4, and the helm left out of the words (three of three).
- Not seen in a client: words in an existing log page, no layout changed.
- Known issues: none.
