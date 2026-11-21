package com.voidreclaimer.debug;

import com.voidreclaimer.registry.ModBlocks;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The test scene {@code boots}, for Mag Boots and spin gravity ({@code space.hold}): a hull deck with a strip of stone along one edge
 * (not magnetic: the boots let go there) and a Viewport and an iron block set in it; the same deck rolled 90 degrees, to stand on a
 * wall; and a square ring of stone, nothing magnetic in it, that keeps turning fast enough for its spin alone to stand a body on its
 * rim, with a pig inside. Change its spin with {@code debug spin}. The hold rule needs config {@code gravity.holdBodies}
 * ({@code /void_reclaimer debug holdbodies on}). Building again replaces all three.
 */
public final class BootsScene {
    public static final String PREFIX = "Boots ";
    public static final String TAG = "void_reclaimer.boots_scene";
    private static final int DECK = 4;
    /** The ring's half size outside: its rim's inner faces are 6.5 from its axis. */
    public static final int RING = 7;
    /** The ring's spin, rad/s: on its rim that pulls 46% of normal gravity, over the quarter that takes a body. */
    public static final double RING_SPIN = 1.5;
    public static final int WALL_OFFSET = 24;
    public static final int RING_OFFSET = 52;

    private BootsScene() {}

    /** Builds the scene with the level deck at {@code origin}; returns where to look from. */
    public static TestScenes.View build(ServerLevel level, BlockPos origin) {
        remove(level, origin);
        deck(level, origin, new Quaterniond(), "deck");
        deck(level, origin.offset(WALL_OFFSET, 0, 0), new Quaterniond().rotateZ(Math.toRadians(90)), "wall");
        ring(level, origin.offset(RING_OFFSET, 0, 0));
        return new TestScenes.View(Vec3.atCenterOf(origin).add(0, 3, -6), 0f, 20f);
    }

    private static void remove(ServerLevel level, BlockPos origin) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        for (ServerSubLevel ship : ships(level)) {
            container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
        for (Entity entity : level.getEntities((Entity) null, new AABB(origin).inflate(96), e -> e.getTags().contains(TAG))) {
            com.voidreclaimer.space.hold.Holds.release(entity);
            entity.discard();
        }
        for (BlockPos at : BlockPos.betweenClosed(origin.offset(-8, -10, -10), origin.offset(RING_OFFSET + 10, 10, 10))) {
            if (!level.getBlockState(at).isAir()) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static ServerSubLevel assemble(ServerLevel level, BlockPos seed, String name) {
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(seed, level, 4000, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, seed, gathered.blocks(), gathered.boundingBox());
        ship.setName(PREFIX + name);
        return ship;
    }

    /** What the deck is made of at ({@code x}, {@code z}) from its middle: hull, with a stone strip on its east edge, a Viewport and an iron block. */
    public static BlockState deckBlock(int x, int z) {
        if (x == DECK) {
            return Blocks.SMOOTH_STONE.defaultBlockState();
        }
        if (x == 0 && z == 2) {
            return ModBlocks.VIEWPORT.get().defaultBlockState();
        }
        if (x == -2 && z == 2) {
            return Blocks.IRON_BLOCK.defaultBlockState();
        }
        return ModBlocks.HULL.values().iterator().next().block().get().defaultBlockState();
    }

    private static void deck(ServerLevel level, BlockPos middle, Quaterniond turn, String name) {
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-DECK, 0, -DECK), middle.offset(DECK, 0, DECK))) {
            level.setBlock(at, deckBlock(at.getX() - middle.getX(), at.getZ() - middle.getZ()), Block.UPDATE_CLIENTS);
        }
        ServerSubLevel ship = assemble(level, middle, name);
        RigidBodyHandle.of(ship).teleport(new Vector3d(ship.logicalPose().position()), turn);
    }

    /**
     * A square ring about the Z axis, five deep, with a kerb inside each edge so nothing slides off along the axis; spun about that axis.
     * The pig starts at rest three blocks out, where the spin only pushes it: it drifts out to the rim and is taken there.
     */
    private static void ring(ServerLevel level, BlockPos middle) {
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-RING, -RING, -2), middle.offset(RING, RING, 2))) {
            int out = Math.max(Math.abs(at.getX() - middle.getX()), Math.abs(at.getY() - middle.getY()));
            if (out == RING || out == RING - 1 && Math.abs(at.getZ() - middle.getZ()) == 2) {
                level.setBlock(at, Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        ServerSubLevel ship = assemble(level, middle.offset(RING, 0, 0), "ring");
        RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0.0, 0.0, RING_SPIN));
        com.voidreclaimer.ship.motion.ShipG.reset(ship);
        var pig = EntityType.PIG.create(level);
        pig.moveTo(middle.getX() + 3.5, middle.getY() + 0.05, middle.getZ() + 0.5, 0f, 0f);
        pig.addTag(TAG);
        level.addFreshEntity(pig);
    }

    /** The ships the scene built. */
    public static List<ServerSubLevel> ships(ServerLevel level) {
        return SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                .filter(ship -> ship instanceof ServerSubLevel && !ship.isRemoved() && ship.getName() != null && ship.getName().startsWith(PREFIX))
                .map(ship -> (ServerSubLevel) ship).toList();
    }
}
