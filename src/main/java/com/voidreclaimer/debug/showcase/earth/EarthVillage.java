package com.voidreclaimer.debug.showcase.earth;

import com.voidreclaimer.debug.showcase.Exhibit;
import java.util.List;

/** The showcase's exhibits of healed Earth: the Monolith village, the airship and the rover, listed in docs/showcase/earth.md. Its own list, so its builders touch no other file. */
public final class EarthVillage {
    private EarthVillage() {}

    public static List<Exhibit> exhibits() {
        return List.of(new VillageExhibit(), new AirshipExhibit(), new RoverExhibit());
    }
}
