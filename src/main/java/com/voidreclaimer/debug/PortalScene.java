package com.voidreclaimer.debug;

import com.voidreclaimer.earth.AtmosphericPortals;
import com.voidreclaimer.earth.ShipPortalTravel;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlock;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * The test scenes {@code portal} and {@code portal_loose}, for a ship crossing the Atmospheric Portal with someone standing on it (known
 * issue L227): a lit portal {@link #WIDTH} by {@link #HEIGHT} facing north, and {@link #GAP} blocks north of it a small ship (a 3 by 3
 * stone deck, a Helm and a chest of seven diamonds on it) that waits {@link #START_TICKS} ticks and then drifts south into it at
 * {@link #SPEED} blocks a second. The player is put
 * standing on the deck's stern corner, facing the portal (a body that flies, such as a Drone, or that nothing holds there, is left
 * behind as the deck drifts on: {@code debug hold @s} holds a legged one). In {@code portal_loose} the far side does not assemble the ship
 * ({@link ShipPortalTravel#UNASSEMBLED_FOR_TESTS}), so its blocks lie loose beyond Earth's gate and its crew is taken to them. Building
 * again takes the old scene ships away here; blocks a loose crossing left on Earth stay, and a second loose crossing into them is turned
 * back as blocked (clear them with {@code fill} there).
 */
public final class PortalScene {
    public static final String PREFIX = "Portal ";
    /** The ship's name in {@code portal}: it crosses whole. */
    public static final String WHOLE_NAME = PREFIX + "ship";
    /** The ship's name in {@code portal_loose}: the far side does not assemble it. */
    public static final String LOOSE_NAME = PREFIX + "loose ship";
    /** The portal's opening, in blocks. */
    public static final int WIDTH = 12, HEIGHT = 6;
    /** How far north of the portal's plane the deck's middle starts, in blocks: about {@code GAP / SPEED} seconds before it reaches it. */
    public static final int GAP = 12;
    /** How fast the ship drifts at the portal, in blocks a second: slow enough to look round on the way. */
    public static final double SPEED = 1.0;
    /**
     * How long the ship waits at its start before it drifts, in ticks: time to be held to its deck ({@code debug hold @s}). A ship that
     * drifted at once slid out from under a body not yet held, which then fell past it once the hold began.
     */
    public static final int START_TICKS = 100;
    /** Diamonds in the chest, to see that what its blocks hold comes along. */
    public static final int DIAMONDS = 7;

    private PortalScene() {}

    /** Builds the scene with the portal's lower west inside corner at {@code origin}; returns where to stand: on the deck. */
    public static TestScenes.View build(ServerLevel level, BlockPos origin, boolean loose) {
        remove(level);
        String name = loose ? LOOSE_NAME : WHOLE_NAME;
        if (loose) {
            ShipPortalTravel.UNASSEMBLED_FOR_TESTS.add(name);
        } else {
            ShipPortalTravel.UNASSEMBLED_FOR_TESTS.remove(name);
        }
        BlockPos middle = deckMiddle(origin);
        litWithShip(level, origin, name, PortalScene.class);
        // The deck's north-east corner, its stern, is free beside the chest: standing behind the ship's middle, the player is still aboard
        // when the ship crosses. One standing ahead of it reaches the pane first and goes through alone (known issue crew-ahead-crosses-alone).
        // Yaw 0 looks south, at the portal.
        return new TestScenes.View(Vec3.atBottomCenterOf(middle.offset(1, 1, -1)), 0f, 10f);
    }

    /**
     * The lit portal with {@code origin} its lower west inside corner and the scene's ship at its start, named {@code name}, set to drift
     * south into the portal at {@link #SPEED} {@link #START_TICKS} ticks after this ({@code key} the waiting drift's key, one per scene);
     * returns the ship. Shared with {@link PortalFlyerScene}.
     */
    static ServerSubLevel litWithShip(ServerLevel level, BlockPos origin, String name, Object key) {
        // A rock or an old pane in the way would block the ship or the light: the whole run from the deck through the portal is cleared first.
        for (BlockPos at : BlockPos.betweenClosed(origin.offset(-2, -2, -GAP - 3), origin.offset(WIDTH + 1, HEIGHT + 1, 3))) {
            if (!level.getBlockState(at).isAir()) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        frame(level, origin);
        if (!AtmosphericPortals.tryLight(level, origin.below())) {
            throw new IllegalStateException("the portal scene's frame did not light at " + origin.below().toShortString());
        }
        BlockPos middle = deckMiddle(origin);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                level.setBlock(middle.offset(x, 0, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        level.setBlock(middle.above(), ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.SOUTH), Block.UPDATE_CLIENTS);
        level.setBlock(middle.above().north(), Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(middle.above().north()) instanceof Container chest) {
            chest.setItem(0, new ItemStack(Items.DIAMOND, DIAMONDS));
        }
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(middle, level, 64, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, middle, gathered.blocks(), gathered.boundingBox());
        if (ship == null) {
            throw new IllegalStateException("the portal scene's ship did not assemble at " + middle.toShortString());
        }
        ship.setName(name);
        // The drift starts START_TICKS later; built again before then, the old ship is gone and this one's start is the one that waits.
        long builtAt = level.getGameTime();
        SceneArrival.whenLoaded(key, () -> level.getGameTime() - builtAt >= START_TICKS, () -> {
            if (!ship.isRemoved()) {
                RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new Vector3d(0, 0, SPEED), new Vector3d());
            }
        }, () -> { });
        return ship;
    }

    /** Where the deck's middle block starts: in line with the portal's middle, {@link #GAP} blocks north of its plane. */
    public static BlockPos deckMiddle(BlockPos origin) {
        return origin.offset(WIDTH / 2, 1, -GAP);
    }

    /** The frame round an opening {@link #WIDTH} by {@link #HEIGHT} in the plane {@code z = origin.z}, its corners left out. */
    private static void frame(ServerLevel level, BlockPos origin) {
        for (int across = -1; across <= WIDTH; across++) {
            for (int up = -1; up <= HEIGHT; up++) {
                boolean interior = across >= 0 && across < WIDTH && up >= 0 && up < HEIGHT;
                boolean corner = (across == -1 || across == WIDTH) && (up == -1 || up == HEIGHT);
                if (!interior && !corner) {
                    level.setBlock(origin.east(across).above(up), ModBlocks.PORTAL_FRAME.get().defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
    }

    /** Takes the scene's old ships away (in deep space; one that crossed whole is on Earth and stays). */
    static void remove(ServerLevel level) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        for (ServerSubLevel ship : ships(level)) {
            container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
    }

    /** The ships the scene built that are still in {@code level}. */
    public static List<ServerSubLevel> ships(ServerLevel level) {
        return SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                .filter(ship -> ship instanceof ServerSubLevel && !ship.isRemoved() && ship.getName() != null && ship.getName().startsWith(PREFIX))
                .map(ship -> (ServerSubLevel) ship).toList();
    }
}
