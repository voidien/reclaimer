## Tests: every wither keeps the unread entries (2026-11-12)
The owner's yes to idea i145 (the reviewer's idea; `docs/approved-ideas.md`, "Tests and CI"); struck there.
- `WithersKeepUnreadTest` finds, by reflection, every public method of `BodyData` and of `ReplicatorData` that returns its own type (`withSection`, `plusPending`, `withoutUnlocked` and the rest), calls it on an object that keeps unread entries, and fails naming any method that lost one. A new method is covered the day it is written.
- `BodyData.withUnread` is left out by name: replacing them is its job.
- A third test proves the check can fail, with a stand-in record whose one bad method drops the list.
- The Fabricator is not covered: it keeps its unread lists in the block entity's own fields, not in a value that methods rebuild.
- It boots the game, so it is on `fastTest`'s exclude list in `build.gradle` and runs in `./gradlew test`.
- No change to the game.
