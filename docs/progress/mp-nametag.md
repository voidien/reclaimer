## Multiplayer: another player's name shows once over their body (2026-12-11, mp-nametag)

- Bug fix found by the multiplayer check (`mp-smoke`): another player's name stood twice over their body, the two a few pixels apart. GeckoLib 4.9.3's `GeoReplacedEntityRenderer` draws the entity's name from both `postRender` (inside the model's pose, which `BodyRenderer.preRender` lifts) and `renderFinal` (outside it). `BodyRenderer.postRender` is now empty, which is all GeckoLib's did; `renderFinal`'s name, at vanilla's height, stays. Only seen with other players: a player's own name is never drawn, and an empty body (`BodyHost`) shows none.
- Tests: none in code (a name tag's drawing has no logic to test apart from GeckoLib); the client look below.
- Client look: a dedicated server with two test clients (`tools/client-test/mp.sh`), 1280 x 720: before, "Tester2" doubled over Tester2's Drone, 6 blocks off in deep space, and "Dev" doubled the other way; with the fix, one crisp "Tester2" over the body standing on the orbit scene's deck.
- Ref: `mp-nametag`, commit eb269b8a7.

## Decisions pending (for the owner)
- None.
