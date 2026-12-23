## 2026-12-23: dust hides the HUD Link Mk II's contacts (`contacts-in-dust`)
- In a dust cloud, or with the contact in one, the Mk II sees less far (the owner's `n1215b-contacts-dust`: "Contacts blur or drop out in dense clouds"): 256 blocks in clear space, 128 in dust half as thick, never under 32. The marks and the radar disc go by the same contacts.
- The impact alarms look at what is ahead by themselves and warn in dust as before.
- Client only: no saves, networking or gameplay. `ContactLayer.sight`.
- Tests: `ContactTest` (8).
- Seen to fail: 2 of 2 faults (no least range; thick and thin turned round).
- Client look: 2026-12-23, in a Metallic cloud of density 0.60 at its middle: a Mech marked at 33 and at 88 blocks, as it should be with a sight of about 102 there. A contact dropping out in thicker dust was not seen; the unit test has it.
- Known issues: none.

## Decisions pending (for the owner)
- (n1223c-da-contacts-dust) Dust takes its own share off the Mk II's 256 blocks: 128 in a cloud half as thick, never under 32. The thicker of the dust round you and round the contact counts. The impact alarms are not touched.
- (n1223c-q-sensor-contacts) Should a Vessel Sensor widen how far the Mk II sees contacts? Not built: a client hears of vessels only within 320 blocks, so it needs networking and a power cost.
