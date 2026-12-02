package com.voidreclaimer.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.CarriedEntities;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.space.hold.Holds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What a body takes no harm from (the owner's answer of 2026-11-12, i028). The vision says the only dangers are the environment and your own flying, so
 * every player's body, a shell or the main one, is invulnerable to the damage types in {@code #void_reclaimer:harmless_to_bodies}: melee, drowning and
 * suffocation by default, and a pack edits the tag. It is decided where vanilla asks whether a body can be hurt at all ({@link EntityInvulnerabilityCheckEvent}),
 * and not by cancelling the hurt: in this NeoForge, a cancelled {@code LivingIncomingDamageEvent} leaves a damage container on the entity's stack for
 * good, and suffocation comes every tick. The Danger list is untouched: a crash, a flare or a rock hurts as {@code fly_into_wall} ({@link BodyCrash}),
 * which is not in the tag, and so do {@code /kill} and the void.
 *
 * <p>A body does not breathe either: while drowning is in the tag, its air never runs down under water ({@link LivingBreatheEvent}), so the
 * bubbles above the hotbar stay full and none burst for a drowning that can't hurt it. A pack that takes drowning out of the tag gets the
 * air bar back with the damage.
 *
 * <p>A body that is stuck in blocks, and so would suffocate, is moved to the nearest free spot instead, looked for once a second nearby and every fifth second
 * further out. It is left where it is when something else is moving it: carried, seated, held in a ship's frame ({@code space/hold}, whose rules lift a body
 * clear first), creative or spectating, or when it is a big body with hit boxes, which the flight rules ({@code ServerFlightHandler}) send back to where it was
 * clear, or, where that spot is stuck too (a block put on the body), to the nearest spot its boxes are clear at ({@link BoxCollision#nearestClear}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BodyHarm {
    /** Ticks between two looks at whether a body is stuck. */
    public static final int RELIEF_TICKS = 20;
    /** How far a stuck body looks for room each second, in blocks each way. */
    public static final int NEAR_RADIUS = 3;
    /** And every fifth second: the wide look tests a body's box thousands of times, which a big body in rock should not pay every second. */
    public static final int RELIEF_RADIUS = 8;
    private static final int FAR_EVERY = 5;
    /** How deep in a vessel's blocks, in blocks, counts as in them, and not only touching. */
    private static final double IN_VESSEL = 1.0E-3;

    /** The offsets to look at, nearest first, worked out once: they depend on nothing but the radius. */
    private static final List<BlockPos> NEAR = offsets(NEAR_RADIUS);
    private static final List<BlockPos> FAR = offsets(RELIEF_RADIUS);

    private BodyHarm() {}

    @SubscribeEvent
    public static void onInvulnerabilityCheck(EntityInvulnerabilityCheckEvent event) {
        if (event.getEntity() instanceof ServerPlayer && event.getSource().is(ModTags.HARMLESS_TO_BODIES)) {
            event.setInvulnerable(true);
        }
    }

    /** A body keeps its air while drowning can't hurt it: on both sides, so the client's bubbles never count down between two syncs. */
    @SubscribeEvent
    public static void onBreathe(LivingBreatheEvent event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        onBreatheTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.BODY_HARM_BREATHE_ON_CLIENT, framed);
    }

    private static void onBreatheTimed(LivingBreatheEvent event) {
        if (event.getEntity() instanceof Player player && player.level().damageSources().drown().is(ModTags.HARMLESS_TO_BODIES)) {
            event.setCanBreathe(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && due(player.tickCount)) {
            relieve(player);
        }
    }

    /** Whether a body is looked at on this tick of its own: once a second. */
    static boolean due(int tickCount) {
        return tickCount % RELIEF_TICKS == 0;
    }

    /** Whether this look is the wide one, out to {@link #RELIEF_RADIUS}: every fifth second. */
    static boolean wide(int tickCount) {
        return tickCount % (RELIEF_TICKS * FAR_EVERY) == 0;
    }

    /**
     * Moves a body that is stuck in blocks to the nearest spot where it fits and holds no liquid; where there is none it stays, unharmed. Only when suffocation is
     * harmless to bodies (the tag still says so), the body is not creative, spectating, seated, carried or held in a ship's frame, and it really is stuck: in
     * the world's blocks, or with its eyes in a vessel's ({@link #inVessel}). A spot it is moved to is clear of both.
     */
    public static void relieve(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!level.damageSources().inWall().is(ModTags.HARMLESS_TO_BODIES) || player.isCreative() || player.isSpectator() || player.isPassenger()
                || Holds.isHeld(player) || CarriedEntities.isCarried(player) || isBig(player)) {
            return;
        }
        AABB box = player.getBoundingBox();
        if (!(player.isInWall() && !level.noCollision(player, box)) && !inVessel(level, eyes(player))) {
            return;
        }
        List<BlockPos> offsets = wide(player.tickCount) ? FAR : NEAR;
        firstFree(offsets, offset -> {
            AABB moved = box.move(offset.getX(), offset.getY(), offset.getZ());
            return level.noCollision(player, moved) && !level.containsAnyLiquid(moved) && !inVessel(level, moved);
        }).ifPresent(offset -> {
            player.teleportTo(level, player.getX() + offset.getX(), player.getY() + offset.getY(), player.getZ() + offset.getZ(), player.getYRot(), player.getXRot());
            // A move the server made is no flight: the speed check would otherwise pull the body back to where it was stuck.
            player.getData(ModAttachments.FLIGHT_TRACKER).clear();
        });
    }

    /**
     * Whether {@code box} is in a vessel's own blocks, deeper than touching. Vanilla's checks ({@code isInWall}, {@code noCollision}) read only
     * the world's blocks, so a body a vessel was assembled round, or one a vessel came to rest on, would stay inside it (i028's look, 2026-11-19).
     */
    public static boolean inVessel(Level level, AABB box) {
        List<BodyBoxes.Box> body = List.of(BodyBoxes.Box.of(box));
        return BodyBoxes.deepest(body, BoxCollision.shipsNear(level, body, 0.0)) > IN_VESSEL;
    }

    /** Where vanilla looks for a block over a body's eyes ({@code Entity.isInWall}): a flat square four fifths of its width. */
    private static AABB eyes(Player player) {
        double width = player.getBbWidth() * 0.8;
        return AABB.ofSize(player.getEyePosition(), width, 1.0E-6, width);
    }

    /** Whether the body has hit boxes of its own (a Ship, a Titan): flown on the client, and the flight rules' business, which send one deep in blocks for two seconds back to where it was clear. */
    private static boolean isBig(ServerPlayer player) {
        // A walker with extra boxes (a Colossus) stands on its vanilla box, so it is relieved in a wall as the Mech is (Colossus PR 3a).
        return BodyBoxes.kind(Bodies.view(player).chassis()) == BodyBoxes.Kind.BOXES;
    }

    /**
     * The offset nearest the origin that {@code free} accepts, out to {@code radius} blocks each way, or empty if there is none. Nearest by distance; of two
     * as near, the higher one (a body stuck in a floor comes up), then by x and z, so the answer does not depend on how the search runs. The origin itself is
     * not asked: that is where the body is stuck. Pure, so it is unit tested.
     */
    static Optional<BlockPos> nearest(int radius, Predicate<BlockPos> free) {
        return firstFree(offsets(radius), free);
    }

    private static Optional<BlockPos> firstFree(List<BlockPos> offsets, Predicate<BlockPos> free) {
        return offsets.stream().filter(free).findFirst();
    }

    /** The offsets of the wide look, out to {@link #RELIEF_RADIUS}, nearest first: a big body's search for room ({@link BoxCollision#nearestClear}) walks them too. */
    static List<BlockPos> wideOffsets() {
        return FAR;
    }

    /** Every offset within {@code radius} blocks each way but the origin, nearest first, in the order {@link #nearest} says. */
    static List<BlockPos> offsets(int radius) {
        List<BlockPos> offsets = new ArrayList<>();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x != 0 || y != 0 || z != 0) {
                        offsets.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        offsets.sort(Comparator.comparingInt((BlockPos offset) -> offset.getX() * offset.getX() + offset.getY() * offset.getY() + offset.getZ() * offset.getZ())
                .thenComparing(Comparator.<BlockPos>comparingInt(BlockPos::getY).reversed()).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        return List.copyOf(offsets);
    }
}
