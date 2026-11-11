package com.voidreclaimer.debug;

import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.space.OrbitMath;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The test scene {@code orbit} (the owner's ask of 2026-11-08): a test black hole ({@link DebugAttractor}, edge radius 8) at the
 * scene's centre, and three 5 x 5 iron decks with a Helm each, on circular orbits 30, 60 and 120 blocks out, a third of the way round
 * from each other. Laps of about 12, 35 and 99 seconds. Fly far enough away that they unload, come back, and they go on where they
 * were (`ship/motion/ShipResume`); sit at a Helm to ride one. Building again takes away the loaded decks and starts over.
 */
public final class OrbitScene {
    public static final double EDGE = 8;
    public static final int[] RADII = {30, 60, 120};
    public static final String PREFIX = "Orbit Test ";
    private static final int DECK_HALF = 2;
    /** Clear of the decks, the Helms and a rider, above and below the orbits' plane. */
    private static final int CLEAR_HALF_HEIGHT = 4;
    private static final int DECK_BLOCKS = 64;

    private OrbitScene() {}

    /** A deck's start: {@code radius} out at {@code angle} round the centre, and the circular orbit's speed there, turning anticlockwise from above. */
    public record Start(String name, BlockPos at, Vec3 velocity) {}

    /** The three decks' starts round {@code centre}. */
    public static List<Start> starts(BlockPos centre) {
        double gm = OrbitMath.strength(EDGE);
        List<Start> starts = new ArrayList<>();
        for (int i = 0; i < RADII.length; i++) {
            double angle = i * 2 * Math.PI / RADII.length;
            int radius = RADII[i];
            BlockPos at = centre.offset((int) Math.round(radius * Math.cos(angle)), 0, (int) Math.round(radius * Math.sin(angle)));
            // From the block it actually starts at, so the speed fits that distance.
            Vec3 out = Vec3.atCenterOf(at).subtract(Vec3.atCenterOf(centre));
            double speed = OrbitMath.circularSpeed(gm, out.length());
            Vec3 along = new Vec3(-out.z, 0, out.x).normalize().scale(speed);
            starts.add(new Start(PREFIX + radius, at, along));
        }
        return starts;
    }

    /** Builds the scene round {@code centre}; returns where to look from: above, so every deck stays near enough to stay loaded. */
    public static TestScenes.View build(ServerLevel level, BlockPos centre) {
        removeAll(level);
        int reach = RADII[RADII.length - 1] + DECK_HALF + 4;
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-reach, -CLEAR_HALF_HEIGHT, -reach), centre.offset(reach, CLEAR_HALF_HEIGHT, reach))) {
            if (!level.getBlockState(p).isAir()) {
                level.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        DebugAttractor.set(level, new DebugAttractor.Attractor(Vec3.atCenterOf(centre), EDGE));
        for (Start start : starts(centre)) {
            ServerSubLevel deck = deck(level, start.at());
            if (deck != null) {
                deck.setName(start.name());
                DebugAttractor.launch(deck, start.velocity());
            }
        }
        // 90 up and 40 back: no deck is more than 160 blocks from here across the ground, inside a simulation distance of 12 chunks.
        return new TestScenes.View(Vec3.atCenterOf(centre).add(0, 90, -40), 0f, 66f);
    }

    private static ServerSubLevel deck(ServerLevel level, BlockPos middle) {
        for (int a = -DECK_HALF; a <= DECK_HALF; a++) {
            for (int b = -DECK_HALF; b <= DECK_HALF; b++) {
                level.setBlock(middle.offset(a, 0, b), Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        level.setBlock(middle.above(), ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(middle, level, DECK_BLOCKS, null);
        return SubLevelAssemblyHelper.assembleBlocks(level, middle, gathered.blocks(), gathered.boundingBox());
    }

    /** Takes away every loaded deck of the scene; one unloaded stays where it was. */
    public static void removeAll(ServerLevel level) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        for (var ship : List.copyOf(container.getAllSubLevels())) {
            if (!ship.isRemoved() && ship.getName() != null && ship.getName().startsWith(PREFIX)) {
                container.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            }
        }
    }
}
