## A pilot stays seated through docking: done
- Found in the first real-client docking: the clamp moved the Helm into the station's plot and the seat, left pointing at the old one, threw the pilot out. Docking and release now take the seat along (`HelmSeat.moveTo`), and while docked the pilot's Helm flies the whole station.
- **Tests:** `aPilotStaysInTheChairThroughDockingAndRelease`, fault-checked both ways.
- **Seen in a client:** a seated Drone flew the scene ship onto a powered clamp on a station, stayed in the chair with the Helm HUD up, stayed in it when the clamp's power was cut, and flew the released ship off with its own jets.
