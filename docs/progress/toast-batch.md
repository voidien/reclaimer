## A flood of milestones shares one toast (i172, 2026-11-12)

- **What:** four or more milestones reached in one sync (a `showcase kit`, a command, an addon granting many) now show one toast, "N logs recovered", with the designs they brought together and the Replicator key, where each queued its own ten-second toast before. Three or fewer keep a toast each. With no designs among them the toast reads "Press R to read them in the Codex." and R opens the Journal, as a single log-only toast does.
- **How:** `MilestoneToast(List)`, `MilestoneToast.batched` and `BATCH_FROM = 4`; `ClientReplicatorController.onSync` asks it. Two lang keys: `toast.void_reclaimer.logs`, `toast.void_reclaimer.read_all`. `MilestoneToastTextTest.aFloodOfMilestonesSharesOneToast`. Client only.
- **Seen in the client:** six milestones revoked, then `showcase kit`: one toast, "6 logs recovered. A new design. Press R to open the Replicator."

## Decisions pending (for the owner)

- **A shared toast from four milestones on.** Two or three at once still get a toast each, since their log titles are worth reading and thirty seconds of toasts is bearable; four would hold the corner for forty. Say another number if you want one.
- **The shared toast names no log.** It says how many came; the titles are in the Journal. It could list the first two titles instead.
