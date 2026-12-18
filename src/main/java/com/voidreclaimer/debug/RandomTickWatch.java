package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * {@code /void_reclaimer debug randomtick watch [<pos>] [ticks]} (backlog item n1201g-randomtick-count): read only, counts the random ticks
 * one block really receives over a number of server ticks (300 unless told, at most {@value #MAX_TICKS}), and then says the count beside the
 * count expected (the game rule {@code randomTickSpeed} picks per section a tick, so a block expects that many in 4,096 each tick), with the
 * chunk and section it is in and the readout's verdict ({@link RandomTickReadout#now}). A ship's block is watched in its plot: Sable leaves
 * the plot's chunks to vanilla's {@code ServerLevel.tickChunk} (it patches only who counts as near), so the same count covers them.
 *
 * <p>The count is taken in {@code RandomTickWatchMixin}, at the two calls in {@code tickChunk} that hand a picked block its random tick
 * (its state's, its fluid's). With no watch running the hook reads one static field ({@link #on}) and branches: nothing is made and nothing
 * looked up. One watch at a time: a new one ends the old (its result goes to its own reader). Nothing is changed: no block, save, packet or
 * rule.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class RandomTickWatch {
    public static final int DEFAULT_TICKS = 300;
    /** Ten minutes: about nine random ticks of one block at the default speed of 3. */
    public static final int MAX_TICKS = 12_000;

    /**
     * The one field the hot path reads: true only while a watch runs. Written and read on the server thread (commands, the tick event and
     * {@code tickChunk} all run there), so it needs no lock.
     */
    public static boolean on;
    @Nullable
    private static Watch current;

    private RandomTickWatch() {}

    private static final class Watch {
        final ServerLevel level;
        final int x;
        final int y;
        final int z;
        final int length;
        final Consumer<Result> report;
        int ticks;
        long speedSum;
        int blockTicks;
        int fluidTicks;

        Watch(ServerLevel level, BlockPos pos, int length, Consumer<Result> report) {
            this.level = level;
            this.x = pos.getX();
            this.y = pos.getY();
            this.z = pos.getZ();
            this.length = length;
            this.report = report;
        }
    }

    /**
     * What a watch saw: the block (as it is at the end) and where it is ({@code where}: in the world or a ship's plot), the ticks watched and
     * the sum of the speeds that ran in them ({@code speedSum}), the random ticks its state and its fluid were given, the chunk and section,
     * whether the section counts a randomly ticking block now, and the readout's verdict now ({@link RandomTickReadout#now}).
     */
    public record Result(String block, int x, int y, int z, String where, int ticks, long speedSum, int blockTicks, int fluidTicks,
            boolean sectionTicks, String now) {
        public int count() {
            return blockTicks + fluidTicks;
        }
    }

    /**
     * Adds one watched tick to the sum of speeds: the tick's {@code randomTickSpeed}, or nothing when the level's ticks were frozen (the
     * game picks no block then) or the speed is not above 0.
     */
    static long addTick(long speedSum, int speed, boolean frozen) {
        return frozen || speed <= 0 ? speedSum : speedSum + speed;
    }

    /** The random ticks one block expects from {@code speedSum} picks of its section: one in 4,096 for each. */
    static double expected(long speedSum) {
        return (double) speedSum / RandomTickReadout.SECTION_BLOCKS;
    }

    /** The lines said when a watch ends. */
    public static List<String> lines(Result r) {
        List<String> lines = new ArrayList<>();
        lines.add("Random tick watch ended after " + r.ticks() + (r.ticks() == 1 ? " tick: " : " ticks: ") + r.block() + " at " + r.x() + " "
                + r.y() + " " + r.z() + ", " + r.where());
        double mean = r.ticks() == 0 ? 0 : (double) r.speedSum() / r.ticks();
        lines.add("  random ticks received: " + r.count() + " (its state " + r.blockTicks() + ", its fluid " + r.fluidTicks() + "); expected "
                + String.format(Locale.ROOT, "%.2f", expected(r.speedSum())) + " (randomTickSpeed " + (mean == Math.rint(mean)
                        ? String.valueOf((long) mean) : String.format(Locale.ROOT, "%.1f on average", mean))
                + " x " + r.ticks() + " ticks / " + String.format(Locale.ROOT, "%,d", RandomTickReadout.SECTION_BLOCKS) + " blocks of a section)");
        lines.add("  chunk " + (r.x() >> 4) + " " + (r.z() >> 4) + ", section " + (r.y() >> 4) + " (y " + ((r.y() >> 4) << 4) + " to "
                + (((r.y() >> 4) << 4) + 15) + "): " + (r.sectionTicks() ? "counts a randomly ticking block" : "counts no randomly ticking block"));
        lines.add("  random ticks now: " + r.now());
        return lines;
    }

    /**
     * Called from {@code tickChunk} for a block given its random tick, only while {@link #on}: counts it when it is the watched block.
     * {@code fluid}: the fluid's tick, not the state's.
     */
    public static void ticked(ServerLevel level, BlockPos pos, boolean fluid) {
        Watch watch = current;
        if (watch == null || watch.level != level || pos.getX() != watch.x || pos.getY() != watch.y || pos.getZ() != watch.z) {
            return;
        }
        if (fluid) {
            watch.fluidTicks++;
        } else {
            watch.blockTicks++;
        }
    }

    /**
     * Starts a watch of the block at {@code pos} for {@code ticks} (clamped to 1 to {@value #MAX_TICKS}), ending one already running;
     * {@code report} gets the result when it ends. Null when started, else why not.
     */
    @Nullable
    public static String arm(ServerLevel level, BlockPos pos, int ticks, Consumer<Result> report) {
        if (level.isOutsideBuildHeight(pos)) {
            return "Nothing to watch at " + pos.toShortString() + ": outside the level's height";
        }
        if (level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())) == null) {
            return "Nothing to watch at " + pos.toShortString() + ": its chunk is not loaded";
        }
        stop();
        current = new Watch(level, pos, Math.max(1, Math.min(MAX_TICKS, ticks)), report);
        on = true;
        return null;
    }

    /** The random ticks the running watch has counted so far (its state's and its fluid's), or -1 when none runs. */
    public static int countSoFar() {
        Watch watch = current;
        return watch == null ? -1 : watch.blockTicks + watch.fluidTicks;
    }

    /** Ends the running watch now and reports it; its result, or null when none ran. */
    @Nullable
    public static Result stop() {
        Watch watch = current;
        on = false;
        current = null;
        if (watch == null) {
            return null;
        }
        Result result = result(watch);
        lines(result).forEach(VoidReclaimer.LOGGER::info);
        watch.report.accept(result);
        return result;
    }

    private static Result result(Watch watch) {
        BlockPos pos = new BlockPos(watch.x, watch.y, watch.z);
        ServerLevel level = watch.level;
        LevelChunk chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(watch.x), SectionPos.blockToSectionCoord(watch.z));
        String block = chunk == null ? "(not loaded now)" : BuiltInRegistries.BLOCK.getKey(chunk.getBlockState(pos).getBlock()).toString();
        boolean sectionTicks = chunk != null
                && chunk.getSection(chunk.getSectionIndexFromSectionY(SectionPos.blockToSectionCoord(watch.y))).isRandomlyTicking();
        return new Result(block, watch.x, watch.y, watch.z, SectionReadout.where(level, pos), watch.ticks, watch.speedSum, watch.blockTicks,
                watch.fluidTicks, sectionTicks, RandomTickReadout.now(RandomTickReadout.read(level, pos)));
    }

    /** {@code debug randomtick watch <pos> [ticks]}: the result's lines go to the one who asked. */
    public static int command(CommandSourceStack source, BlockPos pos, int ticks) {
        String refused = arm(source.getLevel(), pos, ticks, result -> lines(result).forEach(line -> source.sendSuccess(() -> Component.literal(line), false)));
        if (refused != null) {
            source.sendFailure(Component.literal(refused));
            return 0;
        }
        int length = Math.max(1, Math.min(MAX_TICKS, ticks));
        source.sendSuccess(() -> Component.literal("Counting the random ticks of the block at " + pos.toShortString() + " for " + length
                + " ticks; the count follows"), false);
        return 1;
    }

    /** {@code debug randomtick watch [ticks]}: the block under the crosshair (a ship's block is found in its plot). */
    public static int looked(CommandSourceStack source, int ticks) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        BlockPos pos = SectionReadout.lookedPos(source);
        return pos == null ? 0 : command(source, pos, ticks);
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        Watch watch = current;
        if (watch == null) {
            return;
        }
        watch.ticks++;
        watch.speedSum = addTick(watch.speedSum, watch.level.getGameRules().getInt(GameRules.RULE_RANDOMTICKING),
                watch.level.isDebug() || !watch.level.tickRateManager().runsNormally());
        if (watch.ticks >= watch.length) {
            stop();
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        on = false;
        current = null;
    }
}
