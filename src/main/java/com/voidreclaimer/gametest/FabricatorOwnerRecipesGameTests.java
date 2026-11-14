package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorRules.Result;
import com.voidreclaimer.fabricator.StorageCrafting;
import com.voidreclaimer.fabricator.TreeRecipes;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A Fabricator remembers the player who placed it, and in a world that limits crafting to known recipes a computer's job (and a standing
 * order's, and a tree's) may use the crafting recipes that player has learned (the owner's answer of 2026-11-14: "Use the recipes the
 * Fabricator's owner has learned"). Before this a computer had learned none. The test sets the world's rule, so it has a batch of its own.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class FabricatorOwnerRecipesGameTests {
    private static final ResourceLocation STICK = ResourceLocation.withDefaultNamespace("stick");
    private static final ResourceLocation SLAB = ResourceLocation.withDefaultNamespace("oak_slab");

    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_owner_recipes")
    public static void aComputerUsesTheRecipesTheFabricatorsOwnerHasLearned(GameTestHelper helper) {
        BlockPos pos = new BlockPos(605_800, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            level.setBlock(pos.east(), Blocks.CHEST.defaultBlockState(), 2);
            ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(pos.east());
            chest.clearContent();
            chest.setItem(0, new ItemStack(Items.OAK_PLANKS, 16));
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            var rule = level.getGameRules().getRule(GameRules.RULE_LIMITED_CRAFTING);
            boolean was = rule.get();
            try {
                // Placed by a player, it remembers them; placed by nobody, by a fake player, or by something that is no player, it does not.
                helper.assertTrue(fabricator.owner().isEmpty(), "a new Fabricator has an owner: " + fabricator.owner());
                ModBlocks.FABRICATOR.get().setPlacedBy(level, pos, level.getBlockState(pos), null, ItemStack.EMPTY);
                helper.assertTrue(fabricator.owner().isEmpty(), "a placer that is nobody became the owner");
                // A fake player (a deployer's, a machine's) has no recipe book of its own, and is no one's: it is no owner either.
                var machine = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
                ModBlocks.FABRICATOR.get().setPlacedBy(level, pos, level.getBlockState(pos), machine, ItemStack.EMPTY);
                helper.assertTrue(fabricator.owner().isEmpty(), "a fake player became the owner: " + fabricator.owner());
                ModBlocks.FABRICATOR.get().setPlacedBy(level, pos, level.getBlockState(pos), owner, ItemStack.EMPTY);
                helper.assertTrue(fabricator.owner().equals(Optional.of(owner.getUUID())), "placed by a player: " + fabricator.owner());

                // A world that limits crafting: what the owner has not learned is locked to a computer, and what they have learned is not.
                rule.set(true, level.getServer());
                Result locked = StorageCrafting.craft(level, fabricator, STICK, true);
                helper.assertTrue(locked == Result.LOCKED && fabricator.jobs().isEmpty() && chest.getItem(0).getCount() == 16, "a recipe the owner has not learned: " + locked);
                owner.awardRecipes(List.<RecipeHolder<?>>of(Fabricator.recipe(level, STICK)));
                helper.assertTrue(StorageCrafting.craft(level, fabricator, STICK, false) == Result.QUEUED && chest.getItem(0).getCount() == 16, "a question should be answered and take nothing");
                Result known = StorageCrafting.craft(level, fabricator, STICK, true);
                helper.assertTrue(known == Result.QUEUED && chest.getItem(0).getCount() == 14 && fabricator.jobs().size() == 1, "a recipe the owner has learned: " + known + ", planks " + chest.getItem(0).getCount());
                Result other = StorageCrafting.craft(level, fabricator, SLAB, true);
                helper.assertTrue(other == Result.LOCKED && fabricator.jobs().size() == 1, "another recipe, not learned: " + other);

                // A tree uses the owner's recipes too: the pattern for a recipe they have learned is a pattern, the other is none.
                fabricator.savePattern(STICK, 16);
                fabricator.savePattern(SLAB, 16);
                helper.assertTrue(StorageCrafting.quoteTree(level, fabricator, STICK, 1) instanceof TreeRecipes.Quote.Ready, "a tree of a recipe the owner has learned");
                helper.assertTrue(!(StorageCrafting.quoteTree(level, fabricator, SLAB, 1) instanceof TreeRecipes.Quote.Ready), "a tree of a recipe the owner has not learned");

                // An owner who is not in the game, and nobody at all, give a computer no recipe.
                fabricator.setOwner(UUID.randomUUID());
                helper.assertTrue(StorageCrafting.craft(level, fabricator, STICK, false) == Result.LOCKED, "an owner who is away");
                fabricator.setOwner(null);
                helper.assertTrue(StorageCrafting.craft(level, fabricator, STICK, false) == Result.LOCKED, "nobody placed it");

                // With crafting not limited, the owner makes no difference.
                rule.set(false, level.getServer());
                helper.assertTrue(StorageCrafting.craft(level, fabricator, SLAB, false) == Result.QUEUED, "an unlimited world");

                // It is saved with the block and not sent to a client.
                fabricator.setOwner(owner.getUUID());
                CompoundTag saved = fabricator.saveWithFullMetadata(level.registryAccess());
                fabricator.setOwner(null);
                fabricator.loadCustomOnly(saved, level.registryAccess());
                helper.assertTrue(fabricator.owner().equals(Optional.of(owner.getUUID())), "the owner after a save and a load: " + fabricator.owner());
                helper.assertTrue(!fabricator.getUpdateTag(level.registryAccess()).contains("owner"), "the owner was sent to a client");
            } finally {
                rule.set(was, level.getServer());
            }
            level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(5)).forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }
}
