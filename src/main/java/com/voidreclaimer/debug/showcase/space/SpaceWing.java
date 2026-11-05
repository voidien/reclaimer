package com.voidreclaimer.debug.showcase.space;

import com.voidreclaimer.debug.showcase.Exhibit;
import java.util.ArrayList;
import java.util.List;

/** The showcase's exhibits of deep space, listed in docs/showcase/space.md. Its own list, so its builders touch no other file. */
public final class SpaceWing {
    private SpaceWing() {}

    public static List<Exhibit> exhibits() {
        List<Exhibit> all = new ArrayList<>();
        all.add(AsteroidsExhibit.INSTANCE);
        all.add(DustCloudExhibit.INSTANCE);
        all.addAll(RelicExhibit.ALL);
        all.add(DysonExhibit.INSTANCE);
        all.add(WeatherExhibit.INSTANCE);
        all.add(StarshipExhibit.INSTANCE);
        return List.copyOf(all);
    }
}
