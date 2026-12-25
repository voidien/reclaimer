package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.SchematicInstances;
import com.simibubi.create.content.schematics.SchematicItem;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blueprint.BlueprintPrinterBlockEntity;
import com.voidreclaimer.blueprint.BlueprintPrinterBlockEntity.Status;
import com.voidreclaimer.blueprint.SchematicClicks;
import com.voidreclaimer.blueprint.ShipBlueprints;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.nanite.SchematicPrint;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * The Blueprint Printer ({@code blueprint/BlueprintPrinterBlockEntity}): a blueprint of a 5 x 5 iron deck with a chest on it, saved from a
 * ship, deployed in open space and printed from a chest beside the printer, on Forge Energy.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlueprintPrinterGameTests {
    private BlueprintPrinterGameTests() {}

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

    private static int count(ChestBlockEntity chest, net.minecraft.world.item.Item item) {
        int out = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            out += chest.getItem(slot).is(item) ? chest.getItem(slot).getCount() : 0;
        }
        return out;
    }

    /**
     * Out of range it prints nothing and says so, with no power too; in range with no power it waits; then it prints the deck one block an
     * interval, the bottom first, paying each from the chest beside it and {@code printerFePerBlock}. A block it can't pay for is skipped
     * and named, a cell a mod refuses ({@code BlueprintPrintEvent}) is left; with the iron topped up and the refusal gone it finishes, the
     * chest printed empty, and is done, and still says done once a block costs more than it holds. Moved to where no chunk is loaded, it
     * counts every cell there as left, so it reads far, not done, and loads nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = "blueprint_printer")
    public static void thePrinterPrintsABlueprintFromTheStorageBesideIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(543_000, 230, 3_000);
        BlockPos anchor = pos.offset(8, 0, -2);
        BlockPos at = anchor.offset(-2, 0, 2);
        BlockPos chestAt = anchor.offset(2, 1, 2);
        String owner = "vr_printer_test";
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 12, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(),
                    (level, top) -> level.setBlock(top, Blocks.CHEST.defaultBlockState(), 3));
            helper.runAfterDelay(10, () -> {
                ShipBlueprints.Saved saved;
                try {
                    saved = ShipBlueprints.save(space, deck.ship(), owner, "printer deck");
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                } finally {
                    deck.remove(space); // the blueprint is printed where nothing stands
                }
                helper.assertTrue(saved != null, "the deck saved nothing");
                Path path = ShipBlueprints.folder(owner).resolve(saved.file());
                ItemStack schematic = SchematicItem.create(space, saved.file(), owner);
                schematic.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
                schematic.set(AllDataComponents.SCHEMATIC_ANCHOR, anchor);
                SchematicInstances.clearHash(schematic);
                {
                    space.setBlock(at, ModBlocks.BLUEPRINT_PRINTER.get().defaultBlockState(), 3);
                    space.setBlock(at.below(), Blocks.CHEST.defaultBlockState(), 3);
                    BlueprintPrinterBlockEntity printer = (BlueprintPrinterBlockEntity) space.getBlockEntity(at);
                    ChestBlockEntity supply = (ChestBlockEntity) space.getBlockEntity(at.below());
                    supply.setItem(0, new ItemStack(Items.IRON_BLOCK, 20));
                    supply.setItem(1, com.voidreclaimer.gametest.control.BlockNameGameTests.named(Items.CHEST, "Strongbox")); // a named item names the block it prints (n1205c-names-print-named-item)
                    helper.assertTrue(printer.insert(new ItemStack(Items.PAPER)) == null, "it took what is no deployed schematic");
                    helper.assertTrue(printer.insert(schematic) != null && !printer.schematic().isEmpty(), "it did not take the deployed blueprint");
                    Runnable tidy = () -> {
                        TestEventListeners.REFUSED_PRINTS.remove(chestAt);
                        Config.PRINTER_RANGE.set(Config.PRINTER_RANGE.getDefault());
                        Config.PRINTER_FE_PER_BLOCK.set(Config.PRINTER_FE_PER_BLOCK.getDefault());
                        printer.clearContent();
                        supply.clearContent();
                        space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        space.setBlock(at.below(), Blocks.AIR.defaultBlockState(), 3);
                        BlockPos.betweenClosed(anchor, anchor.offset(4, 1, 4)).forEach(cell -> space.setBlock(cell, Blocks.AIR.defaultBlockState(), 3));
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException e) {
                            VoidReclaimer.LOGGER.warn("Couldn't delete the test blueprint {}", path, e);
                        }
                    };
                    int cost = Config.PRINTER_FE_PER_BLOCK.get();
                    int full = Config.PRINTER_FE_BUFFER.get();
                    Config.PRINTER_RANGE.set(1.0);
                    helper.runAfterDelay(12, () -> {
                        try {
                            // Power is looked at only once a cell is in reach: with none in reach it says so, power or none.
                            helper.assertTrue(printer.status() == Status.FAR, "with every cell out of range and no power it reads " + printer.status());
                            helper.assertTrue(printed(space, anchor).isEmpty(), "it printed out of range");
                            Config.PRINTER_RANGE.set(Config.PRINTER_RANGE.getDefault());
                        } catch (RuntimeException e) {
                            tidy.run();
                            throw e;
                        }
                        helper.runAfterDelay(52, () -> { // past the printer's 40 idle ticks, so it has looked again
                            try {
                                helper.assertTrue(printer.status() == Status.NO_POWER, "with cells in reach and no power it reads " + printer.status());
                                helper.assertTrue(printed(space, anchor).isEmpty(), "it printed with no power");
                                printer.energy().receiveEnergy(full, false);
                                TestEventListeners.REFUSED_PRINTS.add(chestAt);
                            } catch (RuntimeException e) {
                                tidy.run();
                                throw e;
                            }
                            helper.runAfterDelay(200, () -> {
                                try {
                                    List<BlockPos> first = printed(space, anchor);
                                    helper.assertTrue(first.size() == 20 && first.stream().allMatch(cell -> cell.getY() == anchor.getY()),
                                            "with 20 iron it printed " + first.size() + " cells: " + first);
                                    helper.assertTrue(space.getBlockState(chestAt).isAir(), "it printed the refused cell");
                                    helper.assertTrue(count(supply, Items.IRON_BLOCK) == 0 && count(supply, Items.CHEST) == 1,
                                            "the supply holds " + count(supply, Items.IRON_BLOCK) + " iron and " + count(supply, Items.CHEST) + " chests");
                                    helper.assertTrue(printer.storedEnergy() == full - 20 * cost, "20 blocks cost " + (full - printer.storedEnergy()) + " FE");
                                    helper.assertTrue(printer.status() == Status.MISSING && printer.missing().is(Items.IRON_BLOCK),
                                            "short of iron it reads " + printer.status() + ", missing " + printer.missing());
                                    supply.setItem(2, new ItemStack(Items.IRON_BLOCK, 5));
                                    TestEventListeners.REFUSED_PRINTS.remove(chestAt);
                                } catch (RuntimeException e) {
                                    tidy.run();
                                    throw e;
                                }
                                helper.runAfterDelay(120, () -> {
                                    try {
                                        helper.assertTrue(printed(space, anchor).size() == 26, "it printed " + printed(space, anchor).size() + " of 26 cells");
                                        helper.assertTrue(space.getBlockEntity(chestAt) instanceof ChestBlockEntity chest && chest.isEmpty(),
                                                "no empty chest at " + chestAt + ": " + space.getBlockState(chestAt));
                                        helper.assertTrue(space.getBlockEntity(chestAt) instanceof ChestBlockEntity chest && chest.getCustomName() != null
                                                && "Strongbox".equals(chest.getCustomName().getString()), "the chest printed from a named one is not named Strongbox");
                                        helper.assertTrue(supply.isEmpty(), "the supply still holds " + count(supply, Items.IRON_BLOCK) + " iron and "
                                                + count(supply, Items.CHEST) + " chests");
                                        helper.assertTrue(printer.storedEnergy() == full - 26 * cost && printer.printed() == 26,
                                                "26 blocks cost " + (full - printer.storedEnergy()) + " FE, and it counts " + printer.printed());
                                        helper.assertTrue(printer.status() == Status.DONE && printer.left() == 0, "finished, it reads " + printer.status());
                                        Config.PRINTER_FE_PER_BLOCK.set(full); // more than the 7,000 FE it has left
                                    } catch (RuntimeException e) {
                                        tidy.run();
                                        throw e;
                                    }
                                    helper.runAfterDelay(52, () -> {
                                        BlockPos far = anchor.offset(0, 0, 4096);
                                        try {
                                            helper.assertTrue(printer.status() == Status.DONE, "done, with less FE than a block costs, it reads " + printer.status());
                                            helper.assertTrue(!space.hasChunkAt(far), "the chunk at " + far + " is loaded, so this can't test an unloaded one");
                                            ItemStack moved = printer.take();
                                            moved.set(AllDataComponents.SCHEMATIC_ANCHOR, far);
                                            SchematicInstances.clearHash(moved);
                                            helper.assertTrue(printer.insert(moved) != null, "it did not take the blueprint back");
                                        } catch (RuntimeException e) {
                                            tidy.run();
                                            throw e;
                                        }
                                        helper.runAfterDelay(12, () -> {
                                            try {
                                                // Deployed where no chunk is loaded, every cell is unread: it counts them, so it is not done.
                                                helper.assertTrue(printer.status() == Status.FAR && printer.left() == 26,
                                                        "deployed in a chunk not loaded it reads " + printer.status() + " with " + printer.left() + " left");
                                                helper.assertTrue(!space.hasChunkAt(far), "the printer loaded the chunk at " + far);
                                                helper.succeed();
                                            } finally {
                                                tidy.run();
                                            }
                                        });
                                    });
                                });
                            });
                        });
                    });
                }
            });
        });
    }

    /**
     * A blueprint of a vessel with its piston out waits for the piston and the deck, not for the piston's head, which has no item and which nothing
     * prints; so with all the rest standing nothing is left and a printer reads done.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "blueprint_printer")
    public static void aBlockWithNoItemIsNotWaitedFor(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_899_000, 230, 3_000);
        BlockPos anchor = pos.offset(8, 0, -2);
        String owner = "vr_printer_head_test";
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 16, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {
                int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
                level.setBlock(top, Blocks.PISTON.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP).setValue(BlockStateProperties.EXTENDED, true), quiet);
                level.setBlock(top.above(), Blocks.PISTON_HEAD.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), quiet);
            });
            Path path = null;
            try {
                ShipBlueprints.Saved saved = ShipBlueprints.save(space, deck.ship(), owner, "piston deck");
                helper.assertTrue(saved != null, "the deck saved nothing");
                path = ShipBlueprints.folder(owner).resolve(saved.file());
                ItemStack schematic = SchematicItem.create(space, saved.file(), owner);
                schematic.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
                schematic.set(AllDataComponents.SCHEMATIC_ANCHOR, anchor);
                SchematicInstances.clearHash(schematic);
                SchematicLevel plan = SchematicPrint.plan(space, schematic);
                helper.assertTrue(plan != null, "the blueprint can't be read");
                List<Block> planned = plan.getBlockMap().values().stream().map(BlockState::getBlock).toList();
                helper.assertTrue(planned.contains(Blocks.PISTON) && planned.contains(Blocks.PISTON_HEAD), "the blueprint has no piston out: " + planned);
                List<Block> left = SchematicPrint.left(space, plan).stream().map(at -> plan.getBlockState(at).getBlock()).toList();
                helper.assertTrue(left.size() == planned.stream().filter(block -> block != Blocks.AIR).count() - 1 && left.contains(Blocks.PISTON) && !left.contains(Blocks.PISTON_HEAD),
                        "of " + planned + " it waits for " + left);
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
            }
        });
    }

    /**
     * Printing onto a ship, or from one, comes later (the owner's answers): a printer aboard a vessel, with a schematic deployed in open
     * space, and a printer in open space, with one deployed on a vessel, each read on a vessel, with power and blocks to hand, and print
     * nothing and take nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "blueprint_printer")
    public static void aPrinterOnAVesselOrForOneDoesNotPrint(GameTestHelper helper) {
        BlockPos pos = new BlockPos(547_000, 230, 3_000);
        BlockPos anchor = pos.offset(8, 0, -2);
        BlockPos at = anchor.offset(-2, 0, 2);
        String owner = "vr_printer_vessel_test";
        Path path = ShipBlueprints.folder(owner).resolve("vessel_547000.nbt");
        String name = path.getFileName().toString();
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 12, () -> {
            try {
                SchematicPrintGameTests.saveL(space, anchor, path); // before the deck, whose clearing stops short of it
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(),
                    (level, top) -> level.setBlock(top, ModBlocks.BLUEPRINT_PRINTER.get().defaultBlockState(), 3));
            BlockPos plotAnchor = BlockPos.containing(deck.top()).offset(-2, 1, -2); // above the deck, beside the printer aboard
            helper.runAfterDelay(10, () -> {
                BlueprintPrinterBlockEntity aboard = null;
                for (BlockPos cell : Ships.blocksOf(space, deck.ship())) {
                    if (space.getBlockEntity(cell) instanceof BlueprintPrinterBlockEntity found) {
                        aboard = found;
                    }
                }
                space.setBlock(at, ModBlocks.BLUEPRINT_PRINTER.get().defaultBlockState(), 3);
                space.setBlock(at.below(), Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(at.below(), Blocks.CHEST.defaultBlockState(), 3);
                BlueprintPrinterBlockEntity open = (BlueprintPrinterBlockEntity) space.getBlockEntity(at);
                ChestBlockEntity supply = (ChestBlockEntity) space.getBlockEntity(at.below());
                BlueprintPrinterBlockEntity onDeck = aboard;
                Runnable tidy = () -> {
                    if (onDeck != null) {
                        onDeck.clearContent();
                    }
                    deck.remove(space);
                    open.clearContent();
                    supply.clearContent();
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    space.setBlock(at.below(), Blocks.AIR.defaultBlockState(), 3);
                    BlockPos.betweenClosed(anchor, anchor.offset(3, 2, 1)).forEach(cell -> space.setBlock(cell, Blocks.AIR.defaultBlockState(), 3));
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException e) {
                        VoidReclaimer.LOGGER.warn("Couldn't delete the test schematic {}", path, e);
                    }
                };
                int full = Config.PRINTER_FE_BUFFER.get();
                try {
                    helper.assertTrue(onDeck != null, "no printer aboard the deck");
                    supply.setItem(0, new ItemStack(Items.IRON_BLOCK, 20));
                    onDeck.energy().receiveEnergy(full, false);
                    open.energy().receiveEnergy(full, false);
                    helper.assertTrue(onDeck.insert(SchematicPrintGameTests.deployedAt(space, name, owner, anchor)) != null,
                            "the printer aboard did not take a schematic deployed in open space");
                    helper.assertTrue(open.insert(SchematicPrintGameTests.deployedAt(space, name, owner, plotAnchor)) != null,
                            "the printer in open space did not take a schematic deployed on the deck");
                } catch (RuntimeException e) {
                    tidy.run();
                    throw e;
                }
                helper.runAfterDelay(16, () -> { // four of the printer's intervals
                    try {
                        helper.assertTrue(onDeck.status() == Status.ON_A_VESSEL, "aboard a vessel it reads " + onDeck.status());
                        helper.assertTrue(open.status() == Status.ON_A_VESSEL, "with a schematic deployed on a vessel it reads " + open.status());
                        helper.assertTrue(SchematicPrintGameTests.filled(space, anchor) == 0,
                                "the printer aboard printed " + SchematicPrintGameTests.filled(space, anchor) + " cells in open space");
                        helper.assertTrue(SchematicPrintGameTests.filled(space, plotAnchor) == 0,
                                "the printer in open space printed " + SchematicPrintGameTests.filled(space, plotAnchor) + " cells on the deck");
                        helper.assertTrue(count(supply, Items.IRON_BLOCK) == 20, "the supply holds " + count(supply, Items.IRON_BLOCK) + " of 20 iron");
                        helper.assertTrue(onDeck.storedEnergy() == full && open.storedEnergy() == full, "a printer that printed nothing spent power");
                        helper.succeed();
                    } finally {
                        tidy.run();
                    }
                });
            });
        });
    }

    /**
     * Create's client hands a right-click with a schematic in the main hand to its schematic tools and cancels it, on any block but its own
     * Schematicannon, so the client lets it through (mixin/SchematicClickMixin) only for a deployed schematic on a block that takes one:
     * the printer, by its tag. A schematic not yet deployed keeps Create's deploy tool, and other blocks keep Create's tools.
     */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aDeployedSchematicGoesPastCreatesToolsOnlyOntoABlockThatTakesIt(GameTestHelper helper) {
        ItemStack fresh = com.simibubi.create.AllItems.SCHEMATIC.asStack(); // as SchematicItem.create makes it, with no file to read
        fresh.set(AllDataComponents.SCHEMATIC_FILE, "a_test_print.nbt");
        fresh.set(AllDataComponents.SCHEMATIC_ANCHOR, BlockPos.ZERO);
        fresh.set(AllDataComponents.SCHEMATIC_DEPLOYED, false);
        ItemStack deployed = fresh.copy();
        deployed.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
        var printer = ModBlocks.BLUEPRINT_PRINTER.get().defaultBlockState();
        helper.assertTrue(SchematicClicks.takes(deployed, printer), "a deployed schematic does not get past Create's tools onto the printer");
        helper.assertFalse(SchematicClicks.takes(fresh, printer), "a schematic not yet deployed lost Create's deploy tool on the printer");
        helper.assertFalse(SchematicClicks.takes(deployed, Blocks.CHEST.defaultBlockState()), "a deployed schematic got past Create's tools onto a chest");
        helper.assertFalse(SchematicClicks.takes(new ItemStack(Items.PAPER), printer), "paper counts as a deployed schematic");
        helper.succeed();
    }
}
