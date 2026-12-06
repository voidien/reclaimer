## Control Panel: the Control tab asks for its rows again every 2 s (2026-12-06, control-tab-live)
- The owner's Build-it `n1205f-idea-control-tab-live`, built at the owner's period of 2 s (`cp-live-rows`) rather than the idea's "every second or so": `client/screen/ControlScreen` asks for its rows and the far list again every 40 client ticks while open (`ControlLayout.asksAgain`), so a row's state and the picked row's detail pane follow the machine, and a row whose machine left reach dims. Each answer relists the tab with the pick and the scroll kept on the same place, as before. The server answers each player at most once in 10 ticks (its `AskLimit`s), so a client asking faster costs nothing more.
- This is the re-ask half of the plan's PR 63 (`control-live-rows`): its other half, keeping the pick by block id across a ship's assembly, waits on `control-rows-ids` and `block-identity`.
- Known issue `control-tab-2` (a row stays lit after its machine left reach, until the tab is opened again) is fixed and deleted.
- Tests: `ControlLayoutTest.anOpenTabAsksAgainEveryTwoSeconds`. Fault: the first tick asking at once, caught.
- Docs: `ui.md` (the Control tab line), the class docs.
- Decisions pending: None (the period is the owner's).
