## DebugScreensTest catches an entry taken out of the list (2026-11-15)
- `DebugScreensTest`'s opener scan reads all of `DebugScreens.java`, so an entry taken out of `DebugScreens.ENTRIES` while its method stayed left a screen with no way to open it and every test passing (a known issue from the screen opener PRs). A new test, `everyMethodThatMakesAScreenIsUsedByAnEntry`, finds each method there that makes a screen and asks that an entry of the list uses it.
- Tests only; no game code.

## Known issues
- This replaces the known issue "An entry removed from `DebugScreens.ENTRIES` while its opener method stays is not caught (the scan reads the source, not the list)".
