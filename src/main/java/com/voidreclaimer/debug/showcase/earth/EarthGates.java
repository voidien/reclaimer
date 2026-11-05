package com.voidreclaimer.debug.showcase.earth;

import com.voidreclaimer.debug.showcase.Exhibit;
import java.util.List;

/** The showcase's exhibits of the way to Earth: its portals and the Terraforming Spire, listed in docs/showcase/earth.md. Its own list, so its builders touch no other file. */
public final class EarthGates {
    private EarthGates() {}

    public static List<Exhibit> exhibits() {
        return List.of(new EarthGateExhibit(), new ReturnGateExhibit(), new SpireExhibit());
    }
}
