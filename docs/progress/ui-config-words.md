## UI 7.1c: the config screen says vessel and Frigate (2026-11-07)
- The last of 7.1 (the owner's names: the Ship size class is a Frigate, a ship built from blocks a vessel). The config screen's tooltips are the options' comments, so 36 comment lines in `Config.java` and `ClientConfig.java` change: "ship" becomes "vessel" and the size class in `factor` and `hoverWeightFactor` becomes "Frigate". The option keys (`shipFrameRange`, `sweepFastShips`, the `ship`, `ships` and `shipBlocks` sections) stay, so config files keep loading.
- `datagen/ConfigNames`: names for the options and sections whose made name said ship: "Vessel", "Vessels", "Vessel blocks", "Vessel block recipes", "Vessel frame range", "Sweep fast vessels", and "Roll the view with the vessel".
- `ShipWordsTest` now covers the config screen too; a package path such as `ship/motion` in a comment is code and is left alone.
- **In-game checklist:** Mods, Void Reclaimer, Config: the Common config's sections read "Vessel" and "Vessels", the option "Vessel frame range"; the Client config's Cameras section has "Roll the view with the vessel".

## Decisions pending (for the owner)
- **Section names** (made without the owner): the `ship` section (Helm speed cap) reads "Vessel" and the `ships` section (vessel thrusters and the vessel layer's physics fixes) reads "Vessels", mirroring the old "Ship" and "Ships". Better names could tell them apart ("Helm", "Vessel physics"), but each key is one section's name in both places, so that is a rename for later.
