## 2026-12-21: A Heater with fuel in it says what it waits for (`heater-waits`)

Found by reading the code in the known-issues sweep.

- A Heater lights its fuel only when something asks for heat: a Basin with something in it on top, or a fan blowing through it. With fuel in and neither, it said "cold, 5 fuel waiting" and nothing more, so it read as broken.
- Its goggles and Jade now say in gold "Unlit: waits for a filled Basin on top or a fan". The line a right-click gives, also shown as fuel goes in, says "Heater: cold, 5 fuel waiting for a filled Basin on top or a fan".
- When it lights is as before.
- Docs: `docs/design/machines-and-materials.md`, "The Heater".
- Test: `HeaterGameTests.aHeaterLightsItsFuelOnlyWhenHeatIsAskedFor` reads both lines unlit, in the tick a Basin is filled, and lit.
- A row on the Running page (decided alone, yours to undo): `n1221m-da-heater-waits`.

Not seen in a client: the test reads both lines; they show where the Heater's other lines already do.
