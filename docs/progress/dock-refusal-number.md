## Body docking: a refused dock says the number behind it (2026-12-11, dock-refusal-number)

- The owner's Build it (2026-12-11, `n1211w-idea-dock-refusal-number`): the separation key's or a click's "Can't: ..." on the action bar now says the number behind a refusal by a number: "Can't: match the frame's speed to dock (3.5 of 1.0 b/s)." and "Can't: the frame is too far off to dock into (2.5 of 2.0 blocks)." Other refusals say only the reason, as before.
- How: `Docks.Gate` keeps what it `measured` and the `most` it allows for those two refusals (NaN for every other gate; a three-field constructor keeps the old shape). `Docks.say(player, result, frame)` asks `Docks.gate` of the frame again (a refused dock changed nothing) and shows its numbers when it gives the same refusal; the key passes the nearest frame (`Docks.nearest`), a click the frame clicked. `link/DockNumbers.shown` formats them: one decimal, two where one would show a refused measure no higher than the most ("1.04 of 1.00", never "1.0 of 1.0"). Two new lang keys, `message.void_reclaimer.separate.dock_refused_speed` and `_far`.
- Tests: unit `DockNumbersTest`. GameTest `DockingGameTests.aDockIsRefusedUnlessEveryRuleHolds` now reads what the player is told (the overlay system chat packet) for the box-to-box gap of 2.5 ("2.5 of 2.0") and the frame at 1.5 b/s ("1.5 of 1.0"), and checks the gate's measure is over its most, the rule the message states.
- Seen to fail (`tools/fault.py`): 3 of 3 caught: the speed refusal's numbers dropped (the message falls back to the reason alone), the two numbers swapped, and the two-decimal rule turned round (`DockNumbersTest`).
- Client look: both lines seen on the action bar in the test client at GUI scale 2 (`/title @s actionbar` with the real lang keys, shots `build/client-shots/dock-refusal-number-speed-crop.png` and `-far-crop.png`): one line each, centred, readable, nothing cut.
- Closes: n1211w-idea-dock-refusal-number
- Ref: `dock-refusal-number`.

## Decisions pending (for the owner)
- n1211w-da-dock-refusal-far: the "too far" refusal says its number too ("(2.5 of 2.0 blocks)"), not only the speed one the idea named (wording; decided alone).
- n1211w-da-dock-refusal-format: the numbers show "X of Y b/s" / "X of Y blocks" at one decimal, two where one would hide that X is over Y (wording; decided alone).
