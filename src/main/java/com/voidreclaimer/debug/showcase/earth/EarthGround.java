package com.voidreclaimer.debug.showcase.earth;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.terraform.TerraformProfile;
import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.earth.RuinedEarthChunkGenerator;
import com.voidreclaimer.earth.RuinedTerrain;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.terraform.TerraformProfiles;
import com.voidreclaimer.terraform.Terraforming;
import java.util.function.IntBinaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * The planet's own ground for an exhibit on Earth. The showcase clears an exhibit's whole room to air before it builds, ground and all, so
 * an Earth exhibit puts the ground back first, as the generator made it ({@link RuinedEarthChunkGenerator#fillTerrain}): stone under
 * {@link RuinedEarthChunkGenerator#SLAG_DEPTH} layers of Ashen Slag, healed as a Spire would heal it where its sector is restored. A
 * {@code top} can level part of it, a pad for a tower or a label. Views stand on the ground, since Earth has gravity and fall damage.
 */
final class EarthGround {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private EarthGround() {}

    /** The planet's surface at (x, z) in the world, the top solid block's y. */
    static int surface(ServerLevel level, int x, int z) {
        return RuinedTerrain.surfaceY(level.getSeed(), x, z);
    }

    /** What the generator puts at height {@code y} of a column whose top solid block is at {@code top}; air above it. Pure. */
    static Layer layer(int y, int top) {
        if (y > top) {
            return Layer.AIR;
        }
        return y > top - RuinedEarthChunkGenerator.SLAG_DEPTH ? Layer.SLAG : Layer.STONE;
    }

    /** A block of a column, as the generator makes it. */
    enum Layer {
        AIR, SLAG, STONE;

        BlockState state() {
            return switch (this) {
                case AIR -> Blocks.AIR.defaultBlockState();
                case SLAG -> ModBlocks.ASHEN_SLAG.get().defaultBlockState();
                case STONE -> Blocks.STONE.defaultBlockState();
            };
        }
    }

    /**
     * Puts the ground of the exhibit's room back, a chunk to a step: every column up to {@code top} (world x and z to the y of its top
     * block), and healed where its sector is restored. Below the room nothing was cleared, and nothing is touched.
     */
    static void regrow(Plan plan, Site site, IntBinaryOperator top) {
        BoundingBox room = site.bounds();
        for (int chunkX = room.minX() >> 4; chunkX <= room.maxX() >> 4; chunkX++) {
            for (int chunkZ = room.minZ() >> 4; chunkZ <= room.maxZ() >> 4; chunkZ++) {
                int cx = chunkX;
                int cz = chunkZ;
                plan.then("put the ground back in chunk " + cx + " " + cz, at -> regrowChunk(at, cx, cz, top));
            }
        }
    }

    /**
     * The planet's own surface, levelled to {@code y} inside each box given by a pair of corners from the anchor (x and z only): {@code
     * from, to, from, to...}.
     */
    static IntBinaryOperator levelled(Site site, int y, BlockPos... corners) {
        if (corners.length % 2 != 0) {
            throw new IllegalArgumentException("corners come in pairs");
        }
        int boxes = corners.length / 2;
        int[][] box = new int[boxes][];
        for (int i = 0; i < boxes; i++) {
            BlockPos from = corners[2 * i];
            BlockPos to = corners[2 * i + 1];
            box[i] = new int[] {site.anchor().getX() + Math.min(from.getX(), to.getX()), site.anchor().getX() + Math.max(from.getX(), to.getX()),
                    site.anchor().getZ() + Math.min(from.getZ(), to.getZ()), site.anchor().getZ() + Math.max(from.getZ(), to.getZ())};
        }
        ServerLevel level = site.level();
        return (x, z) -> {
            for (int[] b : box) {
                if (x >= b[0] && x <= b[1] && z >= b[2] && z <= b[3]) {
                    return y;
                }
            }
            return surface(level, x, z);
        };
    }

    private static void regrowChunk(Site site, int chunkX, int chunkZ, IntBinaryOperator top) {
        ServerLevel level = site.level();
        BoundingBox room = site.bounds();
        SectorMap map = SectorMap.of(level);
        TerraformProfile healed = profile(level);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = Math.max(room.minX(), chunkX << 4); x <= Math.min(room.maxX(), (chunkX << 4) + 15); x++) {
            for (int z = Math.max(room.minZ(), chunkZ << 4); z <= Math.min(room.maxZ(), (chunkZ << 4) + 15); z++) {
                if (!RuinedTerrain.onPlanet(x, z)) {
                    continue;
                }
                int columnTop = top.applyAsInt(x, z);
                for (int y = room.minY(); y <= Math.min(columnTop, room.maxY()); y++) {
                    level.setBlock(at.set(x, y, z), layer(y, columnTop).state(), FLAGS);
                }
                if (map.isRestored(Sectors.at(x, z))) {
                    Terraforming.swapColumn(level, healed, x, z);
                }
            }
        }
    }

    /** The profile a Spire heals with: the datapack's, or the built-in one if a pack took it away. */
    static TerraformProfile profile(ServerLevel level) {
        return level.registryAccess().registry(VoidReclaimerRegistries.TERRAFORM_PROFILE).map(registry -> registry.get(TerraformProfiles.RESTORED))
                .orElseGet(TerraformProfiles::restored);
    }

    /** Heals one chunk of a sector as a Spire's pulse does: its columns rewritten and its biome turned, then resent. */
    static void healChunk(ServerLevel level, int sector, int chunkX, int chunkZ) {
        TerraformProfile healed = profile(level);
        level.getChunk(chunkX, chunkZ);
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;
        for (int x = minX; x < minX + 16; x++) {
            for (int z = minZ; z < minZ + 16; z++) {
                if (Sectors.contains(sector, x, z)) {
                    Terraforming.swapColumn(level, healed, x, z);
                }
            }
        }
        var biome = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(healed.biome());
        Terraforming.rewriteBiomes(level, Math.max(minX, Sectors.minX(sector)), Math.min(minX + 15, Sectors.minX(sector) + Sectors.SIZE - 1),
                Math.max(minZ, Sectors.minZ(sector)), Math.min(minZ + 15, Sectors.minZ(sector) + Sectors.SIZE - 1), biome);
    }

    /** What is wrong with the ground under the exhibit's anchor and the corners of its room: each must stand on the planet's ground. */
    static java.util.List<String> problems(Site site) {
        java.util.List<String> problems = new java.util.ArrayList<>();
        BoundingBox room = site.bounds();
        for (BlockPos at : java.util.List.of(site.anchor(), new BlockPos(room.minX(), 0, room.minZ()), new BlockPos(room.maxX(), 0, room.maxZ()))) {
            int x = at.getX();
            int z = at.getZ();
            int ground = site.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
            if (ground < Math.min(room.minY(), surface(site.level(), x, z))) {
                problems.add("no ground at " + x + " " + z + ": the top block is at " + ground);
            }
        }
        return problems;
    }

    /** A view standing on the planet's ground at {@code (x, z)} from the anchor, looking {@code yaw} and {@code pitch}. */
    static TestScenes.View standing(Site site, int x, int z, float yaw, float pitch) {
        int worldX = site.anchor().getX() + x;
        int worldZ = site.anchor().getZ() + z;
        int ground = site.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, worldX, worldZ);
        int y = site.level().hasChunk(worldX >> 4, worldZ >> 4) ? ground : surface(site.level(), worldX, worldZ) + 1;
        return new TestScenes.View(Vec3.atBottomCenterOf(new BlockPos(worldX, y, worldZ)), yaw, pitch);
    }
}
