package com.voidreclaimer.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.CarriedEntities;
import com.voidreclaimer.flight.ServerFlightHandler;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.space.hold.Holds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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
 * further out. Stuck is its eyes in blocks or, since the owner's answer in chat of 2026-12-03 on L32 ("relief when boxed"), its box deep in the world's
 * blocks with its eyes clear; and the spot is one it can leave, a block along one of the 26 directions, where there is one within eight blocks, so a
 * Mech let go in a slanted shaft is not set in a pocket its upright box fits and cannot leave. It is left where it is when something else is moving it: carried, seated, held in a ship's frame ({@code space/hold}, whose rules lift a body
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
    /** How deep in the world's blocks a body's box must be, in blocks on every axis, to count as in them with its eyes clear: a floating-point touch is not. */
    static final double IN_BLOCKS = 1.0E-3;
    /**
     * How far a body must be able to move from a spot relief picks, in blocks, along one of the 26 directions (the owner's answer in chat of
     * 2026-12-03 on L32): a spot it cannot leave is taken only when there is no other within {@link #RELIEF_RADIUS}.
     */
    public static final double LEAVE = 1.0;
    /**
     * How many ticks behind its true place aboard a moving ship the server may have a passenger ({@link #behind}). A client sees the ship some ticks
     * late and stands on what it sees, so while the ship gets going the server has the passenger that far aft, in the wall behind them.
     */
    public static final int BEHIND_TICKS = 6;
    /** How many looks in a row relief waits for a body that seems only behind its ship: one still in its blocks then is taken for stuck. */
    public static final int BEHIND_LOOKS = 4;
    /** The 26 directions a spot is left along, up first (a let-go's way out, most often), each a unit vector. */
    static final List<Vec3> DIRECTIONS = directions();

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

    /**
     * Before the body's own tick, never after it: the server moves its copy of a player by its falling speed in that tick and puts it back where
     * the client has it only afterwards. Looked at in between, a passenger who hovered over a deck on Earth was up to 1.8 blocks down in the
     * hull, and relief moved them off it, twice (relief-before-fall, the two-player run of 2026-12-24).
     */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Pre event) {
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
     * Moves a body that is stuck in blocks to the nearest spot where it fits, holds no liquid and that it can leave ({@link #spot}); where there is
     * none it stays, unharmed. Only when suffocation is harmless to bodies (the tag still says so), the body is not creative, spectating, seated,
     * carried, held in a ship's frame or carried back aboard by a catch-up whose coast still runs, and it really is stuck ({@link #stuck}). A spot it is moved to is clear of the world's blocks and vessels'.
     * A passenger who is only behind their ship ({@link #behind}) is left alone for {@link #BEHIND_LOOKS} looks: lifted a block off the deck, as the
     * two-player run of 2026-12-24 had it, they were left at rest while the ship flew on. The count starts again once relief has moved them and
     * wherever it does not look, so nobody brings old looks out of a seat or a portal.
     */
    public static void relieve(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (skipped(player) != null) {
            player.getData(ModAttachments.FLIGHT_TRACKER).behindLooks(false);
            return;
        }
        AABB box = player.getBoundingBox();
        boolean inWorld = inWorld(level, player, box);
        boolean behind = !inWorld && behind(level, player);
        int looks = player.getData(ModAttachments.FLIGHT_TRACKER).behindLooks(behind);
        if (behind ? looks <= BEHIND_LOOKS : !inWorld && !inVessel(level, eyes(player))) {
            return;
        }
        spot(level, player, box, wide(player.tickCount)).ifPresent(pick -> {
            BlockPos offset = pick.offset();
            player.teleportTo(level, player.getX() + offset.getX(), player.getY() + offset.getY(), player.getZ() + offset.getZ(), player.getYRot(), player.getXRot());
            // A move the server made is no flight: the speed check would otherwise pull the body back to where it was stuck.
            player.getData(ModAttachments.FLIGHT_TRACKER).clear();
            player.getData(ModAttachments.FLIGHT_TRACKER).behindLooks(false);
        });
    }

    /** Why relief leaves {@code player} alone whatever it is in, or null when it looks: the rules {@link #relieve} lists, in its order. */
    @javax.annotation.Nullable
    static String skipped(ServerPlayer player) {
        if (!player.serverLevel().damageSources().inWall().is(ModTags.HARMLESS_TO_BODIES)) {
            return "suffocation is not in #void_reclaimer:harmless_to_bodies";
        }
        if (player.isCreative() || player.isSpectator()) {
            return "creative or spectating";
        }
        if (player.isPassenger()) {
            return "seated";
        }
        if (Holds.isHeld(player)) {
            return "held in a frame, whose rules lift it clear";
        }
        if (CarriedEntities.isCarried(player)) {
            return "carried";
        }
        if (com.voidreclaimer.flight.ShipFrame.coastLeft(player) > 0) {
            // Its place is its client's, flying with the hull, which the server's own move this tick can take into the deck: relief moved
            // such a guest into the Helm's chair on their client, which shoved them out at rest and the tide flung them (rejoin-drift-cause).
            return "carried back aboard by a catch-up, its frame still coasting";
        }
        return isBig(player) ? "a big body, which the flight rules send back to where it was clear" : null;
    }

    /**
     * Whether a body is stuck: its eyes in the world's blocks, its box deeper in them than {@link #IN_BLOCKS} with its eyes clear (the owner's answer
     * in chat of 2026-12-03 on L32, "relief when boxed"), or its eyes in a vessel's ({@link #inVessel}). A box resting on a deck, against a wall or in a
     * hole only touches its blocks, which vanilla's move never takes it past, so only something else (a let-go a lift could not clear, a block put on
     * it, a body grown bigger) puts it deeper.
     */
    static boolean stuck(Level level, Player player, AABB box) {
        return inWorld(level, player, box) || inVessel(level, eyes(player));
    }

    /** The part of {@link #stuck} the world's own blocks decide. */
    private static boolean inWorld(Level level, Player player, AABB box) {
        return (player.isInWall() && !level.noCollision(player, box)) || inWorldBlocks(level, player, box);
    }

    /**
     * Whether {@code player}'s eyes are in a vessel's blocks only because the server has the body behind its place aboard: moved on by the speed of
     * the ship it flies with, up to {@link #BEHIND_TICKS} ticks of it, they are clear. Never with no ship's frame, or in that of a ship at rest.
     */
    static boolean behind(Level level, Player player) {
        AABB eyes = eyes(player);
        if (!inVessel(level, eyes)) {
            return false;
        }
        Vec3 perTick = com.voidreclaimer.flight.ShipFrame.speed(player);
        if (perTick.lengthSqr() == 0.0) {
            return false;
        }
        for (int ticks = 1; ticks <= BEHIND_TICKS; ticks++) {
            if (!inVessel(level, eyes.move(perTick.scale(ticks)))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether {@code box} is deeper than {@link #IN_BLOCKS} in the world's blocks: a floating-point touch is not in them. Blocks only: an entity
     * that stops bodies (a boat, a shulker) and the world border are not, so a body a boat drifts into is not moved for it.
     */
    static boolean inWorldBlocks(Level level, Player player, AABB box) {
        return !level.noBlockCollision(player, box.deflate(IN_BLOCKS));
    }

    /**
     * Where relief would move a body stuck at {@code box}, as an offset: the nearest spot that is clear (of the world's blocks, liquid and vessels)
     * and that its box can leave ({@link #canLeave}), else the nearest clear spot, or empty when there is none. The near look ({@code wide} false)
     * that finds clear spots but none the body can leave looks out to {@link #RELIEF_RADIUS} at once: the body is moved this look, as before, and
     * the wide search is paid once, since a body moved is clear. The nearest clear spot of a slanted shaft let L32's Mech fall into a pocket its
     * upright box fits but cannot leave (the probe of 2026-12-03: 14 of 64 feet offsets, each moved one block and then wedged within 0.81 blocks).
     * A walker with boxes beside its vanilla one (a Colossus's arms) is set down only where those are shallower in the world's blocks than the
     * flight rules allow ({@link ServerFlightHandler#DEEP_OVERLAP}): relief forgets where it was clear, so the flight rules would never pull it out.
     */
    static Optional<Pick> spot(Level level, Player player, AABB box, boolean wide) {
        boolean arms = BodyBoxes.kind(Bodies.view(player).chassis()) == BodyBoxes.Kind.EXTRA;
        Predicate<BlockPos> clear = offset -> {
            AABB moved = box.move(offset.getX(), offset.getY(), offset.getZ());
            return level.noCollision(player, moved) && !level.containsAnyLiquid(moved) && !inVessel(level, moved)
                    && (!arms || BoxCollision.overlapAt(player, player.position().add(offset.getX(), offset.getY(), offset.getZ())) < ServerFlightHandler.DEEP_OVERLAP);
        };
        Predicate<BlockPos> leaves = offset -> canLeave(level, player, box.move(offset.getX(), offset.getY(), offset.getZ()));
        return look(wide, clear, leaves);
    }

    /** A spot relief picked, as an offset from where the body is, and whether the body can leave it ({@link #canLeave}). */
    public record Pick(BlockPos offset, boolean leaves) {}

    /** {@link #spot} on the offsets of the look: the near one, which goes on to the wide one when it finds only spots the body cannot leave. Pure. */
    static Optional<Pick> look(boolean wide, Predicate<BlockPos> clear, Predicate<BlockPos> leaves) {
        Optional<Pick> found = pick(wide ? FAR : NEAR, clear, leaves);
        if (!wide && found.isPresent() && !found.get().leaves()) {
            return pick(FAR, clear, leaves);
        }
        return found;
    }

    /** Of {@code offsets}, in their order, the first that is clear and can be left, else the first that is clear, else empty. Pure. */
    static Optional<Pick> pick(List<BlockPos> offsets, Predicate<BlockPos> clear, Predicate<BlockPos> leaves) {
        BlockPos fallback = null;
        for (BlockPos offset : offsets) {
            if (clear.test(offset)) {
                if (leaves.test(offset)) {
                    return Optional.of(new Pick(offset, true));
                }
                if (fallback == null) {
                    fallback = offset;
                }
            }
        }
        return fallback == null ? Optional.empty() : Optional.of(new Pick(fallback, false));
    }

    /**
     * Whether {@code box} can move {@link #LEAVE} blocks along one of the 26 directions ({@link #DIRECTIONS}), by vanilla's own collision against
     * blocks and then against the blocks of the vessels near it ({@link #sweep}): a spot whose only way out runs into a hull is not one it can leave.
     */
    static boolean canLeave(Level level, Player player, AABB box) {
        double most = LEAVE * LEAVE - 1.0E-6;
        List<BodyBoxes.Box> ships = BoxCollision.shipsNear(level, List.of(BodyBoxes.Box.of(box)), LEAVE);
        for (Vec3 direction : DIRECTIONS) {
            if (sweep(level, player, box, ships, direction.scale(LEAVE)).lengthSqr() >= most) {
                return true;
            }
        }
        return false;
    }

    /** The farthest {@code box} can move, up to {@code most} blocks, along any of the 26 directions: for {@code debug relief}. */
    static double farthest(Level level, Player player, AABB box, double most) {
        double far = 0.0;
        List<BodyBoxes.Box> ships = BoxCollision.shipsNear(level, List.of(BodyBoxes.Box.of(box)), most);
        for (Vec3 direction : DIRECTIONS) {
            far = Math.max(far, sweep(level, player, box, ships, direction.scale(most)).length());
        }
        return far;
    }

    /**
     * How far {@code box} gets of {@code motion}: vanilla's collision against the world's blocks and border, then what is left of that against
     * {@code ships}, the vessels' blocks near it ({@link BoxCollision#shipsNear}), as the flight rules sweep a body ({@link BodyBoxes#move}).
     */
    private static Vec3 sweep(Level level, Player player, AABB box, List<BodyBoxes.Box> ships, Vec3 motion) {
        Vec3 moved = Entity.collideBoundingBox(player, motion, box, level, List.of());
        return ships.isEmpty() ? moved : BodyBoxes.move(List.of(BodyBoxes.Box.of(box)), ships, moved).move();
    }

    /**
     * For {@code debug relief}, read only: whether relief looks at {@code player}, whether it is stuck and why, how far it can move, and where relief
     * would put it, on a near look (four seconds in five) and on the wide one.
     */
    public static List<String> reliefLines(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        AABB box = player.getBoundingBox();
        String name = player.getName().getString();
        List<String> lines = new ArrayList<>();
        String skipped = skipped(player);
        boolean eyesInBlocks = player.isInWall() && !level.noCollision(player, box);
        boolean boxInBlocks = inWorldBlocks(level, player, box);
        boolean eyesInVessel = inVessel(level, eyes(player));
        lines.add(String.format(Locale.ROOT, "%s: %s; eyes in the world's blocks %s, box deeper than %.3f in them %s, eyes in a vessel's %s, so %s",
                name, skipped == null ? "relief looks at it" : "relief leaves it alone: " + skipped, yes(eyesInBlocks), IN_BLOCKS, yes(boxInBlocks),
                yes(eyesInVessel), eyesInBlocks || boxInBlocks || eyesInVessel ? "stuck" : "not stuck"));
        if (!eyesInBlocks && !boxInBlocks && behind(level, player)) {
            lines.add(String.format(Locale.ROOT, "  its eyes are clear within %d ticks of its ship's way: taken as only behind the ship, so relief waits %d looks (%d so far)",
                    BEHIND_TICKS, BEHIND_LOOKS, player.getData(ModAttachments.FLIGHT_TRACKER).behindLooks()));
        }
        lines.add(String.format(Locale.ROOT, "  from here it can move %.2f blocks at most along the 26 directions (it can leave a spot from %.2f)",
                farthest(level, player, box, 2.0 * LEAVE), LEAVE));
        // Four looks in five are near ones, which take the first spot it can leave within NEAR_RADIUS, not the wide look's nearest.
        Optional<Pick> near = spot(level, player, box, false);
        if (near.isEmpty()) {
            lines.add(String.format(Locale.ROOT, "  the near look (each second) finds no clear spot within %d blocks: it waits for the wide look of the fifth second",
                    NEAR_RADIUS));
        } else if (near.get().leaves() && within(near.get().offset(), NEAR_RADIUS)) {
            lines.add(spotLine("the near look's spot (each second), out to " + NEAR_RADIUS + " blocks", near.get()));
        } else {
            lines.add(spotLine(String.format(Locale.ROOT, "the near look (each second) finds only spots it cannot leave within %d blocks, so it looks out to %d at once",
                    NEAR_RADIUS, RELIEF_RADIUS), near.get()));
        }
        Optional<Pick> pick = spot(level, player, box, true);
        lines.add(pick.map(found -> spotLine("the wide look's spot (every fifth second), out to " + RELIEF_RADIUS + " blocks", found))
                .orElse(String.format(Locale.ROOT, "  the wide look's spot (every fifth second): no clear spot within %d blocks", RELIEF_RADIUS)));
        return lines;
    }

    private static String spotLine(String what, Pick found) {
        return String.format(Locale.ROOT, "  %s: %d %d %d off, %s", what, found.offset().getX(), found.offset().getY(), found.offset().getZ(),
                found.leaves() ? "a spot it can leave" : "the nearest clear spot (none it can leave)");
    }

    private static boolean within(BlockPos offset, int radius) {
        return Math.abs(offset.getX()) <= radius && Math.abs(offset.getY()) <= radius && Math.abs(offset.getZ()) <= radius;
    }

    private static String yes(boolean yes) {
        return yes ? "yes" : "no";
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

    /** Whether the body has hit boxes of its own (a Colossus, or a big flyer of an addon's): flown on the client, and the flight rules' business, which send one deep in blocks for two seconds back to where it was clear. */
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

    private static List<Vec3> directions() {
        List<Vec3> directions = new ArrayList<>();
        for (int y = 1; y >= -1; y--) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (x != 0 || y != 0 || z != 0) {
                        directions.add(new Vec3(x, y, z).normalize());
                    }
                }
            }
        }
        // Straight up first, then the rest from the top down.
        directions.sort(Comparator.comparingDouble((Vec3 direction) -> -direction.y).thenComparingDouble(direction -> Math.abs(direction.x) + Math.abs(direction.z)));
        return List.copyOf(directions);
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
