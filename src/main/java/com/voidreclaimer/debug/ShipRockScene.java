package com.voidreclaimer.debug;

import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.station.GravityGeneratorBlock;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The test scene {@code ship_rock} (idea n1128f-scene-ship-against-rock), to look in a client at a body held in the world's frame that
 * meets a ship's blocks ({@code ship-meets-walker}, 2026-11-28, and its review's three paths): a flat rock of world blocks with a
 * plane-mode Gravity Generator in its top, on an endless energy source, its field reaching over the rock and the whole of a ship's deck
 * that rests against the rock's east face, its top level with the rock's, so a body walks off the rock onto the deck. A pig stands on
 * each. The three paths: a sneaking player's edge stop at the deck's far edge (still off near a ship), letting go on the deck
 * ({@code debug holdbodies off}: lifted clear of the hull), and the deck moving off ({@code debug shipspeed}: it carries the body).
 * The ship has nothing to drive it. Building again takes the old ship, pigs and blocks away first.
 */
public final class ShipRockScene {
    public static final String PREFIX = "Ship Rock ";
    public static final String TAG = "void_reclaimer.ship_rock_scene";
    /** The rock runs from {@code ROCK} blocks west of the origin to the block just west of it; the deck from the origin east. */
    public static final int ROCK = 9;
    /** The rock's depth under its top, in blocks. */
    public static final int ROCK_DEPTH = 4;
    /** The deck's length east of the origin, and the half width of both (z). */
    public static final int DECK = 7;
    public static final int HALF = 3;
    /** The generator's spot in the rock's top, west of the origin, and its field's radius: over the rock and the whole deck. */
    public static final int GENERATOR = 5;
    public static final int FIELD = 14;

    private ShipRockScene() {}

    /** Builds the scene with the deck's west middle block at {@code origin}; returns where to look from: on the rock, facing the deck. */
    public static TestScenes.View build(ServerLevel level, BlockPos origin) {
        remove(level, origin);
        BlockState hull = ModBlocks.HULL.values().iterator().next().block().get().defaultBlockState();
        for (BlockPos at : BlockPos.betweenClosed(origin.offset(0, 0, -HALF), origin.offset(DECK - 1, 0, HALF))) {
            level.setBlock(at, hull, Block.UPDATE_ALL);
        }
        // The deck first: assembled, it leaves the world, so its gathering cannot reach the rock laid against it next.
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(origin, level, 4000, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, origin, gathered.blocks(), gathered.boundingBox());
        ship.setName(PREFIX + "deck");
        BlockState rock = ModBlocks.ASTEROID_SILICATE.get().defaultBlockState();
        for (BlockPos at : BlockPos.betweenClosed(origin.offset(-ROCK, -ROCK_DEPTH, -HALF - 1), origin.offset(-1, 0, HALF + 1))) {
            level.setBlock(at, rock, Block.UPDATE_ALL);
        }
        BlockPos generatorAt = origin.offset(-GENERATOR, 0, 0);
        Block endless = BuiltInRegistries.BLOCK.get(FrameScenes.ENDLESS_ENERGY);
        if (endless != Blocks.AIR) {
            level.setBlock(generatorAt.below(), endless.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(generatorAt, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState().setValue(GravityGeneratorBlock.FACING, Direction.UP), Block.UPDATE_ALL);
        if (level.getBlockEntity(generatorAt) instanceof GravityGeneratorBlockEntity generator) {
            generator.setMode(GravityMode.PLANE);
            generator.setBoxShape(false);
            generator.setRadius(FIELD);
            generator.setStrength(1.0);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
        }
        pig(level, Vec3.atBottomCenterOf(origin.offset(DECK / 2, 1, HALF - 1)));
        pig(level, Vec3.atBottomCenterOf(origin.offset(-3, 1, -HALF + 1)));
        return new TestScenes.View(Vec3.atBottomCenterOf(origin.offset(-ROCK + 1, 1, 0)), -90f, 15f);
    }

    private static void pig(ServerLevel level, Vec3 feet) {
        var pig = EntityType.PIG.create(level);
        pig.moveTo(feet.x, feet.y + 0.05, feet.z, -90f, 0f);
        pig.addTag(TAG);
        level.addFreshEntity(pig);
    }

    /** Takes the scene's ship, its pigs wherever they went within 96 blocks, and its rock away. */
    public static void remove(ServerLevel level, BlockPos origin) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        for (ServerSubLevel ship : ships(level)) {
            container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
        for (Entity entity : level.getEntities((Entity) null, new AABB(origin).inflate(96), e -> e.getTags().contains(TAG))) {
            com.voidreclaimer.space.hold.Holds.release(entity);
            entity.discard();
        }
        for (BlockPos at : BlockPos.betweenClosed(origin.offset(-ROCK - 2, -ROCK_DEPTH - 2, -HALF - 3), origin.offset(DECK + 2, 4, HALF + 3))) {
            if (!level.getBlockState(at).isAir()) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** The ships the scene built. */
    public static List<ServerSubLevel> ships(ServerLevel level) {
        return SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                .filter(ship -> ship instanceof ServerSubLevel && !ship.isRemoved() && ship.getName() != null && ship.getName().startsWith(PREFIX))
                .map(ship -> (ServerSubLevel) ship).toList();
    }
}
