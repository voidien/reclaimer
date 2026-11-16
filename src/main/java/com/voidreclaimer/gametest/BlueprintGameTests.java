package com.voidreclaimer.gametest;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blueprint.ShipBlueprints;
import com.voidreclaimer.station.StationAssembly;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * Saving a ship as a blueprint ({@code blueprint/ShipBlueprints}): an Empty Schematic used on any block of a ship writes the whole ship,
 * with no contents, as a Create schematic Create itself reads, and turns into the written Schematic; an addon that cancels
 * {@code BlueprintSaveEvent} stops it.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlueprintGameTests {
    private BlueprintGameTests() {}

    /** A 5 x 5 deck with a chest on it holding a diamond, as a ship. */
    private static HeldDecks.Deck deckWithChest(ServerLevel space, BlockPos pos) {
        return HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {
            level.setBlock(top, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(top, Blocks.CHEST.defaultBlockState(), 3);
            if (level.getBlockEntity(top) instanceof ChestBlockEntity chest) {
                chest.setItem(0, new ItemStack(Items.DIAMOND));
            }
        });
    }

    /** {@code player} uses {@code stack} on the top of the ship's block at {@code plot}, through the server's own path for a click. */
    private static void useOn(ServerPlayer player, ServerLevel level, BlockPos plot, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(plot).add(0, 0.5, 0), Direction.UP, plot, false);
        player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit);
    }

    private static ItemStack findSchematic(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(AllItems.SCHEMATIC.get())) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static long files(Path folder) {
        if (!Files.isDirectory(folder)) {
            return 0;
        }
        try (Stream<Path> list = Files.list(folder)) {
            return list.count();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anEmptySchematicSavesTheWholeShipWithNoContents(GameTestHelper helper) {
        BlockPos pos = new BlockPos(540_000, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = deckWithChest(space, pos);
            BlockPos chestAt = BlockPos.containing(deck.top().add(0, 0.5, 0));
            BlockPos deckAt = BlockPos.containing(deck.top().add(0, -0.5, 0));
            helper.runAfterDelay(10, () -> {
                boolean chestFull = space.getBlockEntity(chestAt) instanceof ChestBlockEntity chest && chest.getItem(0).is(Items.DIAMOND);
                int aboard = StationAssembly.blocksOf(space, deck.ship()).size();
                Vec3 at = deck.world(deck.local(1.5, 1.0, 1.5));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                String owner = player.getGameProfile().getName();
                ItemStack empty = AllItems.EMPTY_SCHEMATIC.asStack();
                useOn(player, space, deckAt, empty);

                ItemStack written = findSchematic(player);
                String file = written.get(AllDataComponents.SCHEMATIC_FILE);
                Vec3i bounds = written.get(AllDataComponents.SCHEMATIC_BOUNDS);
                Path path = file == null ? null : ShipBlueprints.folder(owner).resolve(file);
                CompoundTag data = null;
                if (path != null && Files.exists(path)) {
                    try (InputStream in = Files.newInputStream(path)) {
                        data = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
                    } catch (IOException e) {
                        throw new IllegalStateException(e);
                    }
                }
                boolean emptyUsed = empty.isEmpty();
                String ownerOf = written.get(AllDataComponents.SCHEMATIC_OWNER);
                try {
                    if (path != null) {
                        Files.deleteIfExists(path);
                    }
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
                deck.remove(space);
                TestPlayers.remove(player);

                helper.assertTrue(chestFull, "the chest aboard at " + chestAt + " did not hold its diamond before the save");
                helper.assertTrue(!written.isEmpty(), "no written Schematic in the inventory");
                helper.assertTrue(file != null && file.startsWith("held_deck") && file.endsWith(".nbt"),
                        "the Schematic names the file " + file);
                helper.assertTrue(owner.equals(ownerOf), "the Schematic's owner is " + ownerOf + ", not " + owner);
                helper.assertTrue(data != null, "no blueprint file at " + path);
                helper.assertTrue(emptyUsed, "the Empty Schematic was not used up");
                // Create read the file to give the Schematic its size: the 5 x 5 deck and the chest on it.
                helper.assertTrue(new Vec3i(5, 2, 5).equals(bounds), "Create read the blueprint's size as " + bounds);
                ListTag blocks = data.getList("blocks", Tag.TAG_COMPOUND);
                helper.assertTrue(blocks.size() == aboard && aboard == 26,
                        "the blueprint has " + blocks.size() + " blocks, the ship " + aboard);
                ListTag palette = data.getList("palette", Tag.TAG_COMPOUND);
                int chests = 0;
                for (int i = 0; i < blocks.size(); i++) {
                    CompoundTag entry = blocks.getCompound(i);
                    if (!palette.getCompound(entry.getInt("state")).getString("Name").equals("minecraft:chest")) {
                        continue;
                    }
                    chests++;
                    helper.assertTrue(!entry.getCompound("nbt").contains("Items"), "the chest was saved with its items: " + entry);
                }
                helper.assertTrue(chests == 1, "the blueprint has " + chests + " chests");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCancelledBlueprintSaveSavesAndSpendsNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(541_000, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = deckWithChest(space, pos);
            BlockPos chestAt = BlockPos.containing(deck.top().add(0, 0.5, 0));
            helper.runAfterDelay(10, () -> {
                Vec3 at = deck.world(deck.local(1.5, 1.0, 1.5));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                player.addTag(TestEventListeners.REFUSE_BLUEPRINT);
                Path folder = ShipBlueprints.folder(player.getGameProfile().getName());
                long before = files(folder);
                ItemStack empty = AllItems.EMPTY_SCHEMATIC.asStack();
                // On the chest: a refused save still doesn't open it.
                useOn(player, space, chestAt, empty);
                long after = files(folder);
                boolean written = !findSchematic(player).isEmpty();
                boolean opened = player.containerMenu != player.inventoryMenu;
                int left = empty.getCount();
                deck.remove(space);
                TestPlayers.remove(player);

                helper.assertTrue(after == before, "a refused save wrote " + (after - before) + " files");
                helper.assertTrue(!written, "a refused save gave a written Schematic");
                helper.assertTrue(left == 1, "a refused save used the Empty Schematic: " + left + " left");
                helper.assertTrue(!opened, "the click opened the chest");
                helper.succeed();
            });
        });
    }

    /**
     * A survival player can get what saves a blueprint: Create makes the Empty Schematic from paper and light blue dye, neither of which
     * space has, so the Fabricator makes it, open from the start, from dust alone.
     */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theFabricatorMakesWhatSavesABlueprintFromTheStart(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager().getAllRecipesFor(com.voidreclaimer.registry.ModRecipeTypes.FABRICATING.get());
        java.util.List<String> found = new java.util.ArrayList<>();
        for (var holder : recipes) {
            com.voidreclaimer.fabricator.FabricatingRecipe recipe = holder.value();
            boolean saves = recipe.results().stream().anyMatch(stack -> stack.is(com.voidreclaimer.registry.ModTags.SAVES_BLUEPRINTS));
            if (saves && recipe.milestone().isEmpty() && recipe.inputs().isEmpty()) {
                found.add(holder.id().toString());
            }
        }
        helper.assertTrue(!found.isEmpty(), "no Fabricator recipe open from the start makes an item of #void_reclaimer:saves_blueprints from dust alone");
        helper.succeed();
    }
}
