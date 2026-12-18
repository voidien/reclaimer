## Tools: the heavy-lock test asks the real kernel on btrfs (2026-12-18, heavy-test-real-btrfs)

From the debug-tools backlog (n1201d-heavy-test-real-btrfs, approved Later; built under the standing yes for test helpers at a stretch's end, with no approved work left).

- `tools/test_heavy.sh` now also holds a real lock under the checkout's `build/` when that is on btrfs or overlayfs and `/tmp` is not (the Omen: `/tmp` tmpfs, `build/` btrfs), and checks that `heavy.sh --queue`, reading the kernel's own `/proc/locks`, names the holder, and reads the lock free once it ends. The stand-in table above it copies that kernel's device split; this asks the kernel. Elsewhere it prints why it was skipped.
- Tests and seen to fail: `lock_table` matching on the device alone (the bug of 2026-12-01): the new check failed ("a real lock on btrfs: the kernel's table names its holder"), as the stand-in's did.

Closes: n1201d-heavy-test-real-btrfs
Not seen in a client: a tool test only.
Left: on a machine whose `/tmp` is btrfs too the check is skipped; the stand-in table covers it there.

## Decisions pending (for the owner)
- None.
