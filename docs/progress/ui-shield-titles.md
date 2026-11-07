## UI 6.5c: the Climate Shield's title, the low-power warning sound (2026-11-07)
- Plan step 6.5c, approved by the owner on 2026-11-07: the Shield and low power get messages that match how much they matter.
- **The Climate Shield going up** (`earth/ClimateShield.raise`, so by a hand at a pylon, the Monolith's button or `debug shield up`): every player on Earth sees the title "Climate Shield" over the subtitle "is up. The storms are over.", in vanilla's default title times (about 5 s), and hears `void_reclaimer:shield_up` (vanilla's beacon activating, pitched down, until real audio exists). A player elsewhere isn't told. The one chat line that went only to the raiser is gone, with its lang key.
- **Low power starting** (`energy/Energy.update`): the red action-bar line as before, plus a short warning sound only that player hears, `void_reclaimer:low_power` (vanilla's beacon deactivating, pitched up). It plays once, as low power starts, not while it lasts.
- Both sounds are subtitled ("Climate Shield rises", "Low power warning"). `ui.md` now counts 11 sounds.
- Test support: `TestPlayers.recordPackets` keeps the game's own packets of the given classes (titles, sounds) sent to a test player, as `record` does for our payloads.
- Tests: GameTest `everyoneOnEarthIsToldItIsUp` (the title, subtitle and sound in that order on Earth, nothing off Earth, nothing again when it is already up); `zeroEnergyEntersLowPower` now also checks the warning sounds once over 22 ticks; unit `HudShortFormsTest.theClimateShieldsTitleFitsTheSmallestGui` (the title at four times and the subtitle at twice the font's size, each within 320). Faults caught: no announcement (the Earth player was told nothing); the warning on leaving low power, not on entering (0 warnings); the whole sentence as the title (464 px).
- Seen in a client (1280x720, GUI 3, on Earth with `debug shield up`): the title and subtitle centred, clear of the HUD's corners and the chat. 720p caps the GUI at 3, so the 320-wide case is checked by the unit test only.
- **In-game checklist:** `/execute in void_reclaimer:ruined_earth run tp @s 100 150 100` (creative, or you fall), `/void_reclaimer debug shield down`, then `/void_reclaimer debug shield up`: "Climate Shield" over "is up. The storms are over.", with a beacon sound. In survival, `/void_reclaimer energy set @s 0`: a short power-down sound once, with the red line.

## Known issues
- The sounds are placeholders (vanilla beacon sounds), as all ours are until the owner's audio.

## Decisions pending (for the owner)
- **The title is split** (made without the owner): "Climate Shield" as the title, "is up. The storms are over." as the subtitle. The whole of "The Climate Shield is up" as a title is 464 px wide, and runs off a 720p screen at GUI 3 (427 wide).
- **Default title times** (made without the owner): vanilla's 0.5 s in, 3.5 s held, 1 s out. Sending longer times would change every later title a player sees (the client keeps them), so none are sent.
- **The raiser's chat line is gone** (made without the owner): the title does its job, and the `climate_shield` milestone's toast and log follow at once.
- **Placeholder sounds** (made without the owner): the Shield is vanilla `block.beacon.activate` at pitch 0.8 on the master channel; low power is `block.beacon.deactivate` at pitch 1.4 on the players channel.
