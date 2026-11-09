## Plan: the CC: Tweaked track and CC ship control (owner, 2026-11-08; docs only)
- The owner approved all eight CC ideas and CC control of ships at our Helm, alongside Create: Avionics. Saved in `docs/design/ships-and-stations.md` ("CC: Tweaked track"), with a pointer in `docs/design/plans.md`.
- The order: events; Helm control (with the reviewer); turtle upgrades (drill first); the Relay modem; data cores as disks; storage CC can see; the sky sensor block; drone jobs; a cortex-module spike.
- **Helm answers:**
  - raw input and autopilot commands, both;
  - a seated player wins, with a pilot-override event;
  - the computer must be wired in on the vessel;
  - remote ships go through a computer on board, over the Relay modem.
- **The owner's word:** "do not start on code". Nothing is built.

## Decisions pending (for the owner)
- **CC Helm control:** when the flying script's computer stops or detaches, does the dampener hold the ship or does it coast? Asked in that PR.
