## World: the launch pad's ring carries its rumble too (2026-12-09, rumble-ring)

- From n1209d-rumble-contact (the owner, 2026-12-09: "Pad and controller only" and "The ring too"): a body touching a frame block of an assembled complex's ring now hears the launch rumble, as on the pad or the controller. `LaunchComplex.carriesRumble` (a Launch Pad block, the controller, or a `#void_reclaimer:launch_frame` block) and `LaunchComplex.rumbleController` (that cell's assembled controller, through `controllerOf`, which already knew ring cells) decide it on the common side; `AmbienceSounds` looks a pad or controller cell up first and a frame cell only when none is touched, so the controller is still looked up once a tick, and only while one of these blocks is touched. A frame block that is no ring of an assembled complex (a Scaffold on a ship) finds no controller and stays silent.
- Tests: `LaunchComplexGameTests.theRingCarriesTheLaunchRumble` (GameTest): every ring cell, a pad block and the controller of an assembled complex lead to its controller; a Scaffold just off the pad leads to none; a set-down complex's ring leads to none. The strength itself is unchanged (`LaunchRumbleTest`, `AmbienceContactTest`).
- Seen to fail: 3/3 in `LaunchComplex`: the frame tag left out of `carriesRumble` ("the ring's Block{void_reclaimer:scaffold} ... carries no rumble"), the controller's own cell sent to `controllerOf` as before ("the controller carries no rumble": the bug this PR fixes), the controller's assembled check dropped ("a set-down controller carries the rumble", after its assertion was added: the first run missed it). The client's `AmbienceSounds` change is not under a test (a sound cannot be heard headless).
- Docs: `docs/design/ui.md` ("Ambience").
- Not seen in a client: a sound cannot be heard headless.
- A fix on the way: the controller never carried its rumble, though the launch-rumble note says it did: `controllerOf` does not count the controller's own cell as on its pad, so touching only the controller found nothing. `rumbleController` takes the controller block's own block entity (when assembled); the new GameTest caught it.
- Known issues: the launch-rumble note's "The ring (any frame block) does not carry the rumble" is fixed by this. A body touching only frame blocks looks up the first one touched; one that touches a stray frame block beside a ring (and no pad block) may miss the ring's rumble for as long as it does.
- Not a player-read text change.

## Decisions pending (for the owner)

- (n1209m-da-rumble-frame-first) Implementation: with a pad or controller block touched, that one is looked up; otherwise the first frame block touched, so a tick still does one controller lookup at most.
