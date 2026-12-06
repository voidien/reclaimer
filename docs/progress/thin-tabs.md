## UI redo: the terminal's tab bar in kit 3's thin look (2026-12-06, thin-tabs)
- The owner, in the 12-05/06 stretch, looking at control-tab-state's shots: some buttons were "not clean". The cause: every `KitButton` outside the Replicator and the lectern still drew kit 2's button picture (`kit/button`, 70 x 20, nine-sliced), and squeezed to the tab bar's 14 px its cyan studs and circuit lines sat behind the letters. The owner said yes to the tab bar and the Control tab's button now, the rest later.
- **What changed:** `client/screen/AiTabs.add` makes every tab `.thin()` (the redo's "terminal's tab strip" step), so the bar reads the same on the Inventory, the Replicator and the Control tab; `client/screen/ControlScreen`'s "Open screen" button is thin too. The Replicator already made its tabs thin; now it need not.
- **Tests:** `AiTabsTest.everyTabTheBarAddsIsThin`. Seen to fail: with `.thin()` taken off the tabs (`tools/fault.py`, unit), "every tab in the thin look ==> expected: <true> but was: <false>"; 1 of 1 caught.
- Client look: CLIENT_LOOK.
- Left: the other screens' buttons (the Inventory's own, the Fabricator, Gravity Generator, Monolith, Probe, Station Anchor and Station Core) still draw kit 2's picture; each goes thin with its screen's redo step.

## Decisions pending (for the owner)
- n1206a-da-thin-buttons-rest: decided alone, yours to undo: the other screens' buttons go thin screen by screen, each with that screen's redo step, not in one sweep now. Why: the plan's order, and each screen's look is checked once, with its own layout.
