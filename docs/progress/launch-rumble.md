## World: a launch rumbles through the pad (2026-12-09, launch-rumble)

- The ambience plan's fourth loop (the owner's answer n1208k-ambience-launch-later, "A later PR"): a body that touches a launch pad block or the Launch Controller of a complex that winds up, or has just fired, hears the pad rumble. From 0.3 as a wind-up starts to full as it fires (the square of the wind-up), then a full shake that fades over 2 s; a still pad, or a wind-up left part-way by a stopped shaft, is silent. The pure strength is `client/sound/LaunchRumble`; `AmbienceContact` gains the rumble (the strongest touched block's), and `AmbienceLoop` now fades towards a strength, not just on or off.
- The launch state on the client: the Launch Controller's block entity update (Create's `sendData`, as the wind-up and the last launch already were) now carries `winding`, sent as it starts or stops: a stopped shaft or a last payload fired sent nothing before, so the client could not tell a paused wind-up from a running one. Client packet only, never saved (a server works it out on its first tick). No new payload. The client finds the pad's controller with `LaunchComplex.controllerOf`, once a tick and only while a pad block is touched.
- A new sound event, `ambience_launch_rumble`, subtitled "Launch pad rumbles", on a vanilla stand-in (the basalt deltas loop at pitch 0.6, volume 0.8) until real audio; `sound.ambienceVolume`'s comment names it.
- Tests: `LaunchRumbleTest` (unit, 3): a still pad is silent, a wind-up rumbles harder as it builds, a launch shakes the pad and fades. `AmbienceContactTest` (unit, now 5): a pad rumbles only underfoot, and the four loops layer. `LaunchComplexGameTests.aClientIsToldWhetherThePadWindsUp` (GameTest): a client copy reading the controller's update (`onDataPacket`) is told the pad winds up when loaded and spun, that it stopped when the shaft stops, and a set-down complex does not wind.
- FAULTS_LINE
- Docs: `docs/design/ui.md` ("Ambience"), `docs/design/machines-and-materials.md` (the Launch Controller's sync).
- Not seen in a client: a sound cannot be heard headless.
- Known issues: no test sees the update go out at the moment winding changes (`setWinding`'s `sendData`): the GameTest reads the update the server would send, not that one was sent. The ring (any frame block) does not carry the rumble, only the pad's own blocks and the controller.

## Decisions pending (for the owner)

- (n1209d-rumble-strength) Numbers: the rumble is 0.3 as a wind-up starts, rising with the square of the wind-up to full at the shot, then a full shake fading over 40 ticks (2 s); the loop is at most 0.7 loud before `sound.ambienceVolume`. Default: these numbers.
- (n1209d-rumble-contact) Gameplay rule: the rumble is heard through the pad's own blocks and the Launch Controller, not the ring, whose blocks are any frame block. Default: the pad and the controller only.
- (n1209d-rumble-standin) Sound: the vanilla basalt deltas loop at pitch 0.6, volume 0.8, as the rumble's stand-in until the audio pass. Default: this stand-in.
- Decided alone, yours to undo (n1209d-rumble-subtitle): the subtitle "Launch pad rumbles" and the config comment's "a launch pad rumbling underfoot" (wording, in the style of the other three).
- Decided alone, yours to undo (n1209d-rumble-sync): the launch state rides the controller's block entity update as a client-only `winding` flag sent on each change, never saved, rather than a new payload (implementation, no save or API change).
