area: UI and HUD

The Control tab reads its rows once, as it opens, as the far screens list does: a row can stay lit after its machine has left the network's reach (a relay switched off, the body flown away) until the tab is opened again. A click on it is still checked by the server, which refuses and says why on the action bar. The fix is planned: the tab asks again every 2 s while open and keeps the scroll on the same rows (`control-live-rows`, which deletes this file). (`control-tab`, 2026-12-03)
