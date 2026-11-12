## The picker correction, moved to where it belongs (2026-11-12)

- Docs only. `picker-note` (4745a177) edited `PROGRESS.md` by hand, which only the fold may write (the guard said so after
  the ship). That edit is taken back out here, word for word, and the correction is the idea below.

## Ideas for the owner

- **Correction to i023's idea about the picker:** the seat's picker shows eight shells a page and has a next-page button
  (`ShellPickerScreen.ROWS_ON_A_PAGE`), which I missed in the test client; a `link spawn` shell was most likely on a later
  page, so there is nothing to fix. The test world's list is long with old wrecks: a debug command to forget wrecked shells
  would shorten it.
