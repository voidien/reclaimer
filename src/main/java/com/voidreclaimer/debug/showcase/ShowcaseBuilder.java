package com.voidreclaimer.debug.showcase;

import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Builds exhibits through one {@link BuildQueue} per server, a budget's worth a tick. Around every exhibit's own plan it holds the
 * chunks of its room (and of its old room, if a rebuild moved or shrank it), removes the ships and entities its last build left, clears
 * the room, and afterwards puts up its label and supply chest and records it.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShowcaseBuilder {
    /** Every showcase ship's name starts with this, then the exhibit's id. */
    public static final String SHIP_PREFIX = "Showcase ";

    private static final BuildQueue QUEUE = new BuildQueue();

    private ShowcaseBuilder() {}

    public static BuildQueue queue() {
        return QUEUE;
    }

    /** Queues a build of {@code exhibit} at {@code site}; {@code say} hears how it went. */
    public static void build(Site site, Consumer<String> say) {
        Exhibit exhibit = site.exhibit();
        BoundingBox now = site.bounds();
        String dimension = site.level().dimension().location().toString();
        BoundingBox old = ShowcaseState.of(site.level().getServer()).of(exhibit.id())
                .filter(built -> built.dimension().equals(dimension) && !built.bounds().equals(now))
                .map(ShowcaseState.Built::bounds).orElse(null);
        Set<BuildQueue.ChunkRef> chunks = new HashSet<>(chunks(dimension, now));
        if (old != null) {
            chunks.addAll(chunks(dimension, old));
        }
        List<BuildQueue.Step> steps = new ArrayList<>();
        steps.add(BuildQueue.waitForChunks(chunks, exhibit.needsEntities()));
        steps.add(action("remove its old ships", () -> removeShips(site)));
        steps.add(BuildQueue.waitTicks(2));
        steps.add(action("discard its old entities", () -> discardEntities(site, now, old)));
        if (old != null) {
            steps.add(new Clear(site.level(), old));
        }
        steps.add(new Clear(site.level(), now));
        Plan plan = new Plan(site);
        exhibit.plan(site, plan);
        steps.addAll(plan.steps());
        steps.add(action("label it", () -> {
            Labels.label(site, exhibit.label());
            Labels.chest(site, exhibit.supplies(site.level()));
        }));
        steps.add(action("record it", () -> ShowcaseState.record(site.level().getServer(), exhibit.id(),
                new ShowcaseState.Built(dimension, site.anchor(), now, version(), site.level().getGameTime()))));
        QUEUE.add(new BuildQueue.Job(exhibit.id(), steps, chunks, exhibit.needsEntities() ? 2 : 1, new BuildQueue.Listener() {
            @Override
            public void done(String job, long ticks) {
                say.accept("Built " + job + " in " + ticks + " ticks");
            }

            @Override
            public void failed(String job, String step, RuntimeException error) {
                VoidReclaimer.LOGGER.error("Showcase: {} failed at '{}'", job, step, error);
                say.accept("Could not build " + job + " (" + step + "): " + error.getMessage());
            }
        }));
    }

    /** A message to whoever asked for {@code site}'s build, or the log. */
    static void say(Site site, String text) {
        UUID owner = site.owner();
        ServerPlayer player = owner == null ? null : site.level().getServer().getPlayerList().getPlayer(owner);
        if (player != null) {
            player.sendSystemMessage(Component.literal(text));
        }
        VoidReclaimer.LOGGER.info("Showcase: {}", text);
    }

    public static String version() {
        return ModList.get().getModContainerById(VoidReclaimer.MOD_ID).map(mod -> mod.getModInfo().getVersion().toString()).orElse("?");
    }

    private static Set<BuildQueue.ChunkRef> chunks(String dimension, BoundingBox box) {
        Set<BuildQueue.ChunkRef> chunks = new HashSet<>();
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                chunks.add(new BuildQueue.ChunkRef(dimension, x, z));
            }
        }
        return chunks;
    }

    private static BuildQueue.Step action(String what, Runnable action) {
        return new BuildQueue.Step() {
            @Override
            public BuildQueue.Result run(BuildQueue.Context context) {
                action.run();
                return BuildQueue.Result.END_TICK;
            }

            @Override
            public String name() {
                return what;
            }
        };
    }

    /** Removes the ships the exhibit's last build assembled: every ship named after it. */
    private static void removeShips(Site site) {
        String name = SHIP_PREFIX + site.exhibit().id();
        SubLevelContainer container = SubLevelContainer.getContainer(site.level());
        if (container == null) {
            return;
        }
        for (Object any : new ArrayList<>(container.getAllSubLevels())) {
            if (any instanceof ServerSubLevel ship && !ship.isRemoved() && ship.getName() != null
                    && (ship.getName().equals(name) || ship.getName().startsWith(name + " "))) {
                container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            }
        }
    }

    private static void discardEntities(Site site, BoundingBox now, @Nullable BoundingBox old) {
        for (BoundingBox box : old == null ? List.of(now) : List.of(now, old)) {
            for (Entity entity : site.level().getEntitiesOfClass(Entity.class, AABB.of(box).inflate(1), e -> e.getTags().contains(Plan.TAG))) {
                entity.discard();
            }
        }
    }

    /** Clears a room to air, a budget's worth at a time, skipping sections that hold nothing; containers are emptied first, not spilled. */
    private static final class Clear implements BuildQueue.Step {
        private final ServerLevel level;
        private final BoundingBox box;
        private final List<SectionPos> sections = new ArrayList<>();
        private int section;
        private int inSection = -1;

        Clear(ServerLevel level, BoundingBox box) {
            this.level = level;
            this.box = box;
            for (int sx = box.minX() >> 4; sx <= box.maxX() >> 4; sx++) {
                for (int sy = box.minY() >> 4; sy <= box.maxY() >> 4; sy++) {
                    for (int sz = box.minZ() >> 4; sz <= box.maxZ() >> 4; sz++) {
                        sections.add(SectionPos.of(sx, sy, sz));
                    }
                }
            }
        }

        @Override
        public BuildQueue.Result run(BuildQueue.Context context) {
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            while (section < sections.size()) {
                if (!context.left()) {
                    return BuildQueue.Result.MORE;
                }
                SectionPos pos = sections.get(section);
                if (inSection < 0) {
                    context.spend(1);
                    LevelChunk chunk = level.getChunk(pos.x(), pos.z());
                    int index = level.getSectionIndexFromSectionY(pos.y());
                    if (index < 0 || index >= chunk.getSections().length) {
                        section++;
                        continue;
                    }
                    LevelChunkSection held = chunk.getSection(index);
                    if (held.hasOnlyAir()) {
                        section++;
                        continue;
                    }
                    inSection = 0;
                }
                while (inSection < 4096) {
                    if (!context.left()) {
                        return BuildQueue.Result.MORE;
                    }
                    int i = inSection++;
                    at.set(pos.minBlockX() + (i & 15), pos.minBlockY() + (i >> 8 & 15), pos.minBlockZ() + (i >> 4 & 15));
                    if (!box.isInside(at) || level.getBlockState(at).isAir()) {
                        continue;
                    }
                    Clearable.tryClear(level.getBlockEntity(at));
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
                    context.spend(1);
                }
                inSection = -1;
                section++;
            }
            return BuildQueue.Result.DONE;
        }

        @Override
        public String name() {
            return "clear " + box;
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (!QUEUE.idle()) {
            QUEUE.tick(new LevelWorld(event.getServer()), event.getServer().overworld().getGameTime());
        }
    }

    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        QUEUE.cancel();
    }
}
