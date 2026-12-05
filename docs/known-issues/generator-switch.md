area: UI and HUD

The Gravity Generator's screen shows a switched-off generator with power as "Dark: needs FE": its strip reads only whether the generator is lit and powered (`GravityGeneratorScreen.stripWord` and `stripState`, from the menu's lit and powered data slots), so a generator switched off by its own switch (CC `setOn(false)`) with a full buffer reads as short of power. The goggles, Jade and the wrench's readout say "Switched off". `generator-switch-screen` adds the screen's switch and the strip's state for it. (`generator-switch`, 2026-12-05)
