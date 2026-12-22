## 2026-12-22: A Let go button on the Repair Bay's screen (`bay-let-go`)
- The Repair Bay's screen has a Let go button at the title row's right (the owner's ask of 2026-12-22). It frees the held vessel exactly as a computer's `stop()` does: every bay round the vessel lets it go, and it is not held again until it has left the box. It is off while no vessel is held, and for a spectator.
- The server takes the press only from a player that screen is still open for: in reach of the bay, no spectator, and the bay holding something (`RepairBayMenu.clickMenuButton`).
- A held vessel with none of our Helms was told "break a frame block"; its lines name the button now ("No Helm: press Let go").
- The addon event `RepairBayEvent.LetGo` gives the reason `COMPUTER` for the button too, documented as "told to": no new value in a fixed set, and a computer hears no more than before.
- Tests: `BayHoldGameTests.theScreensLetGoButtonFreesTheVesselForAPlayerAtTheBay` (from out of reach and by a spectator, each through the packet and past it; for another screen's number, at the bay, and again); `RepairBayScreenTest` measures the button's place and label and when it can be pressed.
- Client look: the screen at GUI scale 2 and 3, holding a vessel, holding one with no Helm, with none inside and with repairs done: the button is lit in the first two and dim in the others, clear of the title and the power bar.
- Known issue `bay-hold-no-helm` narrowed: any held vessel can be freed by the button; thrust from another mod's controls still lets none go.

## Decisions pending (for the owner)
- (n1222y-q-bay-let-go-reason) the event's reason for a press of the button. Built: `COMPUTER`, the same as `stop()`. Another: a reason of its own (`PLAYER`), which adds a value to the API's fixed set. Recommended: keep.
- (n1222y-da-bay-no-helm-words) "No Helm: press Let go" in place of "No Helm: break a frame block" (breaking a frame block still frees it).
