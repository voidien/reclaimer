## `link break-home` and `link mend-home` (2026-11-19)

The approved idea `n1117h-break-home-debug` (the owner, 2026-11-19, the ideas page). The refusals for a main body that can't be read (the wake, a hop out of a drone body, a Titan's rejoin) were tested with a damaged tag built by hand and couldn't be seen in the game.

- `link break-home <player>` (`debug/HomeBreak`) moves the main body's `body` out of the way, under `vr_debug_broken_body` in the same tag, which `BodySnapshot.load` refuses as it refuses a body it can't read; `link mend-home <player>` moves it back and says whether it reads again. The rest of the link is kept as it was. The tag stays in the player file, so a break outlives a restart and nothing is lost. Each refuses a player with no link, and what is already so (breaking a broken main body, mending one not broken by it).
- Test: GameTest `LinkSwapGameTests.breakHomeAndMendHomeMakeTheMainBodyUnreadableAndBack`: no link, nothing to do; broken, the main body can't be read, the rest of the link is the same and the wake refuses it; a second break and a mend of an unbroken one are refused; mended, it is the same tag again and wakes; a main body damaged by other means, with no body at all, is left alone.
- Seen to fail: 4 of 4 faults caught (`tools/fault.py`): `break-home` leaving the body readable, `mend-home` leaving the copy set aside in the tag, the guard for a home with no body cut (the command then fails on the missing body instead of saying so), the link's number changed by the rebuild.
- Not seen in a client: chat lines and a tag in the player file, checked by the GameTest.
- Docs: `docs/debug-commands.md` (`link break-home`, `link mend-home`); `docs/approved-ideas.md` drops the row.
