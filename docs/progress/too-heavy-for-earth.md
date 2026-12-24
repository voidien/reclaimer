## 2026-12-24: a pilot is told when the vessel can't fly on Earth (`too-heavy-for-earth`)
- **Seen in play:** the First Ship goes through the Atmospheric Portal and then lies at the gate on Earth: its thrusters can't lift it there, and nothing said so. The owner said yes to a line at the Helm.
- Within 32 blocks of a lit portal in deep space the pilot reads, over the hotbar and in yellow, "Too heavy to fly on Earth: its thrusters can't lift this vessel there" (`earth/EarthWeight`, a look every 2 seconds). Crossing stays allowed.
- The sum is made for Earth as it is now: an Ion Thruster counts with what the air at the gate leaves it (`ThrusterLike.maxForceAt`), so the line can appear for a vessel later, once restored land has made the air thicker. An empty battery does not count against a vessel.
- It speaks only when it is sure: not for a vessel with a propeller, lifting gas, wings or floating blocks, nor with a thruster whose force is not known (a Chemical Thruster with no fuel, a Create Propulsion one no Helm has flown yet).
- Nothing saved or sent changes.
- Tests: `EarthWeightGameTests.aPilotNearAPortalIsToldTheVesselCantLiftOnEarth`, `theFirstShipIsTooHeavyForEarth`.
- Client look (2026-12-24): at the First Ship's Helm 13 blocks from a lit portal the line stood in yellow over the hotbar, on two lines, nothing over it; 53 blocks off it was gone.
