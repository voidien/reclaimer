package com.voidreclaimer.debug.showcase;

import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.space.ModDimensions;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * One exhibit of the showcase (the owner's plan of 2026-11-04): something the mod has, built from the mod's own code where it can be,
 * idle but ready to run, with a label saying what it is and what to do, and a chest of what it needs. An exhibit only writes its build
 * into a {@link Plan}; the framework clears its room first, labels it, fills its chest and records it ({@link ShowcaseBuilder}).
 */
public interface Exhibit {
    /** Its id in commands: lower case, digits and underscores, unique across every wing. */
    String id();

    Wing wing();

    /** Its slot in its wing's row. Fixed: renumbering one moves it in every world. */
    int slot();

    /** How many slots it takes. */
    default int span() {
        return 1;
    }

    default ResourceKey<Level> dimension() {
        return ModDimensions.DEEP_SPACE;
    }

    /** The room it takes from its anchor: cleared, held while it builds, and recorded. */
    default Footprint bounds() {
        return Footprint.slot(span());
    }

    /** Its slot's anchor on {@code grid}: the hub and Earth's exhibits stand elsewhere and say so. */
    default BlockPos slotAnchor(ShowcaseGrid grid) {
        return grid.anchor(wing(), slot(), span());
    }

    /**
     * Where it stands in {@code level}, given its slot's anchor. An exhibit the world places (in a dust cloud, in an Earth sector)
     * says where; it must not change between builds of one world.
     */
    default BlockPos anchor(ServerLevel level, BlockPos slotAnchor) {
        return slotAnchor;
    }

    /** Whether it builds Sable ships, so its GameTest runs in the Aeronautics suite. */
    default boolean needsSable() {
        return false;
    }

    /** Whether it spawns entities, so its chunks are held entity-ticking while it builds. */
    default boolean needsEntities() {
        return false;
    }

    /** What its label says: plain text, at most 8 lines after wrapping. */
    List<String> label();

    /** What its supply chest holds: what it needs to run, which a player brings in survival. Empty: no chest. */
    default List<ItemStack> supplies(ServerLevel level) {
        return List.of();
    }

    /** Writes its build. */
    void plan(Site site, Plan plan);

    /** Where a visitor stands to see it: by default in front of it, a little above, looking at it. */
    default TestScenes.View view(Site site) {
        BlockPos front = site.anchor().offset(0, 6, bounds().minZ() - 10);
        return new TestScenes.View(Vec3.atBottomCenterOf(front), 0f, 20f);
    }

    /**
     * The name of what stands at {@code at} in its built room, for {@code showcase what}, and lit on its label if it has one; empty when
     * it names nothing there. Only the galleries, whose labels name many things at once, say.
     */
    default Optional<String> what(Site site, BlockPos at) {
        return Optional.empty();
    }

    /** What is wrong with it once built, for its GameTest; empty when all is well. */
    default List<String> check(Site site) {
        return List.of();
    }

    /** The most ticks its GameTest may take to build it, at most 900. */
    default int testTicks() {
        return 400;
    }
}
