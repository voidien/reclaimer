package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.SchematicInstances;
import com.simibubi.create.content.schematics.SchematicItem;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blueprint.BlueprintPrinterBlockEntity;
import com.voidreclaimer.blueprint.ShipBlueprints;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.nanite.GhostPrint;
import com.voidreclaimer.nanite.SchematicPrint;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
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

    /** Whether the last system line the player was sent is the Swarm's "needs" line, naming {@code item}. */
    private static boolean lastWants(List<net.minecraft.network.protocol.Packet<?>> said, net.minecraft.world.item.Item item) {
        return !said.isEmpty() && said.get(said.size() - 1) instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket packet
                && packet.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents line
                && line.getKey().equals("message.void_reclaimer.nanite.print_wants")
                && line.getArgs()[0] instanceof net.minecraft.network.chat.Component name && name.equals(new ItemStack(item).getHoverName());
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
        TestAreas.inEntityTickingArea(helper, space, pos, 12, () -> {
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
                    var said = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
                    helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.NOTHING, "with nothing to print with it did not stop at the blueprint");
                    helper.assertTrue(lastWants(said, Items.IRON_BLOCK), "with nothing to print with it did not name the block it needs: " + said);
                    helper.assertTrue(printed(space, anchor).isEmpty(), "it printed from nothing: " + printed(space, anchor));

                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.IRON_BLOCK, 1));
                    player.getInventory().setItem(10, new ItemStack(Items.IRON_BLOCK, 30));
                    player.getInventory().setItem(11, com.voidreclaimer.gametest.control.BlockNameGameTests.named(Items.CHEST, "Strongbox")); // a named item names the block it prints (n1205c-names-print-named-item)
                    int perUse = Config.PRINT_CELLS.get();
                    helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.PRINTED, "the blueprint in reach was not printed");
                    List<BlockPos> first = printed(space, anchor);
                    helper.assertTrue(first.size() == perUse, "one use printed " + first.size() + " cells, not " + perUse);
                    int counted = com.voidreclaimer.replicator.Replicator.data(player).blocksPlaced();
                    helper.assertTrue(counted == perUse, perUse + " blocks printed counted as " + counted + " placed");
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
                    helper.assertTrue(space.getBlockEntity(chestAt) instanceof ChestBlockEntity chest && chest.getCustomName() != null
                            && "Strongbox".equals(chest.getCustomName().getString()), "the chest printed from a named one is not named Strongbox");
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

    /**
     * The box a deployed schematic fills, read from its components alone ({@code SchematicPrint.box}, which the client has with no file), is
     * where Create places its blocks, for a 4 x 3 x 2 schematic turned and mirrored every way; and the Swarm's click goes to it
     * ({@code SchematicPrint.inReach}) from beside it, in the pack or the offhand, but not from out of reach or once it is not deployed.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDeployedSchematicsBoxIsReadFromItsComponents(GameTestHelper helper) {
        BlockPos pos = new BlockPos(545_000, 230, 3_000);
        BlockPos anchor = pos.offset(8, 0, -2);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 12, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, anchor.getX() - 2.5, anchor.getY(), anchor.getZ() + 1.0);
            String owner = player.getGameProfile().getName();
            Path path = ShipBlueprints.folder(owner).resolve("boxed_545000.nbt");
            try {
                saveL(space, pos, path);
                ItemStack schematic = SchematicItem.create(space, path.getFileName().toString(), owner);
                schematic.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
                schematic.set(AllDataComponents.SCHEMATIC_ANCHOR, anchor);
                for (Rotation rotation : Rotation.values()) {
                    for (Mirror mirror : Mirror.values()) {
                        schematic.set(AllDataComponents.SCHEMATIC_ROTATION, rotation);
                        schematic.set(AllDataComponents.SCHEMATIC_MIRROR, mirror);
                        SchematicInstances.clearHash(schematic);
                        SchematicLevel plan = SchematicInstances.get(space, schematic);
                        helper.assertTrue(plan != null, "Create could not read the schematic");
                        BoundingBox placed = plan.getBounds().moved(anchor.getX(), anchor.getY(), anchor.getZ());
                        BoundingBox read = SchematicPrint.box(schematic);
                        helper.assertTrue(placed.equals(read), rotation + " and " + mirror + ": the box read was " + read + ", Create placed " + placed);
                    }
                }

                schematic.set(AllDataComponents.SCHEMATIC_ROTATION, Rotation.NONE);
                schematic.set(AllDataComponents.SCHEMATIC_MIRROR, Mirror.NONE);
                player.getInventory().clearContent();
                player.getInventory().setItem(9, schematic);
                helper.assertTrue(SchematicPrint.inReach(player), "a click beside the schematic in the pack did not go to it");
                double reach = Config.PRINT_REACH.get();
                player.teleportTo(anchor.getX() - reach - 6.0, anchor.getY(), anchor.getZ() + 1.0);
                helper.assertFalse(SchematicPrint.inReach(player), "a click " + (reach + 6.0) + " blocks off went to the schematic");
                player.teleportTo(anchor.getX() - 2.5, anchor.getY(), anchor.getZ() + 1.0);
                player.getInventory().setItem(9, ItemStack.EMPTY);
                player.setItemInHand(InteractionHand.OFF_HAND, schematic);
                helper.assertTrue(SchematicPrint.inReach(player), "a click beside the schematic in the offhand did not go to it");
                schematic.set(AllDataComponents.SCHEMATIC_DEPLOYED, false);
                helper.assertFalse(SchematicPrint.inReach(player), "a click went to a schematic not deployed");
                helper.succeed();
            } catch (IOException e) {
                throw new IllegalStateException(e);
            } finally {
                BlockPos.betweenClosed(pos, pos.offset(3, 2, 1)).forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
                try {
                    Files.deleteIfExists(path);
                } catch (IOException e) {
                    VoidReclaimer.LOGGER.warn("Couldn't delete the test schematic {}", path, e);
                }
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * A schematic deployed in a ship's plot is not printed (printing onto a ship comes later, the owner's answers): from beside it there,
     * the Swarm's click does not go to it ({@code SchematicPrint.inReach}) and a use finds no ghost ({@code SchematicPrint.use}), with
     * iron to pay for it carried, though the same schematic deployed in open space beside the body is in reach. Known issue L113 said no
     * test put a schematic in a plot.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aSchematicDeployedInAShipsPlotIsNotPrinted(GameTestHelper helper) {
        BlockPos pos = new BlockPos(545_000, 230, 9_000);
        BlockPos open = pos.offset(8, 0, -2);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 12, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos.offset(0, 0, 12), 1, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(10, () -> {
                BlockPos inPlot = BlockPos.containing(deck.local(0.0, 1.0, 0.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, open.getX() - 2.5, open.getY(), open.getZ() + 1.0);
                String owner = player.getGameProfile().getName();
                Path path = ShipBlueprints.folder(owner).resolve("plotted_545000.nbt");
                try {
                    saveL(space, pos, path);
                    ItemStack schematic = deployedAt(space, path.getFileName().toString(), owner, open);
                    player.getInventory().clearContent();
                    player.getInventory().setItem(9, schematic);
                    player.getInventory().setItem(10, new ItemStack(Items.IRON_BLOCK, 7));
                    helper.assertTrue(SchematicPrint.inReach(player), "the schematic deployed in open space beside the body was not in reach");

                    // The same schematic deployed in the deck's plot, just above the deck. A body sent beside it there stands beside the
                    // deck in the world instead (Sable puts an entity teleported into a plot at that place's world spot), so it is out of
                    // reach as the game has it.
                    helper.assertTrue(Ships.inPlots(space, inPlot), inPlot + ", above the deck in its plot, is not in a plot");
                    schematic.set(AllDataComponents.SCHEMATIC_ANCHOR, inPlot);
                    SchematicInstances.clearHash(schematic); // as Create does when a schematic is moved
                    player.teleportTo(inPlot.getX() - 2.5, inPlot.getY(), inPlot.getZ() + 1.0);
                    String where = "the body at " + player.position() + ", the schematic at " + inPlot;
                    helper.assertFalse(SchematicPrint.inReach(player), "a click beside the deck went to a schematic deployed in its plot: " + where);
                    GhostPrint.Result used = SchematicPrint.use(player);
                    helper.assertTrue(used == GhostPrint.Result.NO_GHOST, "a use beside the deck gave " + used + ", not NO_GHOST: " + where);
                    // Its eyes set beside the schematic in the plot itself, as nothing in the game sets them, only the plot check is left
                    // to refuse it.
                    Vec3 back = player.position();
                    player.setPosRaw(inPlot.getX() - 2.5, inPlot.getY(), inPlot.getZ() + 1.0);
                    where = "the body at " + player.position() + ", the schematic at " + inPlot;
                    boolean reached = SchematicPrint.inReach(player);
                    GhostPrint.Result usedThere = SchematicPrint.use(player);
                    int iron = count(player, Items.IRON_BLOCK);
                    player.setPosRaw(back.x, back.y, back.z);
                    helper.assertFalse(reached, "a click beside a schematic deployed in a ship's plot went to it: " + where);
                    helper.assertTrue(usedThere == GhostPrint.Result.NO_GHOST, "a use beside a schematic deployed in a ship's plot gave " + usedThere
                            + ", not NO_GHOST; " + iron + " of 7 iron left: " + where);
                    helper.succeed();
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                } finally {
                    deck.remove(space);
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException e) {
                        VoidReclaimer.LOGGER.warn("Couldn't delete the test schematic {}", path, e);
                    }
                    TestPlayers.remove(player);
                }
            });
        });
    }

    /**
     * Saves to {@code path} a 4 x 3 x 2 schematic of an L of 7 iron blocks that reaches each side of its box (so a turn or a mirror read
     * wrongly moves the box), built at {@code pos} and cleared again.
     */
    public static void saveL(ServerLevel space, BlockPos pos, Path path) throws IOException {
        List<BlockPos> blocks = List.of(pos, pos.offset(1, 0, 0), pos.offset(2, 0, 0), pos.offset(3, 0, 0), pos.offset(3, 1, 0),
                pos.offset(3, 2, 0), pos.offset(0, 0, 1));
        blocks.forEach(at -> space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 3));
        StructureTemplate template = new StructureTemplate();
        template.fillFromWorld(space, pos, new Vec3i(4, 3, 2), false, Blocks.AIR);
        Files.createDirectories(path.getParent());
        NbtIo.writeCompressed(template.save(new CompoundTag()), path);
        blocks.forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
    }

    /** A deployed schematic made from the file {@code name} in {@code owner}'s folder, anchored at {@code anchor}. */
    public static ItemStack deployedAt(ServerLevel space, String name, String owner, BlockPos anchor) {
        ItemStack schematic = SchematicItem.create(space, name, owner);
        schematic.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
        schematic.set(AllDataComponents.SCHEMATIC_ANCHOR, anchor);
        SchematicInstances.clearHash(schematic); // as Create does when a schematic is deployed or moved
        return schematic;
    }

    /** The blocks that are not air in the 4 x 3 x 2 box at {@code anchor}. */
    public static int filled(ServerLevel space, BlockPos anchor) {
        int out = 0;
        for (BlockPos at : BlockPos.betweenClosed(anchor, anchor.offset(3, 2, 1))) {
            if (!space.getBlockState(at).isAir()) {
                out++;
            }
        }
        return out;
    }

    /**
     * With several deployed schematics carried, the Swarm prints the one in reach, not the first carried: one deployed out of reach, one
     * whose file is gone (in the offhand, which comes first) and one already finished each give way to the next in reach.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theSchematicInReachIsPrintedNotTheFirstCarried(GameTestHelper helper) {
        BlockPos pos = new BlockPos(546_000, 230, 3_000);
        BlockPos near = pos.offset(8, 0, -2);
        BlockPos next = pos.offset(8, 0, 2);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 12, () -> {
            // Beside both boxes, out of their columns, so no cell is over the body.
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, near.getX() - 2.5, near.getY(), near.getZ() + 1.0);
            String owner = player.getGameProfile().getName();
            Path path = ShipBlueprints.folder(owner).resolve("reach_546000.nbt");
            String name = path.getFileName().toString();
            try {
                saveL(space, pos, path);
                double reach = Config.PRINT_REACH.get();
                BlockPos far = near.offset(0, 0, (int) Math.ceil(reach) + 10);
                player.getInventory().clearContent();
                player.getInventory().setItem(9, deployedAt(space, name, owner, far));
                player.getInventory().setItem(10, deployedAt(space, name, owner, near));
                player.getInventory().setItem(12, new ItemStack(Items.IRON_BLOCK, 20));

                helper.assertTrue(SchematicPrint.inReach(player), "a click went nowhere: the schematic out of reach, carried first, hid the one in reach");
                int perUse = Config.PRINT_CELLS.get();
                helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.PRINTED, "the schematic in reach was not printed");
                helper.assertTrue(filled(space, near) == perUse, "it printed " + filled(space, near) + " cells in reach, not " + perUse);

                ItemStack gone = deployedAt(space, name, owner, near.above(4));
                gone.set(AllDataComponents.SCHEMATIC_FILE, "gone_546000.nbt");
                SchematicInstances.clearHash(gone);
                player.setItemInHand(InteractionHand.OFF_HAND, gone);
                helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.PRINTED, "a schematic whose file is gone, in the offhand, hid the one in reach");
                helper.assertTrue(filled(space, near) == Math.min(7, 2 * perUse), "two uses printed " + filled(space, near) + " cells in all");

                for (int i = 0; i < 20 && filled(space, near) < 7; i++) {
                    GhostPrint.use(player);
                }
                helper.assertTrue(filled(space, near) == 7, "it printed " + filled(space, near) + " of 7 cells");
                player.getInventory().setItem(11, deployedAt(space, name, owner, next));
                helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.PRINTED, "a finished schematic hid the next one in reach");
                helper.assertTrue(filled(space, next) == perUse, "it printed " + filled(space, next) + " cells in the next one, not " + perUse);
                helper.succeed();
            } catch (IOException e) {
                throw new IllegalStateException(e);
            } finally {
                BlockPos.betweenClosed(pos, pos.offset(11, 2, 3)).forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
                BlockPos.betweenClosed(near, near.offset(3, 2, 1)).forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
                try {
                    Files.deleteIfExists(path);
                } catch (IOException e) {
                    VoidReclaimer.LOGGER.warn("Couldn't delete the test schematic {}", path, e);
                }
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * Create logs a warning with a stack trace for every schematic read that fails and keeps no failure, so the Swarm and the Blueprint
     * Printer read a plan through {@code SchematicPrint.plan}: a file that is gone is not asked for, and one Create could not read is not
     * asked for again until it changes. Create writes a hash onto a stack as soon as it is asked for its plan
     * ({@code SchematicInstances.getHash}), so a stack with no hash after a read was never handed to it. A use of the Swarm beside a
     * schematic whose file is gone, and a printer holding one, ask Create nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aFileGoneOrBrokenIsNotAskedForAgain(GameTestHelper helper) {
        BlockPos pos = new BlockPos(548_000, 230, 3_000);
        BlockPos anchor = pos.offset(8, 0, -2);
        BlockPos at = anchor.offset(-2, 0, 2);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 12, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, anchor.getX() - 2.5, anchor.getY(), anchor.getZ() + 1.0);
            String owner = player.getGameProfile().getName();
            Path path = ShipBlueprints.folder(owner).resolve("gone_548000.nbt");
            String name = path.getFileName().toString();
            Runnable tidy = () -> {
                if (space.getBlockEntity(at) instanceof BlueprintPrinterBlockEntity printer) {
                    printer.clearContent();
                }
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                try {
                    Files.deleteIfExists(path);
                } catch (IOException e) {
                    VoidReclaimer.LOGGER.warn("Couldn't delete the test schematic {}", path, e);
                }
                TestPlayers.remove(player);
            };
            BlueprintPrinterBlockEntity printer;
            try {
                saveL(space, pos, path); // Create reads the file's size as it makes the stack
                ItemStack schematic = deployedAt(space, name, owner, anchor);
                ItemStack forPrinter = deployedAt(space, name, owner, anchor.above(4));
                for (ItemStack stack : List.of(schematic, forPrinter)) {
                    // Create keeps a plan it read by the stack's components for minutes, so a run before this one must not hand it one.
                    stack.set(DataComponents.CUSTOM_NAME, Component.literal("run " + System.nanoTime()));
                    SchematicInstances.clearHash(stack);
                }
                Files.delete(path);
                helper.assertTrue(SchematicPrint.plan(space, schematic) == null, "a schematic whose file is gone was read");
                helper.assertFalse(schematic.has(AllDataComponents.SCHEMATIC_HASH), "Create was asked for a file that is gone");

                player.getInventory().clearContent();
                player.getInventory().setItem(9, schematic);
                player.getInventory().setItem(12, new ItemStack(Items.IRON_BLOCK, 20));
                helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.NO_GHOST, "the Swarm printed a schematic whose file is gone");
                helper.assertFalse(player.getInventory().getItem(9).has(AllDataComponents.SCHEMATIC_HASH),
                        "a use of the Swarm asked Create for a file that is gone");

                Files.write(path, "not a schematic".getBytes(StandardCharsets.UTF_8));
                helper.assertTrue(SchematicPrint.plan(space, schematic) == null, "a broken file was read");
                helper.assertTrue(schematic.has(AllDataComponents.SCHEMATIC_HASH), "Create was not asked for a file that is there");
                SchematicInstances.clearHash(schematic);
                helper.assertTrue(SchematicPrint.plan(space, schematic) == null, "a broken file was read the second time");
                helper.assertFalse(schematic.has(AllDataComponents.SCHEMATIC_HASH), "Create was asked again for a file it could not read, unchanged");

                saveL(space, pos, path); // mended
                helper.assertTrue(SchematicPrint.plan(space, schematic) != null, "the mended file was not read");

                Files.delete(path);
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(at, ModBlocks.BLUEPRINT_PRINTER.get().defaultBlockState(), 3);
                printer = (BlueprintPrinterBlockEntity) space.getBlockEntity(at);
                helper.assertTrue(printer.insert(forPrinter) != null, "the printer did not take the schematic");
            } catch (IOException e) {
                tidy.run();
                throw new IllegalStateException(e);
            } catch (RuntimeException e) {
                tidy.run();
                throw e;
            }
            helper.runAfterDelay(12, () -> { // three of the printer's intervals
                try {
                    helper.assertTrue(printer.status() == BlueprintPrinterBlockEntity.Status.NO_FILE,
                            "holding a schematic whose file is gone the printer reads " + printer.status());
                    helper.assertFalse(printer.schematic().has(AllDataComponents.SCHEMATIC_HASH), "the printer asked Create for a file that is gone");
                    helper.succeed();
                } finally {
                    tidy.run();
                }
            });
        });
    }
}
