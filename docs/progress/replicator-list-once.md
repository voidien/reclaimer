## 2026-12-23: the Replicator sorts its list once a tick (`replicator-list-once`)
- The open tab's designs were copied, filtered and sorted anew at each of several calls a frame, and by each row a tick. `ReplicatorScreen.recipesForTab` keeps the list until the next tick, or until the tab, the typed text or the Replicator's state changes. What the list shows is the same.
- Tests: none new, the list's order is `DesignSearchTest`'s.
- Client look: the survival session, the Replicator's list, search and queue as before.
