## Click rewind: an open screen on a fast ship stays open (2026-11-13)
The owner's answer on the Running page (`n1113y-rewind-where`, "Screens too: an open screen stays open while it was in reach half a second ago"): a player's open screen is checked for reach once a tick (`stillValid`, from `ServerPlayer.tick`), and inside that check a reach test that refuses a block aboard a ship now gets the click rewind (`ClickRewind.screenCheck`, `mixin/ScreenStillValidMixin` wrapping the tick's call, `mixin/ScreenReachMixin` on `Player.canInteractWithBlock`'s result). Only that check: a reach test asked anywhere else, the click checks' "plain" one included, is left as it was. Same window as clicks (`ships.clickRewindTicks`, 10; 0 turns both off).

Test: `ClickRewindGameTests.anOpenScreenOnAFastShipStaysOpenWhileItWasInReach` (a chest's screen on a deck flying off at 30 blocks a second: the plain check refuses it eight ticks on, the screen stays open past that and closes once the chest was out of reach for ten ticks; it closed on tick 15). Seen to fail with the rewind taken out of the reach check, with the tick's check no longer marked a screen's, and with every reach check marked one (`tools/fault.py`).

## Decisions pending (for the owner)
- None.
