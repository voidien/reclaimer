## A section's mounts line has commas (2026-11-21, `mount-commas`)
Found in the first-hour pass, part 8 (the owner's briefing of 2026-11-21: the first hour in a client, small fixes as small PRs). The Mech Torso's tooltip read "Mounts: 1 Core 2 Storage 1 Cosmetic 1 Utility", the kinds run together, while the bonuses line just above it has commas.
- **The line:** now "Mounts: 1 Core, 2 Storage, 1 Cosmetic, 1 Utility". `SectionItem.listed(head, items)` puts a space after the head and commas between the items. The lang lines are unchanged.

Tests: `SectionMountsLineTest` (unit, new): commas between kinds; one kind has none. Fault-checked: with the old space-only separator, `theKindsHaveCommasBetween` fails.

Client look: none. The change is only the separator, and the unit test checks the whole joined line.
