package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.PayFrom;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What a Fabricator's screen and JEI's "+" count (the owner's answers of 2026-11-14): the storage and the body apart, "3 (+12 in storage)",
 * and what the pay mode lets the Fabricator pay from.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class FabricatorScreenCountsGameTests {
    /** A recipe that takes two planks. */
    private static final ResourceLocation STICK = ResourceLocation.withDefaultNamespace("stick");

    /**
     * The row a screen counts is the storage's stacks and then the body's: a need says how much it holds in all and how much of it is in
     * the storage, and a Fabricator set to the storage alone or the body alone leaves the other out.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aNeedSaysWhatTheStorageHoldsApartFromTheBody(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 600_400.5, 80, 0.5);
        player.getInventory().clearContent();
        player.getInventory().add(new ItemStack(Items.OAK_PLANKS, 1));
        RecipeHolder<?> holder = level.getRecipeManager().byKey(STICK).orElseThrow();
        CraftingRecipe stick = (CraftingRecipe) holder.value();
        List<ItemStack> stored = List.of(new ItemStack(Items.OAK_PLANKS, 3), new ItemStack(Items.COBBLESTONE, 9));
        for (PayFrom pay : PayFrom.values()) {
            List<ItemStack> row = Fabricator.slots(player.getInventory(), stored, pay);
            int storageSlots = pay.usesStorage() ? stored.size() : 0;
            var needs = Fabricator.needs(row, storageSlots, stick);
            int held = pay == PayFrom.BOTH ? 4 : pay == PayFrom.STORAGE ? 3 : 1;
            int inStorage = pay.usesStorage() ? 3 : 0;
            helper.assertTrue(needs.size() == 1 && needs.get(0).needed() == 2 && needs.get(0).held() == held && needs.get(0).inStorage() == inStorage
                            && needs.get(0).inBody() == held - inStorage,
                    pay + ": the needs were " + needs + " (want held " + held + ", in storage " + inStorage + ")");
        }
        // With no storage slots named, nothing counts as the storage's: what the older callers (JEI's red slots, a computer) see.
        var plain = Fabricator.needs(Fabricator.slots(player.getInventory(), stored, PayFrom.BOTH), stick);
        helper.assertTrue(plain.get(0).held() == 4 && plain.get(0).inStorage() == 0, "the plain count was " + plain);
        // Our own recipes count the same way: two iron ingots in the storage's first stack and one in the body's.
        var dusty = Fabricator.ownRecipes(level).stream()
                .filter(candidate -> candidate.id().equals(ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "fabricator/dusty"))).findFirst().orElse(null);
        helper.assertTrue(dusty != null, "the test pack's own recipe is missing");
        List<ItemStack> iron = List.of(new ItemStack(Items.IRON_INGOT, 2), new ItemStack(Items.IRON_INGOT, 1));
        var own = Fabricator.ownNeeds(iron, 1, dusty.value());
        helper.assertTrue(own.size() == 1 && own.get(0).held() == 3 && own.get(0).inStorage() == 2 && own.get(0).inBody() == 1, "our own recipe's needs: " + own);
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * A flying body holding its thrust-down key (Shift) sets a block in hand against a Fabricator; without the key the same use opens
     * the Fabricator and sets nothing (the owner's answer of 2026-11-24, n1124f-fabricator-sneak-place). The client clears vanilla's
     * sneak in flight, so the server goes by the flight input.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aFlyingBodyHoldingThrustDownSetsABlockAgainstAFabricator(GameTestHelper helper) {
        net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(600_900, 80, 8);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos.north(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, com.voidreclaimer.registry.ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5);
            var north = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0, 0, -0.5),
                    net.minecraft.core.Direction.NORTH, pos, false);
            try {
                ItemStack stone = new ItemStack(Items.STONE, 2);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stone);
                player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
                player.gameMode.useItemOn(player, level, stone, net.minecraft.world.InteractionHand.MAIN_HAND, north);
                helper.assertTrue(level.getBlockState(pos.north()).isAir(), "with no key held the use set " + level.getBlockState(pos.north()));
                player.closeContainer();
                player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT,
                        com.voidreclaimer.flight.FlightInput.of(false, false, false, false, false, true));
                player.gameMode.useItemOn(player, level, stone, net.minecraft.world.InteractionHand.MAIN_HAND, north);
                helper.assertTrue(level.getBlockState(pos.north()).is(net.minecraft.world.level.block.Blocks.STONE),
                        "thrust down held, the stone was not set against the Fabricator: " + level.getBlockState(pos.north()));
                helper.assertTrue(stone.getCount() == 1, "the stone set was not taken from the hand: " + stone.getCount());
            } finally {
                player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
                level.setBlock(pos.north(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }
}
