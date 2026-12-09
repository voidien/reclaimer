package com.voidreclaimer.asteroid;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.Config;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.asteroid.AsteroidVein;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.BarrenChunkGenerator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.phys.Vec3;

/**
 * The deep space generator: the flat void generator with the asteroids of an {@link AsteroidField} carved in. Giants of
 * hundreds of blocks work because nothing here is a structure (structures only reach about 128 blocks from their start
 * chunk): each chunk asks the field about its own cell and places the blocks of the bodies that cross it.
 *
 * <p>The world seed arrives in {@link #createState}, which runs when the level is created, before any chunk is made.
 * Sodium is not involved: these are ordinary blocks in ordinary chunks.
 */
public final class AsteroidChunkGenerator extends BarrenChunkGenerator {
    public static final MapCodec<AsteroidChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(BarrenChunkGenerator::settings)
    ).apply(instance, instance.stable(AsteroidChunkGenerator::new)));

    /** Clear space around the deep space spawn, from the nearest edge of any body. */
    public static final double SPAWN_CLEARANCE = 300;

    private volatile long seed;
    @Nullable
    private volatile AsteroidField field;

    public AsteroidChunkGenerator(FlatLevelGeneratorSettings settings) {
        super(settings);
    }

    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> structureSetLookup, RandomState randomState, long seed) {
        this.seed = seed;
        this.field = null;
        return super.createState(structureSetLookup, randomState, seed);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    /** Where this world's wrecks lie in {@code level}, inside its height. */
    public RelicField relics(net.minecraft.world.level.LevelHeightAccessor level) {
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        return new RelicField(seed, spawn, Config.RELIC_CLEARANCE.get(), Config.RELIC_REGION.get(), Config.RELIC_HEIGHT_RANGE.get(),
                level.getMinBuildHeight() + com.voidreclaimer.space.FieldHeight.MARGIN,
                level.getMaxBuildHeight() - 1 - com.voidreclaimer.space.FieldHeight.MARGIN).hidingIn(this::hideaway);
    }

    /**
     * A hidden wreck (hollow-hidden-wreck; the owner's answer n1207d-hollow): when a hollow giant's cavern lies in the asteroid cell of a
     * region's wreck spot or one of the 26 round it, and inside the region's margin, the wreck lies in the nearest such cavern instead.
     */
    @javax.annotation.Nullable
    private BlockPos hideaway(BlockPos at, int minX, int maxX, int minZ, int maxZ, int floor, int ceiling) {
        AsteroidField field = field();
        int cx = Math.floorDiv(at.getX(), AsteroidField.CELL);
        int cy = Math.floorDiv(at.getY(), AsteroidField.CELL);
        int cz = Math.floorDiv(at.getZ(), AsteroidField.CELL);
        List<AsteroidBody> near = new java.util.ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    near.addAll(field.bodiesIn(cx + dx, cy + dy, cz + dz));
                }
            }
        }
        return AsteroidHollows.hideaway(near, Config.HOLLOW_SHARE.get(), at, minX, maxX, minZ, maxZ, floor, ceiling);
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        super.applyBiomeDecoration(level, chunk, structures);
        Relics.place(level, chunk, relics(level));
        // An ice cave's frozen-in cache (ice-cave-cache), with its loot, once its rock and any wreck are in.
        IceCaches.place(level, chunk.getPos(), field(), Config.HOLLOW_SHARE.get(), Config.ICE_CACHE_SHARE.get());
        com.voidreclaimer.blackhole.BlackHoleRings.place(level, chunk);
    }

    private AsteroidField field() {
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        AsteroidField current = field;
        if (current == null || !current.spawn().equals(spawn)) {
            current = new AsteroidField(seed, spawn, SPAWN_CLEARANCE);
            field = current;
        }
        return current;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState, StructureManager structureManager,
                                                        ChunkAccess chunk) {
        return super.fillFromNoise(blender, randomState, structureManager, chunk).thenApply(filled -> {
            fillAsteroids(field(), filled, structureManager.registryAccess().registryOrThrow(VoidReclaimerRegistries.ASTEROID_VEIN).stream().toList());
            return filled;
        });
    }

    /**
     * How many times as rich as near spawn {@code body}'s veins are, by how far across its middle lies from the field's spawn and the
     * {@code asteroids.veinRicher*} config: the whole body alike, so it reads the same from any of its chunks.
     */
    public static double veinRichness(AsteroidField field, AsteroidBody body) {
        double across = Math.hypot(body.center().x - field.spawn().x, body.center().z - field.spawn().z);
        return AsteroidVeins.richness(across, Config.VEIN_RICHER_FROM.get(), Config.VEIN_RICHER_DOUBLE_AT.get(), Config.VEIN_RICHER_MOST.get());
    }

    /** Places the blocks of every body that crosses {@code chunk}, with {@code veins} through them. Public for tests. */
    public static void fillAsteroids(AsteroidField field, ChunkAccess chunk, List<AsteroidVein> veins) {
        fillAsteroids(field, chunk, veins, com.voidreclaimer.space.NaturalFields.rules());
    }

    /**
     * The same, by {@code gravity}: a rock big enough to pull by these rules gets a Dense Core for the block at its middle (the owner's
     * answer of 2026-11-10). Rocks generated before that keep plain rock there, and pull all the same.
     */
    public static void fillAsteroids(AsteroidField field, ChunkAccess chunk, List<AsteroidVein> veins, com.voidreclaimer.space.NaturalGravity.Rules gravity) {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        int minY = chunk.getMinBuildHeight();
        int maxY = chunk.getMaxBuildHeight() - 1;
        int cx = Math.floorDiv(minX, AsteroidField.CELL);
        int cz = Math.floorDiv(minZ, AsteroidField.CELL);
        Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        double crystals = Config.CRYSTAL_SHARE.get();
        double hollows = Config.HOLLOW_SHARE.get();
        for (int cy = Math.floorDiv(minY, AsteroidField.CELL); cy <= Math.floorDiv(maxY, AsteroidField.CELL); cy++) {
            for (AsteroidBody body : field.bodiesIn(cx, cy, cz)) {
                double extent = body.maxExtent();
                // One cell past the rock on every side, where its crystals grow.
                int fromX = Math.max(minX, Mth.floor(body.center().x - extent) - 1);
                int toX = Math.min(minX + 15, Mth.ceil(body.center().x + extent) + 1);
                int fromZ = Math.max(minZ, Mth.floor(body.center().z - extent) - 1);
                int toZ = Math.min(minZ + 15, Mth.ceil(body.center().z + extent) + 1);
                int fromY = Math.max(minY, Mth.floor(body.center().y - extent) - 1);
                int toY = Math.min(maxY, Mth.ceil(body.center().y + extent) + 1);
                if (fromX > toX || fromY > toY || fromZ > toZ) {
                    continue;
                }
                BlockState rock = blockFor(body.kind());
                List<AsteroidVein> here = AsteroidVeins.of(body, veins);
                double richness = veinRichness(field, body);
                BlockPos core = com.voidreclaimer.space.NaturalGravity.core(body, gravity);
                BlockState crystal = ModBlocks.crystalBlock(body.kind()).defaultBlockState();
                // A hollow giant (hollow-giants): its cavern and crack are carved out, and its cavern's walls grow clusters.
                AsteroidHollows.Hollow hollow = AsteroidHollows.of(body, hollows);
                AsteroidCrystals.Rock solid = hollow == null ? (rx, ry, rz) -> body.contains(rx + 0.5, ry + 0.5, rz + 0.5)
                        : (rx, ry, rz) -> body.contains(rx + 0.5, ry + 0.5, rz + 0.5) && !hollow.carves(body, rx + 0.5, ry + 0.5, rz + 0.5);
                for (int x = fromX; x <= toX; x++) {
                    for (int z = fromZ; z <= toZ; z++) {
                        for (int y = fromY; y <= toY; y++) {
                            if (hollow != null && body.contains(x + 0.5, y + 0.5, z + 0.5) && hollow.carves(body, x + 0.5, y + 0.5, z + 0.5)) {
                                if (AsteroidCrystals.at(body.noiseSeed(), x, y, z, hollow.crystalShare(), solid)) {
                                    chunk.setBlockState(pos.set(x, y, z), crystal, false);
                                    oceanFloor.update(x & 15, y, z & 15, crystal);
                                    surface.update(x & 15, y, z & 15, crystal);
                                }
                            } else if (body.contains(x + 0.5, y + 0.5, z + 0.5)) {
                                AsteroidVein vein = AsteroidVeins.at(body, here, richness, x + 0.5, y + 0.5, z + 0.5);
                                BlockState state = vein == null ? rock : BuiltInRegistries.BLOCK.getOptional(vein.block()).map(Block::defaultBlockState).orElse(rock);
                                if (core != null && core.getX() == x && core.getY() == y && core.getZ() == z) {
                                    state = ModBlocks.DENSE_CORE.get().defaultBlockState();
                                    // As WorldGenRegion does for a block with a block entity: the chunk makes the real one when it is whole.
                                    CompoundTag pending = new CompoundTag();
                                    pending.putInt("x", x);
                                    pending.putInt("y", y);
                                    pending.putInt("z", z);
                                    pending.putString("id", "DUMMY");
                                    chunk.setBlockEntityNbt(pending);
                                }
                                chunk.setBlockState(pos.set(x, y, z), state, false);
                                oceanFloor.update(x & 15, y, z & 15, state);
                                surface.update(x & 15, y, z & 15, state);
                            } else if (AsteroidCrystals.at(body.noiseSeed(), x, y, z, crystals, solid) && chunk.getBlockState(pos.set(x, y, z)).isAir()) {
                                // A glowing cluster against the rock (asteroid-crystals); a body made later that fills the cell takes it.
                                chunk.setBlockState(pos, crystal, false);
                                oceanFloor.update(x & 15, y, z & 15, crystal);
                                surface.update(x & 15, y, z & 15, crystal);
                            }
                        }
                    }
                }
            }
        }
    }

    /** The asteroid block of a dust kind. */
    public static BlockState blockFor(ResourceLocation kind) {
        return ModBlocks.asteroidBlock(kind).defaultBlockState();
    }
}
