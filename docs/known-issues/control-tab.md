area: UI and HUD

A spectator's Control tab reads "Reading your network..." for as long as it is open: the tab asks for the far screens list (`AskFarScreensPayload`) as it opens, and the server answers nobody in spectator mode, so no rows and no empty line ever come. Nothing else is wrong: the tab still switches and closes. The fix is planned: the server sends a spectator an empty list, so the tab shows its empty line (`far-ask-limit`, which deletes this file). (`control-tab`, 2026-12-03)
