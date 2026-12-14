area: UI and HUD
status: open
checked: 2026-12-14

A world opened in a build from before `gps-marks` (2026-12-14) after its jump marks joined the waypoints loses them: the older `hud_marks` codec reads only `pins` and writes the attachment back without the `waypoints` field, and the older `jump_places` no longer holds the marks, so going back to the newer build finds neither. A downgrade is not a supported path, but extensibility rule 9 asks that saves stay loadable; a fix would keep the old marks in `jump_places` as well until a later release, or have the older build keep an unknown field of `hud_marks` as saved.
