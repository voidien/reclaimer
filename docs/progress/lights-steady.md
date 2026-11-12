## Reduce flashing also steadies Running Lights (i159, 2026-11-12)

- With the client option `hud.reduceFlashing` on, every body's Running Lights hold their pattern's brightest step instead of blinking (`Flashing.light`, `LightPattern.brightest()`; `BodyPartsLayer.accent`). A pattern comes from data, so a datapack's could strobe. Off, nothing changes. Client only: what other players or the server see is untouched.
- The option's tooltip, its config comment and `docs/design/ui.md` ("Config") say so.
- Test: `FlashingTest.lessFlashingHoldsRunningLightsAtTheirBrightest`.
- Not seen in the game: the lights held steady on a body. Unit-tested only.

## Decisions pending (for the owner)
- **i159 (2026-11-12): with Reduce flashing on, all four built-in patterns hold steady too, the slow Pulse and Beacon included, and the player's own body as well as others'.** Default taken alone: the simplest rule. Other ways: steady only patterns with steps shorter than a quarter second (Double Flash and datapack strobes), or only other players' bodies.
