## Fix: a CogScript update could stop the game starting
- **Found** going over the repository (the owner's ask of 2026-11-06), checked by hand. `CogScriptHoloMixin`'s inject had `require = 0`, but it shadows the addon's `computer` field and `onMainCall` method, and it sat in our required mixin config: an addon update renaming either would fail the whole config and the game would not start.
- **Fix:** the mixin moves to its own config, `void_reclaimer.compat.mixins.json`, `required: false` (listed in `neoforge.mods.toml`): such an update costs programs the `holo` module, as `docs/ADVANCED_COMPUTER_TECHNIC_PATCH.md` already said it should.
- **Test:** `HoloGameTests.theCogScriptMixinInstallsTheModule` still passes from the new config.
