package com.voidreclaimer.debug.showcase.factory;

import com.voidreclaimer.debug.showcase.Exhibit;
import java.util.List;

/** The showcase's exhibits of the factory, listed in docs/showcase/factory.md. Its own list, so its builders touch no other file. */
public final class FactoryWing {
    private FactoryWing() {}

    public static List<Exhibit> exhibits() {
        return List.of();
    }
}
