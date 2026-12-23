package com.voidreclaimer.dyson;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.SatellitesWornEvent;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.RelicPick;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.ship.jump.JumpClear;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Derelict satellites (the owner's answer n1206g-swarm-derelicts, 2026-12-06: some worn satellites drift down as derelicts holding part
 * of their parts). When a launch wears out ({@link SatellitesWornEvent}), {@code dyson.derelictShare} of its satellites, at most
 * {@code dyson.derelictsPerWear}, drift down into deep space, each {@value #NEAREST} to {@value #FARTHEST} blocks across from a player
 * there (a random one: with nobody in deep space none comes down) and within {@value #HEIGHT} of their height. Each waits in the level's
 * saved {@link DerelictsWaiting} until its spot is loaded now, never loading a chunk itself, and is then set there from a design of
 * {@code #void_reclaimer:derelicts} picked by its seed, as {@code relic build} would build it, but only where its whole box and a margin
 * of {@value #MARGIN} round it are clear ({@link #clear}): no block, no vessel, no entity but loose items. Where they are not, a few more
 * spots round it are tried, and it waits on if none is clear, so it never comes down into a base, a ship or a contraption.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SwarmDerelicts {
    /** How near and far across a derelict comes down from its player, in blocks. */
    public static final int NEAREST = 48;
    public static final int FARTHEST = 160;
    /** How far above or below its player's height. */
    public static final int HEIGHT = 32;
    /** Kept this far inside the level's floor and ceiling, so a template stands whole. */
    public static final int EDGE = 16;
    /** Blocks round a derelict's box that must be clear too. */
    public static final int MARGIN = 2;
    /** More spots tried round one whose own is not clear. */
    public static final int TRIES = 4;
    /** Half a derelict's width with its margin, rounded up: the chunks within it are checked before it is built. */
    static final int REACH = 10;
    /** How often waiting derelicts are looked at, in ticks. */
    public static final int LOOK_TICKS = 20;

    private SwarmDerelicts() {}

    /**
     * How many derelicts {@code worn} satellites come down as: {@code share} of them, at most {@code most}, the part of one decided by
     * {@code roll} (0 to 1), so a launch of 10 with a share of 0.02 gives one 20% of the time. Pure.
     */
    public static int howMany(long worn, double share, int most, double roll) {
        if (worn <= 0 || share <= 0 || most <= 0) {
            return 0;
        }
        double expected = Math.min(worn * share, most);
        int whole = (int) Math.floor(expected);
        return whole + (roll < expected - whole ? 1 : 0);
    }

    /** Where a derelict comes down round {@code anchor}, from {@code random}, between the heights {@code lowest} and {@code highest}. Pure. */
    public static BlockPos spot(BlockPos anchor, RandomSource random, int lowest, int highest) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        double across = NEAREST + random.nextDouble() * (FARTHEST - NEAREST);
        int y = anchor.getY() + random.nextInt(2 * HEIGHT + 1) - HEIGHT;
        return new BlockPos(anchor.getX() + Mth.floor(Math.cos(angle) * across), Mth.clamp(y, lowest, Math.max(lowest, highest)),
                anchor.getZ() + Mth.floor(Math.sin(angle) * across));
    }

    /** The derelicts waiting in {@code level} (deep space's; none elsewhere). */
    public static DerelictsWaiting waiting(ServerLevel level) {
        return level.getData(ModAttachments.SWARM_DERELICTS);
    }

    @SubscribeEvent
    static void onWorn(SatellitesWornEvent event) {
        ServerLevel level = event.getLevel();
        int count = howMany(event.getCount(), Config.DYSON_DERELICT_SHARE.get(), Config.DYSON_DERELICTS_PER_WEAR.get(), level.getRandom().nextDouble());
        for (int i = 0; i < count; i++) {
            BlockPos anchor = anchor(level);
            if (anchor != null) {
                driftDown(level, anchor, level.getRandom().nextLong());
            }
        }
    }

    /** A random player in {@code level} who is not a spectator, or null with none: with nobody in deep space, none comes down. */
    @Nullable
    static BlockPos anchor(ServerLevel level) {
        List<ServerPlayer> players = level.players().stream().filter(player -> !player.isSpectator()).toList();
        return players.isEmpty() ? null : players.get(level.getRandom().nextInt(players.size())).blockPosition();
    }

    /**
     * A derelict drifts down round {@code anchor}, built from {@code seed}: it waits, and is set at once if its chunks are loaded. Returns
     * where it waits, or null when {@link DerelictsWaiting#MOST} already wait or {@code level} is not deep space.
     */
    @Nullable
    public static BlockPos driftDown(ServerLevel level, BlockPos anchor, long seed) {
        if (!ModDimensions.isDeepSpace(level) || !waiting(level).hasRoom()) {
            return null;
        }
        DerelictsWaiting waiting = waiting(level);
        BlockPos at = spot(anchor, RandomSource.create(seed), level.getMinBuildHeight() + EDGE, level.getMaxBuildHeight() - EDGE);
        level.setData(ModAttachments.SWARM_DERELICTS, waiting.with(new DerelictsWaiting.Waiting(at, seed)));
        setLoaded(level);
        return at;
    }

    /**
     * Sets every waiting derelict whose spot is loaded now and clear ({@link #clear}), and takes it off the list. One whose spot is loaded
     * but not clear tries {@value #TRIES} more spots round it, from its seed, and waits on if none of those is both. Returns how many were set.
     */
    public static int setLoaded(ServerLevel level) {
        DerelictsWaiting waiting = waiting(level);
        if (waiting.waiting().isEmpty()) {
            return 0;
        }
        List<Relics.Entry> designs = Relics.derelicts(level);
        List<DerelictsWaiting.Waiting> set = new ArrayList<>();
        for (DerelictsWaiting.Waiting one : waiting.waiting()) {
            // With no design (a pack emptied the tag) it waits on, for a pack that gives it one.
            if (!designs.isEmpty() && loadedNow(level, one.at()) && setNear(level, one, designs)) {
                set.add(one);
            }
        }
        if (!set.isEmpty()) {
            level.setData(ModAttachments.SWARM_DERELICTS, waiting.without(set));
        }
        return set.size();
    }

    /** Sets {@code one} at its spot, or at the first of {@value #TRIES} more round it, that is loaded now and clear. */
    private static boolean setNear(ServerLevel level, DerelictsWaiting.Waiting one, List<Relics.Entry> designs) {
        for (int n = 0; n <= TRIES; n++) {
            BlockPos at = n == 0 ? one.at()
                    : spot(one.at(), RandomSource.create(one.seed() + n), level.getMinBuildHeight() + EDGE, level.getMaxBuildHeight() - EDGE);
            if (!loadedNow(level, at)) {
                continue;
            }
            Built built = build(level, new DerelictsWaiting.Waiting(at, one.seed()), designs);
            if (built != null && clear(level, built.blocks())) {
                Relics.write(level, built.entry(), built.blocks(), pos -> true);
                return true;
            }
        }
        return false;
    }

    /**
     * Whether every chunk within {@value #REACH} blocks of {@code at} across is loaded now (never one only asked for, so the server never
     * waits on one), which holds a derelict's whole box with its margin: checked before it is built.
     */
    static boolean loadedNow(ServerLevel level, BlockPos at) {
        for (int cx = (at.getX() - REACH) >> 4; cx <= (at.getX() + REACH) >> 4; cx++) {
            for (int cz = (at.getZ() - REACH) >> 4; cz <= (at.getZ() + REACH) >> 4; cz++) {
                if (level.getChunkSource().getChunkNow(cx, cz) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Whether the box of {@code blocks}, grown by {@value #MARGIN}, is clear: in chunks loaded now, touching no block and no vessel
     * ({@link JumpClear#clear}, as a jump's landing), and holding no entity but loose items. So a derelict never comes down into a base,
     * a ship, a contraption's sweep or a drone.
     */
    public static boolean clear(ServerLevel level, List<Relics.Placed> blocks) {
        if (blocks.isEmpty()) {
            return false;
        }
        AABB box = null;
        for (Relics.Placed block : blocks) {
            AABB one = new AABB(block.at());
            box = box == null ? one : box.minmax(one);
        }
        AABB grown = box.inflate(MARGIN);
        return JumpClear.clear(level, List.of(), grown)
                && level.getEntities((Entity) null, grown, entity -> !(entity instanceof ItemEntity)).isEmpty();
    }

    /** A waiting derelict's design and every block of it, or null with no design in the tag. */
    public record Built(Relics.Entry entry, List<Relics.Placed> blocks) {}

    /** What {@code one} is built as, from the designs of {@code #void_reclaimer:derelicts} ({@link Relics#derelicts}), picked by its seed. */
    @Nullable
    public static Built build(ServerLevel level, DerelictsWaiting.Waiting one, List<Relics.Entry> designs) {
        Relics.Entry entry = RelicPick.pick(one.seed(), designs, design -> design.id().hashCode(), design -> design.design().weight());
        if (entry == null) {
            return null;
        }
        RelicField.Spot spot = new RelicField.Spot(0, 0, one.at(), one.seed(), Math.floorMod((int) one.seed(), 4));
        // No locked room: a derelict is no region's wreck, so nothing could ever wake it (relic/WreckWake).
        Relics.Entry plain = new Relics.Entry(entry.id(), entry.design().withLockedRoom(java.util.Optional.empty()));
        return new Built(plain, Relics.build(level.getServer(), spot, plain));
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && ModDimensions.isDeepSpace(level) && level.getGameTime() % LOOK_TICKS == 0) {
            setLoaded(level);
        }
    }
}
