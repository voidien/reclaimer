package com.voidreclaimer.gametest;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.SchematicInstances;
import com.simibubi.create.content.schematics.SchematicItem;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blueprint.ShipBlueprints;
import com.voidreclaimer.nanite.GhostPrint;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * The Nanite Swarm printing a deployed schematic ({@code nanite/SchematicPrint}): a blueprint of a 5 x 5 iron deck with a chest on it, saved
 * from a ship, deployed in open space and printed from what the body carries.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SchematicPrintGameTests {
    private SchematicPrintGameTests() {}

    /** The blocks of the deployed blueprint's 5 x 2 x 5 box that are not air. */
    private static List<BlockPos> printed(ServerLevel level, BlockPos anchor) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(anchor, anchor.offset(4, 1, 4))) {
            if (!level.getBlockState(at).isAir()) {
                out.add(at.immutable());
            }
        }
        return out;
    }

    private static int count(ServerPlayer player, net.minecraft.world.item.Item item) {
        int out = player.getOffhandItem().is(item) ? player.getOffhandItem().getCount() : 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(item)) {
                out += stack.getCount();
            }
        }
        return out;
    }

    /**
     * Out of reach the Swarm does what it usually does; in reach with nothing to print with it prints nothing; then it fills the lowest cells
     * first, from the offhand and then the pack, at {@code printCells} a use, until the deck and its chest stand where the blueprint was
     * deployed, the chest empty. A finished blueprint is no ghost.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theSwarmPrintsADeployedBlueprintFromTheBottomUp(GameTestHelper helper) {
        BlockPos pos = new BlockPos(542_000, 230, 3_000);
        BlockPos anchor = pos.offset(8, 0, -2);
        ServerLevel space = TestPlayers.deepSpace(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 12, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {
                level.setBlock(top, Blocks.CHEST.defaultBlockState(), 3);
                if (level.getBlockEntity(top) instanceof ChestBlockEntity chest) {
                    chest.setItem(0, new ItemStack(Items.DIAMOND));
                }
            });
            helper.runAfterDelay(10, () -> {
                // Beside the box, out of its columns, so no cell is over the body.
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, anchor.getX() - 2.5, anchor.getY(), anchor.getZ() + 2.5);
                String owner = player.getGameProfile().getName();
                Path path = null;
                try {
                    ShipBlueprints.Saved saved = ShipBlueprints.save(space, deck.ship(), owner, "printed deck");
                    helper.assertTrue(saved != null, "the deck saved nothing");
                    path = ShipBlueprints.folder(owner).resolve(saved.file());
                    ItemStack schematic = SchematicItem.create(space, saved.file(), owner);
                    schematic.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
                    schematic.set(AllDataComponents.SCHEMATIC_ANCHOR, anchor);
                    SchematicInstances.clearHash(schematic); // as Create does when a schematic is deployed or moved
                    player.getInventory().clearContent();
                    player.getInventory().setItem(9, schematic);

                    double reach = Config.PRINT_REACH.get();
                    player.teleportTo(anchor.getX() - reach - 6.0, anchor.getY(), anchor.getZ() + 2.5);
                    helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.NO_GHOST, "it reached a blueprint too far off");
                    player.teleportTo(anchor.getX() - 2.5, anchor.getY(), anchor.getZ() + 2.5);
                    helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.NOTHING, "with nothing to print with it did not stop at the blueprint");
                    helper.assertTrue(printed(space, anchor).isEmpty(), "it printed from nothing: " + printed(space, anchor));

                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.IRON_BLOCK, 1));
                    player.getInventory().setItem(10, new ItemStack(Items.IRON_BLOCK, 30));
                    player.getInventory().setItem(11, new ItemStack(Items.CHEST, 1));
                    int perUse = Config.PRINT_CELLS.get();
                    helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.PRINTED, "the blueprint in reach was not printed");
                    List<BlockPos> first = printed(space, anchor);
                    helper.assertTrue(first.size() == perUse, "one use printed " + first.size() + " cells, not " + perUse);
                    helper.assertTrue(first.stream().allMatch(at -> at.getY() == anchor.getY()), "it did not start at the bottom: " + first);
                    helper.assertTrue(player.getOffhandItem().isEmpty(), "the offhand went first");
                    helper.assertTrue(count(player, Items.IRON_BLOCK) == 31 - perUse, "it paid " + (31 - count(player, Items.IRON_BLOCK)) + " for " + perUse);

                    for (int i = 0; i < 40 && GhostPrint.use(player) == GhostPrint.Result.PRINTED; i++) {
                        // until it is done
                    }
                    BlockPos chestAt = anchor.offset(2, 1, 2);
                    helper.assertTrue(printed(space, anchor).size() == 26, "it printed " + printed(space, anchor).size() + " of 26 cells");
                    helper.assertTrue(space.getBlockState(anchor).is(Blocks.IRON_BLOCK), "no iron at the anchor");
                    helper.assertTrue(space.getBlockEntity(chestAt) instanceof ChestBlockEntity chest && chest.isEmpty(),
                            "no empty chest at " + chestAt + ": " + space.getBlockState(chestAt));
                    helper.assertTrue(count(player, Items.IRON_BLOCK) == 6 && count(player, Items.CHEST) == 0,
                            "it paid wrongly: " + count(player, Items.IRON_BLOCK) + " iron and " + count(player, Items.CHEST) + " chests left");
                    helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.NO_GHOST, "a finished blueprint still counted as a ghost");
                    helper.succeed();
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                } finally {
                    deck.remove(space);
                    try {
                        if (path != null) {
                            Files.deleteIfExists(path);
                        }
                    } catch (IOException e) {
                        VoidReclaimer.LOGGER.warn("Couldn't delete the test blueprint {}", path, e);
                    }
                    BlockPos.betweenClosed(anchor, anchor.offset(4, 1, 4)).forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
                    TestPlayers.remove(player);
                }
            });
        });
    }
}
