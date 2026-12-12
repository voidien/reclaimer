## Docs: an idea from the play-test bundle checks (2026-12-12, ideas-1212-late)

- One idea from checking `bundle-on-leave` in a real client and on a dedicated server: a game that crashes makes no bundle until the tester plays again and leaves a world (or runs `/vrclient record bundle`). Row `n1211w-idea-bundle-after-crash` on the Running page (Later recommended).

## Ideas for the owner
- (n1211w-idea-bundle-after-crash) **Make the play-test bundle on the next launch after a crash:** with `-Dvoid_reclaimer.record=true`, a crash report newer than the last bundle, found when the game reaches the title screen, would make the zip there (the crashed game's log is in `logs/*.log.gz` by then), so a tester who crashed and gives up for the night still has one to send. Now they must start again, join a world and leave it (`bundle-on-leave`), or run the command. Debug only, client only. (section: tooling)
