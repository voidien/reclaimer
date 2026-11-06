## Fix: the Replicator queue's text stays inside the panel
- The client check of `replicator-unreadable-mark` (landed earlier on 2026-11-06 without one) found its "Unreadable: given back" label running past the cancel "x" and out of the queue panel. It now wraps onto two lines inside the row (`ReplicatorScreen.renderQueue`).
- The same check found the "drag to reorder" hint, drawn beside "Queue 3/5", running out of the panel too. It is drawn under the last job now; five jobs still leave its line above "Output".
- Checked in the headless client: two Salvage Tool jobs and an unreadable one, then a full queue of five.
