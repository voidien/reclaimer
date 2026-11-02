package com.voidreclaimer.monolith;

import com.voidreclaimer.api.monolith.MonolithShape;
import net.minecraft.resources.ResourceKey;

/** A block raised by filling a shape round it: a ghost shows what is left until it is whole. */
public interface Raised {
    /** Whether its whole shape has been filled. */
    boolean raised();

    /** The shape it is raised from. */
    ResourceKey<MonolithShape> shapeKey();
}
