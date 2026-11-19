## 2026-11-19: a section's name in the Body tab keeps clear of [Remove]
Found in a client look for the "Still to look at" line on the Body tab's 18 px slots: with the Titan's Sensor section picked, its name read "Titan Sensor Arr[Remove]" at every GUI size, the name cut with no ellipsis and running 6 px under the button. The name had a fixed room, the details' width less 60, and [Remove] is 44 px wide 2 px in from the right, so any name that filled its room met it.

- `client/screen/BodyPanel.sectionNameRoom(rightWidth, removeWidth)`: the name runs from past its icon to a space short of [Remove], or to the right margin when the section can't be removed (it had 60 px less than the details either way), and a longer name is cut with "..." (`HudPiece.cut`). Over the cut name the part's own tooltip gives it whole, as over its icon.
- `BodyPanelNameTest` (new): at every width from 60 to 600 the name ends a space short of [Remove]; with no [Remove] it has the whole row; "Titan Sensor Array" is cut in the Body tab's 150 px.
- `docs/design/ui.md` says so, after the rule for a label too long for its button.

Client look: seen in the test client on 2026-11-19 (this branch, GUI scale 3, a full Titan, the Body tab with Sensor picked): "Titan Sensor A..." then a clear space and [Remove], and over the cut name the Titan Sensor Array's own tooltip. That tooltip's second line read "socket.void_reclaimer.titan_sensor_array section": the Shuttle's and Titan's socket types have no names in the lang file (a separate fix, `socket-names`).

The "Still to look at" line on the Body tab's 18 px slots is closed by the same look and the one before it (main at 80d1d9ff4, `hud-slots-titan-Saucer.png` and `-Sensor.png` over the eight GUI sizes): the slots are 18 px at every size, the Saucer's 11 mounts wrap 8 and 3, and the mount in use has the brighter accent rim.
