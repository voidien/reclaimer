## UI 4.6a answer: JEI's cost tooltip says what's needed and where it is found (2026-11-07)
- Plan step 4.6a, the owner's answer of 2026-11-07 on the decisions page ("The cost tooltip": "Only what's needed" and "Also say where that dust is found").
- Hovering a dust cost in JEI's Replicator category now shows "Metallic: 40 needed" (it no longer says how much is held) and under it, in grey, "Found in Metallic clouds (about 1 cloud in 3)". The share comes from the kinds' cloud weights, so a datapack's kind gets its own line: `DustKinds.oneCloudIn` gives about one cloud in how many, as `DustKinds.pick` chooses them. Above two clouds in three it says "most clouds"; a kind at weight 0 says "Found in no cloud." Built in: Metallic and Silicate 1 in 3, Ice 1 in 5, Carbon 1 in 7.
- The Replicator's own tooltip keeps "held" and "needed": that is where the thing is made.
- **Tests:** `DustFieldTest.theCostTooltipSaysAboutOneCloudInHowManyHoldsAKind` (built-in kinds, a kind at weight 0, one in most clouds, an unknown id).
- **In-game checklist:** R over any Replicator-made item (a Thruster Mk I) and hover a cost's icon or number in JEI: two lines, "<Kind>: N needed" and the grey "Found in ..." line.
- Seen in the client: "Metallic: 10 needed" over "Found in Metallic clouds (about 1 cloud in 3)." on Thruster Mk I.

## Known issues
- JEI's Fabricator category still draws its dust costs as plain coloured squares with no tooltip; only the Replicator's category has the icons and the tooltip.

## Decisions pending (for the owner)
- **"About 1 cloud in N"** (made without the owner) rather than a percentage, rounded to the nearest whole cloud, so Metallic (0.30) and Silicate (0.35) both read "1 in 3".
- **Clouds only** (made without the owner): Salvage and Break Down give dust back too, but every kind alike, so the line names only the clouds.
