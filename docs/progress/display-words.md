## CC: the display API's refusal words say layer and object (2026-12-15, display-words)
- The owner's answer on `n1215l-display-core-words` ("Rename them to layer/object words now"): the refusals `ar-model` named after groups and shapes now say what the calls say: `no_such_group` is `no_such_layer`, `too_many_groups` `too_many_layers`, `bad_group` `bad_layer`, `no_such_shape` `no_such_object`, `bad_shape` `bad_object`, on every display (the world and the HUD). The Java constants in `marks/ar/ArScene` keep their names; only the words a program reads changed. `full`, `too_many_triangles`, `unnamed` and `bad_name` stay.
- `docs/CC_PERIPHERALS.md`, `docs/design/ui.md` and the ROM page `help vr/display-api` say the new words.
- Tests: `ArSceneTest.theRefusalWordsSayLayerAndObject` pins the five words; the real-computer GameTest `aLayerMovedToTheBodyWithKeepWorldStaysWhereItWasInTheWorld` reads `bad_layer`. 3 faults.
- Old wording: "no_such_group"; "too_many_groups"; "bad_group"; "no_such_shape"; "bad_shape".
- Not seen in a client: nothing drawn changes; the words reach programs only.

## Decisions pending (for the owner)
- None.
