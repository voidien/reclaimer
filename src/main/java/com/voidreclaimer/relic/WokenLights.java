package com.voidreclaimer.relic;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The lights of a woken wreck (waker-pack): those {@link WreckLights#place} gives it, had it kept any, hung in its loaded chunks as it wakes
 * and in every other one as that loads. A wreck that keeps lights anyway gets no second set. Each chunk is seen to once, and saved with that
 * ({@code woken_lights_hung}), so a light taken down stays down. Loads no chunk. On the server thread.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class WokenLights {
    private static final int REMEMBERED = 8;
    /** Without a neighbour update: a light holds on to nothing, and its neighbour may lie in a chunk that is not loaded. */
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Map<Long, List<WreckLights.Light>> PLACED = Collections.synchronizedMap(new LinkedHashMap<>(REMEMBERED * 2, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, List<WreckLights.Light>> eldest) {
            return size() > REMEMBERED;
        }
    });

    private WokenLights() {}

    /** The lights waking this wreck hangs; none for one that keeps lights already. */
    public static List<WreckLights.Light> of(ServerLevel level, RelicField.Spot spot, Relics.Entry entry) {
        return WreckLights.lit(spot.seed(), Config.RELIC_LIT_SHARE.get()) ? List.of()
                : PLACED.computeIfAbsent(spot.seed() ^ entry.design().hashCode(), key -> place(spot.seed(), Relics.blocks(level.getServer(), spot, entry)));
    }

    /** Where the lights of a wreck of {@code blocks} go: never in its locked room, whose empty cells are among them, nor before that room's door. */
    public static List<WreckLights.Light> place(long seed, List<Relics.Placed> blocks) {
        Set<BlockPos> taken = new HashSet<>();
        List<BlockPos> solid = new ArrayList<>();
        for (Relics.Placed block : blocks) {
            taken.add(block.at());
            if (block.state().is(ModBlocks.WRECK_DOOR.get())) {
                taken.add(block.at().relative(block.state().getValue(WreckDoorBlock.FACING)));
            }
            if (!block.state().isAir()) {
                solid.add(block.at());
            }
        }
        return List.copyOf(WreckLights.place(seed, solid, taken));
    }

    /** Hangs the lights of a wreck just woken in the chunks loaded now. */
    static void hang(ServerLevel level, RelicField.Spot spot, Relics.Entry entry) {
        List<WreckLights.Light> lights = of(level, spot, entry);
        lights.stream().map(light -> new ChunkPos(light.at())).distinct().forEach(pos -> {
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (chunk != null) {
                hang(level, chunk, lights);
            }
        });
    }

    /** Hangs those of {@code lights} that lie in {@code chunk}, in cells still empty beside a block, unless it has been seen to before. */
    private static void hang(ServerLevel level, LevelChunk chunk, List<WreckLights.Light> lights) {
        if (hung(chunk)) {
            return;
        }
        boolean any = false;
        for (WreckLights.Light light : lights) {
            if (new ChunkPos(light.at()).equals(chunk.getPos())) {
                any = true;
                if (level.getBlockState(light.at()).isAir() && held(level, light.at())) {
                    level.setBlock(light.at(), Relics.lightBlock(light.kind()).defaultBlockState(), QUIETLY);
                }
            }
        }
        if (any) {
            chunk.setData(ModAttachments.WOKEN_LIGHTS_HUNG, true);
        }
    }

    /** Asked without {@code getData}, which would give every chunk near a woken wreck the mark, to be saved. */
    private static boolean hung(LevelChunk chunk) {
        return Boolean.TRUE.equals(chunk.getExistingDataOrNull(ModAttachments.WOKEN_LIGHTS_HUNG));
    }

    /** Whether something is left for a light at {@code pos} to hang on; a neighbour in a chunk that is not loaded counts as there. */
    private static boolean held(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (!level.isLoaded(next) || !level.getBlockState(next).isAir()) {
                return true;
            }
        }
        return false;
    }

    /** The awake wreck whose region {@code pos} lies in, near enough to have a part of it there, or null. */
    @javax.annotation.Nullable
    private static RelicField.Spot awakeAt(ServerLevel level, ChunkPos pos) {
        WrecksAwake awake = level.getData(ModAttachments.WRECKS_AWAKE);
        RelicField field = awake.regions().isEmpty() ? null : Relics.fieldOf(level);
        if (field == null || !awake.has(field.regionOf(pos.getMinBlockX()), field.regionOf(pos.getMinBlockZ()))) {
            return null;
        }
        return RelicBeacons.wreckAt(field, new BlockPos(pos.getMiddleBlockX(), 0, pos.getMiddleBlockZ()));
    }

    /** A chunk can't be written to while it loads, so it waits for the next tick. */
    @SubscribeEvent
    static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk && awakeAt(level, chunk.getPos()) != null
                && !hung(chunk)) {
            level.getData(ModAttachments.WOKEN_LIGHTS_DUE).add(chunk.getPos().toLong());
        }
    }

    @SubscribeEvent
    static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level && level.hasData(ModAttachments.WOKEN_LIGHTS_DUE)) {
            level.getData(ModAttachments.WOKEN_LIGHTS_DUE).remove(event.getChunk().getPos().toLong());
        }
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.hasData(ModAttachments.WOKEN_LIGHTS_DUE)) {
            return;
        }
        LongSet due = level.getData(ModAttachments.WOKEN_LIGHTS_DUE);
        if (due.isEmpty()) {
            return;
        }
        List<LevelChunk> ready = new ArrayList<>();
        for (LongIterator each = due.iterator(); each.hasNext(); ) {
            long pos = each.nextLong();
            LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(pos), ChunkPos.getZ(pos));
            if (chunk != null) {
                ready.add(chunk);
                each.remove();
            }
        }
        RelicField field = Relics.fieldOf(level);
        for (LevelChunk chunk : ready) {
            RelicField.Spot spot = awakeAt(level, chunk.getPos());
            Relics.Entry entry = spot == null ? null : Relics.designOf(spot, field.distance(spot.at()), Relics.designs(level));
            if (entry != null) {
                hang(level, chunk, of(level, spot, entry));
            }
        }
    }
}
