package com.voidreclaimer.blackhole;

import com.voidreclaimer.space.FieldHeight;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.blackhole.BlackHoleKind;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitMath;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The black holes of a level: where they lie ({@link BlackHoleField}, from the seed), and what the level remembers of each, its mass and
 * the kind it was when that was first written, so a datapack that changes the kinds' weights later doesn't turn a black hole someone has
 * found into another, and whether it has been found (black holes Phase 3): a found black hole stays known for good and shows as a HUD
 * mark. Only deep space has them.
 */
public final class BlackHoles {
    private static final String NAME = VoidReclaimer.MOD_ID + "_black_holes";

    private BlackHoles() {}

    /**
     * A black hole as it is now.
     *
     * @param spot     where it lies and its region
     * @param kindId   its kind's id
     * @param kind     its kind
     * @param mass     its mass against its kind's, 1 when first found: it grows from what falls in and shrinks as it is mined
     */
    public record Hole(BlackHoleField.Spot spot, ResourceLocation kindId, BlackHoleKind kind, double mass) {
        public Vec3 centre() {
            return spot.centre();
        }

        /** Its edge's radius in blocks: its kind's, grown or shrunk with its mass. */
        public double edge() {
            return kind.radius() * mass;
        }

        /** How hard it pulls: GM, in blocks cubed per second squared. */
        public double strength() {
            return kind.pull() * OrbitMath.strength(edge());
        }

        /** How far out its inner band reaches, where hull blocks break, in blocks. */
        public double innerBand() {
            return kind.innerBand() * edge();
        }

        /** How far out its working band reaches, where a Matter Extractor works, in blocks. */
        public double workingBand() {
            return kind.workingBand() * edge();
        }

        /** How far out it pulls, in blocks. */
        public double reach() {
            return kind.reach() * edge();
        }
    }

