## A flood of milestones shares one toast (i172, 2026-11-12)

- **What:** three or more milestones reached in one sync (a `showcase kit`, a command, an addon granting many) now show one toast, "N logs recovered", with the designs they brought together and the Replicator key, where each queued its own ten-second toast before. One or two keep a toast each. With no designs among them the toast reads "Press R to read them in the Codex." and R opens the Journal, as a single log-only toast does.
- **How:** `MilestoneToast(List)`, `MilestoneToast.batched` and `BATCH_FROM = 3`; `ClientReplicatorController.onSync` asks it. Two lang keys: `toast.void_reclaimer.logs`, `toast.void_reclaimer.read_all`. `MilestoneToastTextTest.aFloodOfMilestonesSharesOneToast`. Client only.
- **Seen in the client:** six milestones revoked, then `showcase kit`: one toast, "6 logs recovered. A new design. Press R to open the Replicator."

- **The owner's answers (2026-11-12, the running page):** a shared toast from three milestones on (it was written as four), and the toast gives the count only, no titles.
