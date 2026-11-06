## Fix: a burning air filter was lost on death
- **Found** going over the repository (the owner's ask of 2026-11-06). `ModAttachments.AIR_FILTER_SECONDS`, the seconds left in the filter a body is burning, was not kept on death, though the body is (`docs/design/body.md`): a filter part half used was gone at the respawn.
- **Fix:** `.copyOnDeath()`.
- **Test:** `WeatherModuleGameTests.aBurningFilterOutlivesADeath`.
- **Fault checked:** without `copyOnDeath`: caught (37 seconds before, 0 after the respawn).
