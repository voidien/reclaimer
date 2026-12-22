## 2026-12-21: A Repair Bay says how to free a vessel with no Helm (`bay-no-helm-line`)
- A held vessel leaves on its pilot's thrust at one of our Helms. The bay said "Thrust to fly out" for every vessel, but one with none of our Helms (flown by another mod's controls, or by nothing) cannot: if its repairs also waited for something, it stayed and nothing said how to free it. Breaking a frame block does.
- For such a vessel the screen now says "No Helm: break a frame block", and the use line "Holding %s still in the bay. It has no Helm to fly it out: break a frame block to free it." While it repairs one: "It is let go when the repairs are done."
- The rule itself is unchanged, and nothing new is saved. The menu sends one more number.
- `/vrphoto screen repair_bay no_helm` shows it. The known issue `bay-hold-no-helm` stays open, narrowed.
- Client look: `/vrphoto screen repair_bay no_helm` in the test client (2026-12-21): "No Helm: break a frame block" fits its line in the VESSEL box, under "Copy kept".
- Tests: `BayHoldGameTests.aBaySaysHowToFreeAVesselWithNoHelmAndThatFreesIt` (both lines, and that a broken frame block does let the vessel go), `RepairBayScreenTest`, `RepairBayMenuTest`.

## Decisions pending (for the owner)
- (n1221j-da-bay-no-helm-line) Decided alone: the Repair Bay tells a vessel with no Helm to break a frame block instead of to thrust.

## Ideas for the owner
- (n1221j-idea-bay-let-go-button) **A "Let go" button on the Repair Bay's screen**, so a vessel with no Helm can leave without a frame block being broken. (section: ships)
