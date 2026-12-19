package com.voidreclaimer.api.blockwear;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Block wear (build order step 7, {@code docs/design/plans.md}, "Block wear and repair"): a block wears when its state has {@link #STAGE},
 * from {@link #WHOLE} to {@link #FAILING}, and breaks when worn past failing. Our hull plating and gondola hull have it; an addon gives
 * its own block the property (in {@code createBlockStateDefinition}) to have it wear the same way. It lives in the block's state so it
 * goes with the block when a vessel is assembled, split or merged, and a save keeps it.
 */
public final class BlockWearStage {
    /** The property, {@code wear} in a block state file. */
    public static final IntegerProperty STAGE = IntegerProperty.create("wear", 0, 3);
    public static final int WHOLE = 0;
    public static final int WORN = 1;
    public static final int DAMAGED = 2;
    public static final int FAILING = 3;

    /** What wore it, as a {@link com.voidreclaimer.api.event.BlockWearEvent} says. An addon's causes are ids in its own namespace. */
    public static final ResourceLocation CRASH = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "crash");
    public static final ResourceLocation DEBRIS = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "debris");
    public static final ResourceLocation WEATHER = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "weather");
    public static final ResourceLocation G_FORCE = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "g_force");
    /** {@code /void_reclaimer debug blockwear}. */
    public static final ResourceLocation COMMAND = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "command");
    /** What mended it, as a {@link com.voidreclaimer.api.event.BlockMendEvent} says: the Nanite Swarm. */
    public static final ResourceLocation SWARM = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "swarm");
    /** What mended it: a helper drone's repair job (block wear PR 7b). */
    public static final ResourceLocation DRONE = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "drone");
    /** What mended it: a Repair Arm aimed at it (i045). */
    public static final ResourceLocation REPAIR_ARM = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "repair_arm");
    /** What mended it: a Repair Bay working the vessel it holds (crash plan PR 8). */
    public static final ResourceLocation BAY = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "repair_bay");

    private BlockWearStage() {}

    /** Whether {@code state} wears. */
    public static boolean wears(BlockState state) {
        return state.hasProperty(STAGE);
    }

    /** Its stage, {@link #WHOLE} for a block that doesn't wear. */
    public static int of(BlockState state) {
        return state.hasProperty(STAGE) ? state.getValue(STAGE) : WHOLE;
    }

    /**
     * Wears the block at {@code pos} by {@code stages}, as {@code cause}, on the server: it posts a {@link
     * com.voidreclaimer.api.event.BlockWearEvent} first, which may cancel it or change the stages, and a block worn past {@link #FAILING}
     * breaks, dropping what its loot table gives with no tool from the state it broke from (ours, failing, drop a plate at most). Returns its stage after, {@link #BROKEN} when it
     * broke, or {@link #NOT_WORN} when nothing changed (it doesn't wear, its chunk isn't loaded, wear is off in the config, the event was
     * cancelled or left no stages, or a listener changed the block). It never loads a chunk.
     */
    public static int wear(ServerLevel level, BlockPos pos, int stages, ResourceLocation cause) {
        return com.voidreclaimer.blockwear.BlockWear.wear(level, pos, stages, cause);
    }

    /**
     * Mends the block at {@code pos} by {@code stages}, as {@code cause}, on the server, never past {@link #WHOLE}: it posts a {@link
     * com.voidreclaimer.api.event.BlockMendEvent} first, which may cancel it or change the stages. Nothing is paid here: the Swarm takes
     * its cost once the block is mended. Returns its stage after, or {@link #NOT_WORN} when nothing changed (it doesn't wear or is whole, its chunk isn't
     * loaded, the event was cancelled or left no stages, or a listener changed the block). It never loads a chunk.
     */
    public static int mend(ServerLevel level, BlockPos pos, int stages, ResourceLocation cause) {
        return com.voidreclaimer.blockwear.BlockWear.mend(level, pos, stages, cause);
    }

    /** What {@link #wear} returns when the block broke. */
    public static final int BROKEN = 4;
    /** What {@link #wear} and {@link #mend} return when nothing changed. */
    public static final int NOT_WORN = -1;
}
