package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.Drilling;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModTags;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.api.turtle.ITurtleUpgrade;
import dan200.computercraft.api.turtle.TurtleCommandResult;
import dan200.computercraft.api.turtle.TurtleSide;
import dan200.computercraft.api.turtle.TurtleVerb;
import dan200.computercraft.api.upgrades.UpgradeData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * CC track, item 3: turtle upgrades. A real CC: Tweaked turtle (its block, its upgrade registry, its own {@code dig}) carries our Mechanical Drill and
 * mines asteroid rock, which a turtle's pickaxe cannot, and a player holding the same item in hand digs nothing.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCTurtleGameTests {
    private CCTurtleGameTests() {}

    private static Holder.Reference<ITurtleUpgrade> upgrade(ServerLevel level, ResourceLocation id) {
        return level.registryAccess().registryOrThrow(ITurtleUpgrade.REGISTRY).getHolder(id).orElse(null);
    }

    /** A turtle at the position, as a player's item places it: CC's block and its own block entity, found by the one method it has for its access. */
    private static ITurtleAccess turtle(ServerLevel level, BlockPos pos) throws ReflectiveOperationException {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("computercraft", "turtle_normal"));
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, block.defaultBlockState(), 3);
        BlockEntity entity = level.getBlockEntity(pos);
        return (ITurtleAccess) entity.getClass().getMethod("getAccess").invoke(entity);
    }

    private static int holding(ITurtleAccess turtle, ServerLevel level, BlockPos around, ItemStack kind) {
        int count = 0;
        Container inventory = turtle.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            count += ItemStack.isSameItem(stack, kind) ? stack.getCount() : 0;
        }
        for (ItemEntity dropped : level.getEntitiesOfClass(ItemEntity.class, new AABB(around).inflate(6))) {
            count += ItemStack.isSameItem(dropped.getItem(), kind) ? dropped.getItem().getCount() : 0;
        }
        return count;
    }

    /** Every item the turtle holds or has dropped round it. */
    private static int everything(ITurtleAccess turtle, ServerLevel level, BlockPos around) {
        int count = 0;
        Container inventory = turtle.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            count += inventory.getItem(slot).getCount();
        }
        for (ItemEntity dropped : level.getEntitiesOfClass(ItemEntity.class, new AABB(around).inflate(6))) {
            count += dropped.getItem().getCount();
        }
        return count;
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTurtleWithTheMechanicalDrillMinesAsteroidRockAndAPickaxeCannot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(520_600, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Holder.Reference<ITurtleUpgrade> drill = upgrade(level, VoidReclaimer.id("mechanical_drill"));
            Holder.Reference<ITurtleUpgrade> pickaxe = upgrade(level, ResourceLocation.withDefaultNamespace("diamond_pickaxe"));
            helper.assertTrue(drill != null, "CC has no turtle upgrade void_reclaimer:mechanical_drill: the datapack entry is not loaded");
            helper.assertTrue(pickaxe != null, "CC has no diamond pickaxe turtle upgrade, so there is nothing to compare the drill with");
            helper.assertTrue(ItemStack.isSameItem(drill.value().getCraftingItem(), new ItemStack(ModItems.MECHANICAL_DRILL.get())),
                    "the upgrade's item is not the Mechanical Drill: " + drill.value().getCraftingItem());

            ITurtleAccess turtle;
            try {
                turtle = turtle(level, pos);
            } catch (ReflectiveOperationException e) {
                helper.fail("no CC turtle to test with: " + e);
                return;
            }
            BlockPos rock = pos.north();

            // A pickaxe turtle cannot touch asteroid rock: it reads as an unbreakable block.
            level.setBlock(rock, asteroidRock().defaultBlockState(), 3);
            turtle.setUpgrade(TurtleSide.RIGHT, UpgradeData.ofDefault(pickaxe));
            TurtleCommandResult withPickaxe = pickaxe.value().useTool(turtle, TurtleSide.RIGHT, TurtleVerb.DIG, Direction.NORTH);
            helper.assertFalse(withPickaxe.isSuccess(), "a pickaxe turtle dug asteroid rock");
            helper.assertTrue(level.getBlockState(rock).is(ModTags.NEEDS_DRILL), "the pickaxe turtle's dig changed the rock");

            // The drill's turtle breaks it, and the rock comes out whole into its inventory.
            turtle.setUpgrade(TurtleSide.RIGHT, UpgradeData.ofDefault(drill));
            TurtleCommandResult withDrill = drill.value().useTool(turtle, TurtleSide.RIGHT, TurtleVerb.DIG, Direction.NORTH);
            helper.assertTrue(withDrill.isSuccess(), "a drill turtle cannot dig asteroid rock: " + withDrill.getErrorMessage());
            helper.assertTrue(level.getBlockState(rock).isAir(), "the rock is still there after the drill turtle dug it");
            ItemStack kind = new ItemStack(asteroidRock());
            helper.assertTrue(holding(turtle, level, pos, kind) >= 1, "the rock did not come out whole to the turtle");

            // Ore comes out of the rock the same way, as something the turtle holds (a drill grinds it for a body, which a turtle has none to be ground for).
            BlockPos ore = pos.south();
            level.setBlock(ore, ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
            int before = everything(turtle, level, pos);
            TurtleCommandResult oreDug = drill.value().useTool(turtle, TurtleSide.RIGHT, TurtleVerb.DIG, Direction.SOUTH);
            helper.assertTrue(oreDug.isSuccess(), "a drill turtle cannot dig asteroid ore: " + oreDug.getErrorMessage());
            helper.assertTrue(level.getBlockState(ore).isAir(), "the ore is still there after the drill turtle dug it");
            helper.assertTrue(everything(turtle, level, pos) > before, "the ore gave the turtle nothing");

            // The same item in a player's hand is no tool: the drill is a module of a body.
            ServerPlayer player = TestPlayers.join(helper);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.MECHANICAL_DRILL.get()));
            helper.assertFalse(Drilling.canDig(player), "a player digs with the drill held in hand");

            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    private static Block asteroidRock() {
        return BuiltInRegistries.BLOCK.getTag(ModBlocks.ASTEROID_BLOCKS).orElseThrow().stream().findFirst().orElseThrow().value();
    }
}
