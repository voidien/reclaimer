package com.voidreclaimer.debug.showcase.ships;

import com.voidreclaimer.debug.showcase.Exhibit;
import java.util.List;

/** The showcase's exhibits of ships and stations, listed in docs/showcase/ships.md. Its own list, so its builders touch no other file. */
public final class ShipsWing {
    private ShipsWing() {}

    public static List<Exhibit> exhibits() {
        return List.of(new HelmShipExhibit(), new IonShipExhibit(), new ChemicalThrusterExhibit(), new StationExhibit(), new HatchesExhibit(),
                new PropulsionShipExhibit(), new GravityDeckExhibit(), new StationAnchorExhibit(), new CarrierExhibit(), new CrewRoomExhibit());
    }
}
