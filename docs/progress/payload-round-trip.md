## Tests: every network message is checked to come back from its codec as it was sent (2026-11-30)
- Answers the audit page's row n1201a-t-payload-codec ("Add one test that round-trips every message", the recommended option).
- **What changed:** a new unit test, `network/EveryPayloadRoundTripsTest`. For each of the 73 messages `ModPayloads` registers, it sends a sample through the message's `STREAM_CODEC` and back. It checks that the sample comes back the same and that no bytes are left over.
  - Records are compared field by field, so arrays, hit results and item stacks inside them are compared by what they hold.
  - A failure names each message and the field that changed, for example `HelmReadoutPayload.readout.velocity[0]: sent 1.5, came back 0.25`.
  - Each sample uses values unlike each other, so two swapped fields of one type show. A double that a codec writes as a float uses a value a float holds exactly.
- **How it lists the messages:** it reads the `registrar.playTo...(X.TYPE, X.STREAM_CODEC, ...)` calls in `ModPayloads.java` itself.
  - Calling `ModPayloads.register` needs NeoForge's network registry, which exists only once the game has started, and `fastTest` never starts it.
  - Scanning the package for classes would also find messages that are written but never registered.
  - The test also counts the `registrar.` calls in the file, so a registration written some other way fails the test instead of being missed.
  - A registered message with no sample fails `everyRegisteredMessageHasASample`, which names it and says where to add one. A sample for a message that is no longer registered fails there too.
- **The messages that need the game (8):** `NoticePayload` and `ObjectivesPayload` (text), `FabricatorStoragePayload`, `FabricatorStorageViewPayload`, `FabricatorStorageActionPayload` and `FabricatorPatternPayload` (items), and `GhostsPayload` and `OreProspectorPayload` (blocks).
  - Their codec classes cannot load in `fastTest`: the run fails with "Could not initialize class ItemStack" or "Style$Serializer".
  - They have their own list, `gameSamples()`, and their own test method. That method is skipped in `fastTest` and runs in the full `./gradlew test`, which starts the game: every build and the full CI. It reads `Bootstrap.isBootstrapped` by reflection, which loads no class that needs the game.
  - So all 73 messages are checked: 65 in every `fastTest`, and the other 8 in every build.
- **Found on the way:** `DeathCoresPayload` does not send the core list's waiting cores. That is by design: `BackupCoreList`'s doc says waiting cores stay on the server. So the sample has none, and a comment says why.
- **Tests:** `fastTest` for the class gave 3 tests, the game one skipped. `./gradlew test` for the class gave 3 tests, none skipped, all green. Four faults were run with `tools/fault.py`'s unit form, after a green baseline, and all 4 were caught:
  - `AddSpeedPayload` built with x and y swapped on reading: `AddSpeedPayload.x: sent 0.5, came back -1.25`.
  - The Helm readout writing spin before velocity: `HelmReadoutPayload.readout.velocity[0]: sent 1.5, came back 0.25`.
  - `FabricatorPatternPayload` dropping its slot, which only the game method checks: `FabricatorPatternPayload.slot: sent 4, came back 0`.
  - The `UnlinkPayload` sample removed: `registered in ModPayloads with no sample: [UnlinkPayload]. Add one to samples() in EveryPayloadRoundTripsTest, or to gameSamples() if it ...`.
- Not seen in a client: a test only, no player text.

## Decisions pending (for the owner)
- None.
