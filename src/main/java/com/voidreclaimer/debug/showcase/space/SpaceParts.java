package com.voidreclaimer.debug.showcase.space;

import com.voidreclaimer.Config;
import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/** What the deep space wing's exhibits share: the strip of floor at the front of a room for things that float. */
final class SpaceParts {
    /** How deep the front walkway is, from the room's front edge, and how far it reaches to each side. */
    static final int WALK_DEPTH = 6;
    static final int WALK_HALF = 8;

    private SpaceParts() {}

    /**
     * The arena's pale floor along the front of {@code bounds}, under the label and the chest: a place to stand in front of something that
     * floats, as an asteroid or a wreck does.
     */
    static void walkway(Plan plan, Footprint bounds) {
        List<Placed> blocks = new ArrayList<>();
        for (int x = -WALK_HALF; x <= WALK_HALF; x++) {
            for (int z = bounds.minZ(); z < bounds.minZ() + WALK_DEPTH; z++) {
                blocks.add(new Placed(new BlockPos(x, -1, z), TestScenes.panel(x, z)));
            }
        }
        plan.blocks(blocks);
    }

    /** The slowest a launcher fires at, from the config, or its default before the config is loaded (unit tests). */
    static int minRpm() {
        try {
            return Config.MASS_DRIVER_MIN_RPM.get();
        } catch (IllegalStateException notLoaded) {
            return Config.MASS_DRIVER_MIN_RPM.getDefault();
        }
    }
}
