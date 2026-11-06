## The Replicator's queue marks a job that can't be read back
- **Why:** the owner's design call of 2026-11-06, "mark unreadable Replicator jobs in the queue". The server gives such a job back when it reaches the front (`docs/progress/replicator-unreadable-refund.md`); until then it sat in the queue as an empty slot with a progress bar.
- **Done:** a red "?" in its slot and "Unreadable: given back" where its bar would be (`ReplicatorScreen`, lang `replicator.void_reclaimer.unreadable`).
- **Client check:** not yet run.
