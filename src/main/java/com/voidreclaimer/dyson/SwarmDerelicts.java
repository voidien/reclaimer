package com.voidreclaimer.dyson;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.SatellitesWornEvent;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.RelicPick;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.SpawnHandler;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Derelict satellites (the owner's answer n1206g-swarm-derelicts, 2026-12-06: some worn satellites drift down as derelicts holding part
 * of their parts). When a launch wears out ({@link SatellitesWornEvent}), {@code dyson.derelictShare} of its satellites, at most
 * {@code dyson.derelictsPerWear}, drift down into deep space, each {@value #NEAREST} to {@value #FARTHEST} blocks across from a player
 * there (a random one; the spawn with none) and within {@value #HEIGHT} of their height. Each waits in the level's saved
 * {@link DerelictsWaiting} until every chunk it covers is loaded, never loading one itself, and is then set there from a design of
 * {@code #void_reclaimer:derelicts} picked by its seed, as {@code relic build} would build it. It is set only into air, so it never
 * overwrites rock or anything built: a derelict that meets either is set without the blocks that would have gone there.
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
        return Math.min(most, whole + (roll < expected - whole ? 1 : 0));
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
            driftDown(level, anchor(level), level.getRandom().nextLong());
        }
    }

    /** A random player in {@code level} who is not a spectator, or the spawn. */
    static BlockPos anchor(ServerLevel level) {
        List<ServerPlayer> players = level.players().stream().filter(player -> !player.isSpectator()).toList();
        return players.isEmpty() ? BlockPos.containing(SpawnHandler.spawnPosition())
                : players.get(level.getRandom().nextInt(players.size())).blockPosition();
    }

    /**
     * A derelict drifts down round {@code anchor}, built from {@code seed}: it waits, and is set at once if its chunks are loaded. Returns
     * where it waits, or null when {@link DerelictsWaiting#MOST} already wait or {@code level} is not deep space.
     */
    @Nullable
    public static BlockPos driftDown(ServerLevel level, BlockPos anchor, long seed) {
        DerelictsWaiting waiting = waiting(level);
        if (!ModDimensions.isDeepSpace(level) || !waiting.hasRoom()) {
            return null;
        }
        BlockPos at = spot(anchor, RandomSource.create(seed), level.getMinBuildHeight() + EDGE, level.getMaxBuildHeight() - EDGE);
        level.setData(ModAttachments.SWARM_DERELICTS, waiting.with(new DerelictsWaiting.Waiting(at, seed)));
        setLoaded(level);
        return at;
    }

    /** Sets every waiting derelict whose chunks are all loaded, and takes it off the list. Returns how many were set. */
    public static int setLoaded(ServerLevel level) {
        DerelictsWaiting waiting = waiting(level);
        if (waiting.waiting().isEmpty()) {
            return 0;
        }
        List<Relics.Entry> designs = Relics.derelicts(level);
        List<DerelictsWaiting.Waiting> set = new ArrayList<>();
        for (DerelictsWaiting.Waiting one : waiting.waiting()) {
            if (!level.getChunkSource().hasChunk(one.at().getX() >> 4, one.at().getZ() >> 4)) {
                continue;
            }
            // With no design (a pack emptied the tag) it waits on, for a pack that gives it one.
            Built built = build(level, one, designs);
            if (built != null && built.blocks().stream().allMatch(block -> level.getChunkSource().hasChunk(block.at().getX() >> 4, block.at().getZ() >> 4))) {
                Relics.write(level, built.entry(), built.blocks(), at -> level.getBlockState(at).isAir());
                set.add(one);
            }
        }
        if (!set.isEmpty()) {
            level.setData(ModAttachments.SWARM_DERELICTS, waiting.without(set));
        }
        return set.size();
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
        return new Built(entry, Relics.build(level.getServer(), spot, entry));
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && ModDimensions.isDeepSpace(level) && level.getGameTime() % LOOK_TICKS == 0) {
            setLoaded(level);
        }
    }
}
