package com.voidreclaimer.debug;

import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.compat.cc.CCCompat;
import com.voidreclaimer.compat.cc.Mk2SceneComputer;
import com.voidreclaimer.registry.ModItems;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The test scene {@code mk2} (the owner's yes of 2026-12-16): the HUD Link Mk II and the {@code display} API in one look. A 5 x 5 iron
 * deck, a sea lantern in its middle, assembled as a ship ({@code Mk II deck}), with a CC Computer on the lantern running
 * {@link Mk2SceneComputer}'s sample program: a box round the deck in the vessel's frame, two waypoints with a pin and a label each in the
 * world's frame, and a panel with two lines and a gauge on the HUD. The player's core is given a Mk II first (a Mk I there goes into the
 * inventory, as {@code body hudlink fit} does), and the computer counts as the player's. You float south of the deck, looking north at it
 * and at both waypoints. Building again replaces the deck and its computer; the computer keeps one id, so its waypoints are moved, not
 * doubled. Without CC: the deck and the Mk II, no computer.
 */
public final class Mk2Scene {
    public static final String PREFIX = "Mk II ";
    public static final String DECK_NAME = PREFIX + "deck";
    /** The deck's half size: 5 x 5 blocks. */
    public static final int HALF = 2;
    /** The two waypoints, as offsets from the deck's middle: up and north of it, west and east. */
    public static final BlockPos WEST_SPOT = new BlockPos(-6, 3, -10);
    public static final BlockPos EAST_SPOT = new BlockPos(6, 3, -10);
    public static final String WEST_NAME = "Demo West";
    public static final String EAST_NAME = "Demo East";

    /** What was built, where to look from, and what to tell the player. */
    public record Built(TestScenes.View view, List<String> lines) {}

    private Mk2Scene() {}

    /** Builds the scene with its deck's middle at {@code origin}; {@code player} gets the Mk II and the computer (null in a test: neither). */
    public static Built build(ServerLevel level, BlockPos origin, @Nullable ServerPlayer player) {
        remove(level, origin);
        List<String> lines = new ArrayList<>();
        if (player != null) {
            lines.add(fitMk2(player));
        }
        for (BlockPos at : BlockPos.betweenClosed(origin.offset(-HALF, 0, -HALF), origin.offset(HALF, 0, HALF))) {
            level.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlock(origin, Blocks.SEA_LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(origin, level, 64, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, origin, gathered.blocks(), gathered.boundingBox());
        if (ship == null) {
            lines.add("Could not assemble " + DECK_NAME + ".");
        } else {
            ship.setName(DECK_NAME);
            if (player == null) {
                lines.add("No player: no computer.");
            } else if (!CCCompat.isLoaded()) {
                lines.add("CC: Tweaked is not loaded: no computer, so nothing is drawn.");
            } else {
                lines.add(placeComputer(level, ship, origin, player));
            }
        }
        lines.add("The computer's program: mk2demo (edit mk2demo on it; Ctrl+T stops it, reboot runs it again).");
        return new Built(new TestScenes.View(Vec3.atBottomCenterOf(origin).add(0, 3, 9), 180f, 15f), lines);
    }

    /** Fits a Mk II in the player's core unless one is there; what came of it. */
    private static String fitMk2(ServerPlayer player) {
        if (HudLinks.drawsAr(player)) {
            return "Your core already carries a HUD Link Mk II.";
        }
        HudLinks.Fit fit = HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK_MK2.get()));
        return fit == HudLinks.Fit.OK
                ? "Fitted a HUD Link Mk II in your core (body hudlink @s remove takes it off)."
                : "No HUD Link Mk II fitted (" + fit + "): the computer draws nothing in the world. Try body preset @s mech, then the scene again.";
    }

    /** Sets the computer on the deck's lantern, aboard, with the program's places written in; what came of it. */
    private static String placeComputer(ServerLevel level, ServerSubLevel ship, BlockPos origin, ServerPlayer player) {
        // Where the lantern went in the ship's own blocks: right after assembly the ship's pose maps the deck's old middle onto it.
        BlockPos lantern = BlockPos.containing(ship.logicalPose().transformPositionInverse(Vec3.atCenterOf(origin)));
        if (!level.getBlockState(lantern).is(Blocks.SEA_LANTERN)) {
            return "The deck's lantern was not found aboard: no computer.";
        }
        String program = Mk2SceneComputer.program(Vec3.atCenterOf(lantern),
                new Mk2SceneComputer.Spot(WEST_NAME, Vec3.atCenterOf(origin.offset(WEST_SPOT)), "cyan"),
                new Mk2SceneComputer.Spot(EAST_NAME, Vec3.atCenterOf(origin.offset(EAST_SPOT)), "orange"));
        return Mk2SceneComputer.place(level, lantern.above(), player.getUUID(), program)
                ? "A computer on the deck runs mk2demo: a box round the deck, waypoints " + WEST_NAME + " and " + EAST_NAME + ", and a panel on your HUD."
                : "CC's Computer could not be set: no computer.";
    }

    /** Takes the scene's ships away, and any block left where the deck is built. */
    public static void remove(ServerLevel level, BlockPos origin) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        for (ServerSubLevel ship : ships(level)) {
            container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
        for (BlockPos at : BlockPos.betweenClosed(origin.offset(-HALF - 1, -1, -HALF - 1), origin.offset(HALF + 1, 2, HALF + 1))) {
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
