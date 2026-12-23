## 2026-12-23: the HUD Link Mk II says what it does for flying (`mk2-says-navigation`)
- The Mk II's tooltip and its text in the Replicator spoke only of programs drawing in the world. They say now that it marks your drift and what is near you and warns you in time to brake.
- The handbook's HUD page has a paragraph on it: the two rings, the drift line, the contacts, the disc and the warning.
- Words only. The features have their own tests (`drift-marks`, `drift-line`, `vessel-contacts`, `body-impact-alarm`, `radar-disc`, `body-contacts`, `contacts-in-dust`).
- Tests: `fastTest`; `tools/mod_wiki.py --check`.
- Not seen in a client: the longer text in the Replicator's detail box and the tooltip.
- Known issues: none.

## Decisions pending (for the owner)
- (n1223c-da-mk2-words) The Mk II reads "A HUD Link that also marks your drift and what is near you, warns you in time to brake, and lets your programs draw in the world (AR). Fitted in a core over a HUD Link, it gives that one back."
