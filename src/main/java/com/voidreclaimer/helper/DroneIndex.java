package com.voidreclaimer.helper;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.DroneRows;
import com.voidreclaimer.registry.ModCodecs;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * One saved index of every helper drone in the world: its owner, its dimension, its links and its last place (Control Panel plan PR 58,
 * {@code docs/design/plans.md}, "Helper drones"). A drone's links live on the entity, which can be read only while its chunk is loaded,
 * and its owner's list ({@code link/DroneRows}) is in the owner's player file, which an offline LAN guest's is not; so only a world-level
 * index can name an unloaded drone, or a guest's (the owner's answer {@code n1203g-cp2-drones}: a grid lists an unloaded drone as not loaded
 * at its last place, and every drone linked to it, a guest's included). It is kept in the overworld's saved data, under {@link #NAME}.
 *
 * <p>A row is written whenever a drone arrives in a level (spawned, put back from a link or an outbox, its chunk loaded, a change of
 * dimension), whenever its links change ({@link HelperDrone#assign}), when it leaves a chunk (the drone's once-a-second look, so a save
 * never holds a working drone's row more than a chunk behind) and, with its exact place, when its chunk unloads. It is removed when the
 * drone ends for good: picked up, knocked down to its item, or killed. Any other removal (a takeover, an old copy going) keeps it.
 *
 * <p>Each row keeps the drone's link number ({@link HelperDrone#linkEpoch}): an old copy a crash left on the disk never writes over a
 * newer copy's row, nor takes it off. A row that can't be read (a hand edit, a later format) is kept as saved and written back untouched
 * (extensibility rule 9).
 *
 * <p>A crash can leave a ghost: the index is written at an autosave, but a drone's chunk when it unloads, so a drone picked up, its chunk
 * unloaded and saved without it, comes back in the index alone. The index looks for those every {@link #LOOK_TICKS} ticks
 * ({@link #dropGhosts}): a ghost linked to a Station Core would take one of its chunks for good, and stay on the Control Panel's lists.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DroneIndex extends SavedData {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** The file's name in the overworld's {@code data} folder. */
    public static final String NAME = "void_reclaimer_drone_index";

    /** How often the index looks for ghosts, in ticks. A row goes at the second look in a row that finds no drone, so 5 to 10 seconds on. */
    static final int LOOK_TICKS = 100;

    /** A drone as the index knows it: who owns it (none for a drone no one released), where it is, and its links and link number. */
    public record Row(UUID drone, Optional<UUID> owner, ResourceKey<Level> dimension, Vec3 place, HelperLinks links, long epoch) {
        /** A dimension's id, ours when bare. Here, not in the index, so reading a row never starts the index's own setup half-way. */
        private static final Codec<ResourceKey<Level>> DIMENSION = ModCodecs.ID.xmap(id -> ResourceKey.create(Registries.DIMENSION, id), ResourceKey::location);
        static final Codec<Row> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("drone").forGetter(Row::drone),
                UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(Row::owner),
                DIMENSION.fieldOf("dimension").forGetter(Row::dimension),
                Vec3.CODEC.fieldOf("place").forGetter(Row::place),
                HelperLinks.CODEC.optionalFieldOf("links", HelperLinks.EMPTY).forGetter(Row::links),
                Codec.LONG.optionalFieldOf("epoch", 0L).forGetter(Row::epoch)
        ).apply(instance, Row::new));

        /** {@code drone} as it stands now. */
        static Row of(HelperDrone drone) {
            return new Row(drone.getUUID(), Optional.ofNullable(drone.owner()), drone.level().dimension(), drone.position(), drone.links(), drone.linkEpoch());
        }
    }

    static final Codec<ModCodecs.Kept<Row>> ROWS = ModCodecs.keepingUnread(Row.CODEC, "a helper drone's row in the drone index");

    private final Map<UUID, Row> rows = new LinkedHashMap<>();
    private final List<Tag> unread = new ArrayList<>();
    /** The rows the last look found no drone for. Not saved: a load starts looking again. */
    private Set<UUID> missing = Set.of();

    private static final SavedData.Factory<DroneIndex> FACTORY = new SavedData.Factory<>(DroneIndex::new, (tag, registries) -> load(tag), null);

    /** The world's index, in the overworld's saved data. */
    public static DroneIndex of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** The drone {@code drone}'s row, if the index has one. */
    public Optional<Row> row(UUID drone) {
        return Optional.ofNullable(rows.get(drone));
    }

    /** Every row, in the order they were first written. */
    public List<Row> rows() {
        return List.copyOf(rows.values());
    }

    /** The rows of the drones {@code owner} owns. */
    public List<Row> ownedBy(UUID owner) {
        return rows.values().stream().filter(row -> row.owner().filter(owner::equals).isPresent()).toList();
    }

    /** The rows that could not be read, as saved. */
    public List<Tag> unread() {
        return unread.stream().map(Tag::copy).toList();
    }

    /**
     * Puts {@code row} in {@code rows}, and says whether that changed anything: a row with an older link number than the one there is an
     * old copy's, and is not written.
     */
    static boolean put(Map<UUID, Row> rows, Row row) {
        Row there = rows.get(row.drone());
        if (there != null && (there.epoch() > row.epoch() || there.equals(row))) {
            return false;
        }
        rows.put(row.drone(), row);
        return true;
    }

    /** Takes drone {@code id}'s row out of {@code rows} for a copy with link number {@code epoch}: not a newer copy's. Says whether it did. */
    static boolean remove(Map<UUID, Row> rows, UUID id, long epoch) {
        Row there = rows.get(id);
        if (there == null || there.epoch() > epoch) {
            return false;
        }
        rows.remove(id);
        return true;
    }

    /** Whether a drone now at {@code at} in {@code dimension} has left the chunk or the dimension {@code row} has it in. */
    static boolean left(Row row, ResourceKey<Level> dimension, Vec3 at) {
        return !row.dimension().equals(dimension) || !new ChunkPos(net.minecraft.core.BlockPos.containing(row.place())).equals(new ChunkPos(net.minecraft.core.BlockPos.containing(at)));
    }

    /** Writes {@code drone}'s row as it stands: its owner, its links, its exact place. Not for an old copy's (see {@link #put}). */
    static void note(HelperDrone drone) {
        if (drone.level() instanceof ServerLevel level) {
            DroneIndex index = of(level.getServer());
            if (put(index.rows, Row.of(drone))) {
                index.setDirty();
            }
        }
    }

    /** Brings {@code drone}'s row along when it has left the row's chunk or dimension, or writes one it has none of. */
    static void moved(HelperDrone drone) {
        if (drone.level() instanceof ServerLevel level) {
            Row row = of(level.getServer()).rows.get(drone.getUUID());
            if (row == null || left(row, level.dimension(), drone.position())) {
                note(drone);
            }
        }
    }

    /** Takes {@code drone}'s row off: it has ended for good. An old copy's end leaves a newer copy's row. */
    static void forget(HelperDrone drone) {
        if (drone.level() instanceof ServerLevel level) {
            DroneIndex index = of(level.getServer());
            if (remove(index.rows, drone.getUUID(), drone.linkEpoch())) {
                index.setDirty();
            }
        }
    }

    /**
     * Takes drone {@code id}'s row off for a copy with link number {@code epoch}: a drone ended for good with no entity to leave the level,
     * as a flown drone whose body is lost (its wreck holds it as an item, and a drone released from that is a new one). A newer copy's row
     * stays.
     */
    public static void forget(MinecraftServer server, UUID id, long epoch) {
        DroneIndex index = of(server);
        if (remove(index.rows, id, epoch)) {
            index.setDirty();
        }
    }

    /**
     * Whether nothing stands behind {@code row}: its chunk is loaded with its entities, no drone of that id is in any level, and no player
     * flies it or has it in an outbox. An owner who is away may be flying it, and nobody can tell, so that row stays.
     */
    private static boolean ghost(MinecraftServer server, Row row) {
        ServerLevel level = server.getLevel(row.dimension());
        BlockPos at = BlockPos.containing(row.place());
        if (level == null || !level.isLoaded(at) || !level.areEntitiesLoaded(ChunkPos.asLong(at))
                || row.owner().filter(owner -> server.getPlayerList().getPlayer(owner) == null).isPresent()) {
            return false;
        }
        for (ServerLevel any : server.getAllLevels()) {
            if (any.getEntity(row.drone()) instanceof HelperDrone) {
                return false;
            }
        }
        return server.getPlayerList().getPlayers().stream().noneMatch(player -> DroneRows.holds(player, row.drone()));
    }

    /**
     * Takes off every row that this look and the last both found a ghost: one look alone could fall between a drone's leaving one place and
     * arriving at another. A row taken off a drone that is there after all is written again as the drone arrives.
     */
    private void dropGhosts(MinecraftServer server) {
        Set<UUID> found = new HashSet<>();
        for (Row row : rows()) {
            if (!ghost(server, row)) {
                continue;
            }
            if (missing.contains(row.drone())) {
                LOGGER.info("Helper Drone {}: taken off the drone index, no drone is at its last place {} in {}", row.drone(), row.place(), row.dimension().location());
                remove(rows, row.drone(), row.epoch());
                setDirty();
            } else {
                found.add(row.drone());
            }
        }
        missing = found;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % LOOK_TICKS == 0) {
            of(event.getServer()).dropGhosts(event.getServer());
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ROWS.encodeStart(NbtOps.INSTANCE, new ModCodecs.Kept<>(List.copyOf(rows.values()), unread)).result().ifPresent(list -> tag.put("drones", list));
        return tag;
    }

    /** The index saved in {@code tag}: every row that reads, and the rest kept as saved. */
    static DroneIndex load(CompoundTag tag) {
        DroneIndex index = new DroneIndex();
        if (tag.contains("drones")) {
            ROWS.parse(NbtOps.INSTANCE, tag.get("drones")).result().ifPresent(kept -> {
                kept.read().forEach(row -> put(index.rows, row));
                index.unread.addAll(kept.unread());
            });
        }
        return index;
    }

    /** Last in line, so an arrival another listener cancels writes nothing (a cancelled event does not reach this one). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof HelperDrone drone) {
            note(drone);
        }
    }

    /**
     * An unload writes the drone's exact last place; a kill takes the row off. Picking up and knocking down are done in the drone. A real
     * chunk unload says so with no removal reason: the chunk stops being visible first, and the entity leaves the level then, still whole
     * (the {@code UNLOADED_TO_CHUNK} removal comes after, when it no longer counts as in the level), so both are an unload here.
     */
    @SubscribeEvent
    static void onEntityLeave(EntityLeaveLevelEvent event) {
        Entity entity = event.getEntity();
        if (!event.getLevel().isClientSide() && entity instanceof HelperDrone drone) {
            Entity.RemovalReason reason = entity.getRemovalReason();
            if (reason == null || reason == Entity.RemovalReason.UNLOADED_TO_CHUNK) {
                note(drone);
            } else if (reason == Entity.RemovalReason.KILLED) {
                forget(drone);
            }
        }
    }
}