    /**
     * A row the level keeps for one black hole. {@code found} came with Phase 3: a save from before it reads as not found, so a black hole
     * met before then is found again the next time a body comes within its pull.
     */
    record Row(int regionX, int regionZ, ResourceLocation kind, double mass, boolean found) {
        static final Codec<Row> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("region_x").forGetter(Row::regionX),
                Codec.INT.fieldOf("region_z").forGetter(Row::regionZ),
                ModCodecs.ID.fieldOf("kind").forGetter(Row::kind),
                Codec.DOUBLE.fieldOf("mass").forGetter(Row::mass),
                Codec.BOOL.optionalFieldOf("found", false).forGetter(Row::found)
        ).apply(instance, Row::new));

        Row withFound(boolean now) {
            return new Row(regionX, regionZ, kind, mass, now);
        }
    }

    static final class Data extends SavedData {
        final Map<Long, Row> rows = new HashMap<>();

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.put("holes", Row.CODEC.listOf().encodeStart(NbtOps.INSTANCE, List.copyOf(rows.values())).getOrThrow());
            return tag;
        }

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data data = new Data();
            // A row that can't be read is left out with a line in the log; rows of a kind that is gone are kept (CLAUDE.md, rule 9).
            Row.CODEC.listOf().parse(NbtOps.INSTANCE, tag.getList("holes", Tag.TAG_COMPOUND))
                    .resultOrPartial(error -> VoidReclaimer.LOGGER.warn("Some saved black holes can't be read: {}", error))
                    .ifPresent(rows -> rows.forEach(row -> data.rows.put(BlackHoleField.key(row.regionX(), row.regionZ()), row)));
            return data;
        }
    }

    private static final SavedData.Factory<Data> FACTORY = new SavedData.Factory<>(Data::new, Data::load, null);

    private static Data data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** Where the black holes of {@code level} lie, or null if it has none. */
    @Nullable
    public static BlackHoleField fieldOf(ServerLevel level) {
        // Only where the rocks are ours, as natural gravity does: a datapack's own generator for deep space has none.
        if (!ModDimensions.isDeepSpace(level) || !(level.getChunkSource().getGenerator() instanceof AsteroidChunkGenerator) || !Config.BLACK_HOLES.get()) {
            return null;
        }
        List<BlackHoleField.Weighted> kinds = new ArrayList<>();
        Registry<BlackHoleKind> registry = level.registryAccess().registryOrThrow(VoidReclaimerRegistries.BLACK_HOLE_KIND);
        registry.entrySet().forEach(entry -> kinds.add(new BlackHoleField.Weighted(entry.getKey().location(), entry.getValue().weight())));
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        return new BlackHoleField(level.getSeed(), spawn, Config.BLACK_HOLE_CLEARANCE.get(), Config.BLACK_HOLE_REGION.get(),
                Config.BLACK_HOLE_REGION.get() / 10, Config.BLACK_HOLE_HEIGHT_RANGE.get(),
                level.getMinBuildHeight() + FieldHeight.MARGIN, level.getMaxBuildHeight() - 1 - FieldHeight.MARGIN, kinds);
    }

    /** The black hole at {@code spot} as the level knows it, or null if its kind is gone. */
    @Nullable
    public static Hole of(ServerLevel level, BlackHoleField.Spot spot) {
        Row row = data(level).rows.get(spot.key());
        ResourceLocation kindId = row != null ? row.kind() : spot.kind();
        BlackHoleKind kind = level.registryAccess().registryOrThrow(VoidReclaimerRegistries.BLACK_HOLE_KIND).get(kindId);
        return kind == null ? null : new Hole(spot, kindId, kind, row != null ? row.mass() : 1.0);
    }

    /** The nearest black hole to {@code at} across the plane, within {@code rings} regions, or null. */
    @Nullable
    public static Hole nearest(ServerLevel level, Vec3 at, int rings) {
        BlackHoleField field = fieldOf(level);
        BlackHoleField.Spot spot = field == null ? null : field.nearest(at.x, at.z, rings);
        return spot == null ? null : of(level, spot);
    }

    /**
     * Writes a row for {@code hole} as it is now, unless the level has one already: a black hole a body has come within reach of keeps
     * its kind from then on, whatever a pack later does to the kinds' weights (the owner's answer of 2026-11-13).
     */
    public static void remember(ServerLevel level, Hole hole) {
        Data data = data(level);
        if (data.rows.putIfAbsent(hole.spot().key(), new Row(hole.spot().regionX(), hole.spot().regionZ(), hole.kindId(), hole.mass(), false)) == null) {
            changed(level, data);
        }
    }

    /**
     * Finds {@code hole} for good, writing its row first if the level has none ({@link #remember}), and tells addons
     * ({@link BlackHoleFoundEvent}) the first time. Returns whether it was newly found; one found already is left as it is.
     */
    public static boolean find(ServerLevel level, Hole hole, ResourceLocation how, @Nullable Entity finder) {
        remember(level, hole);
        Data data = data(level);
        long key = hole.spot().key();
        Row row = data.rows.get(key);
        if (row.found()) {
            return false;
        }
        data.rows.put(key, row.withFound(true));
        changed(level, data);
        NeoForge.EVENT_BUS.post(new BlackHoleFoundEvent(level, hole.centre(), hole.kindId(), hole.edge(), how, finder));
        return true;
    }

    /** Whether the black hole at {@code spot} has been found. */
    public static boolean found(ServerLevel level, BlackHoleField.Spot spot) {
        Row row = data(level).rows.get(spot.key());
        return row != null && row.found();
    }

    /** Makes the black hole at {@code spot} not found again, keeping its row (its kind and mass): {@code debug blackhole forget}. */
    public static boolean unfind(ServerLevel level, BlackHoleField.Spot spot) {
        Data data = data(level);
        Row row = data.rows.get(spot.key());
        if (row == null || !row.found()) {
            return false;
        }
        data.rows.put(spot.key(), row.withFound(false));
        changed(level, data);
        return true;
    }

    /**
     * Every found black hole of the level whose kind is still there and whose region the seed still puts one in, in no set order. A row
     * whose kind is gone, or whose region the config no longer fills, is kept as saved but not shown.
     */
    public static List<Hole> foundHoles(ServerLevel level) {
        BlackHoleField field = fieldOf(level);
        if (field == null) {
            return List.of();
        }
        List<Hole> out = new ArrayList<>();
        for (Row row : data(level).rows.values()) {
            if (!row.found()) {
                continue;
            }
            BlackHoleField.Spot spot = field.in(row.regionX(), row.regionZ());
            Hole hole = spot == null ? null : of(level, spot);
            if (hole != null) {
                out.add(hole);
            }
        }
        return out;
    }

    /** Whether the level keeps a row for the black hole at {@code spot}. */
    public static boolean known(ServerLevel level, BlackHoleField.Spot spot) {
        return data(level).rows.containsKey(spot.key());
    }

    /** Drops the row for the black hole at {@code spot}, so it is the seed's again: for tests, which must leave the level as they found it. */
    public static void forget(ServerLevel level, BlackHoleField.Spot spot) {
        Data data = data(level);
        if (data.rows.remove(spot.key()) != null) {
            changed(level, data);
        }
    }

    /** Sets a black hole's mass, against its kind's; the row keeps its kind from then on. */
    public static void setMass(ServerLevel level, Hole hole, double mass) {
        Data data = data(level);
        Row old = data.rows.get(hole.spot().key());
        data.rows.put(hole.spot().key(), new Row(hole.spot().regionX(), hole.spot().regionZ(), hole.kindId(), mass, old != null && old.found()));
        changed(level, data);
    }

    /** After every change to {@code level}'s rows: they are saved, and the black holes the pull keeps for the tick are read again. */
    private static void changed(ServerLevel level, Data data) {
        data.setDirty();
        BlackHolePull.changed(level);
    }
}
