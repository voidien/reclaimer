package com.voidreclaimer.blackhole;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.MatterExtractedEvent;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * "Drawn from the Dark" ({@link Milestones#FIRST_DRAW}, the owner's answer on row {@code n1130a-bh6-milestone}: built with Phase 6), with
 * its log: a Matter Extractor's pass that draws anything, items or dust, gives it to each player who has not got it and is there to see it:
 * near the extractor ({@link #NEAR}) or within the pull of the black hole it works, as Event Horizon is given within a black hole's reach
 * (the owner's answer on row {@code n1130w-first-draw-who}, 2026-11-30; it went to every player online before). One who comes later gets it
 * at the next pass that draws while they are there. Its criterion is {@code never}, so only this grants it. Last, and only for a pass no
 * listener cancelled, so it reads what the extractor really earns.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ExtractorMilestone {
    /**
     * How near the extractor (blocks from its controller's middle) a player outside its black hole's reach still counts as there: a default
     * taken alone, a number for the owner (row {@code n1130z-first-draw-near}).
     */
    public static final double NEAR = 32.0;

    private ExtractorMilestone() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onExtracted(MatterExtractedEvent event) {
        if (!draws(event)) {
            return;
        }
        ServerLevel level = event.getLevel();
        Vec3 extractor = Vec3.atCenterOf(event.getPos());
        for (ServerPlayer player : level.players()) {
            if (gets(player.position().distanceTo(extractor), inPull(level, player.position(), event.getHole()))) {
                Replicator.grant(player, Milestones.FIRST_DRAW);
            }
        }
    }

    /** Whether a pass draws anything: an item, or some dust. */
    static boolean draws(MatterExtractedEvent event) {
        return event.getItems().stream().anyMatch(stack -> !stack.isEmpty())
                || event.getDust().values().stream().anyMatch(amount -> amount > 0f);
    }

    /** Whether a player {@code fromExtractor} blocks from the extractor gets it: near it, or within its black hole's pull ({@code inPull}). */
    static boolean gets(double fromExtractor, boolean inPull) {
        return inPull || fromExtractor <= NEAR;
    }

    /**
     * Whether {@code at} in {@code level} is within the reach of the black hole whose key is {@code hole}: the one nearest it, as Event
     * Horizon reads it ({@link BlackHoleWatch#watch}).
     */
    public static boolean inPull(ServerLevel level, Vec3 at, long hole) {
        BlackHoles.Hole nearest = BlackHoles.nearest(level, at, 1);
        return nearest != null && nearest.spot().key() == hole && at.distanceTo(nearest.centre()) <= nearest.reach();
    }
}
