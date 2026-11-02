## Airship kit, part 2: the propeller
- The Airship Propeller, from the Replicator at Earthfall: Aeronautics' own propeller code with our numbers, 1.5 times an Andesite Propeller's push and airflow, so it follows whatever a player sets theirs to. It needs air and a turning shaft, and it is flown as theirs are, with no Helm. It has a CC peripheral.
- **Placeholder:** it borrows the Andesite Propeller's model and blades.
- It first landed with no blades on any normal client: Aeronautics' renderer draws nothing while Flywheel can, and it had no Flywheel visual. The T14 caught that. `AirshipPropellerVisual` fixes it.
