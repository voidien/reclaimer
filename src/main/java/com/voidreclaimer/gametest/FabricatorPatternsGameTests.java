package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.SavedPattern;
import com.voidreclaimer.network.FabricatorActionPayload;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.replicator.Replicator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The patterns a Fabricator saves (step 3, the owner's answer on the Step 3 page: "Trees use saved patterns only", many, kept on the block,
 * a Patterns tab): the list on the block and its limit, what is saved with it, what a client is sent, and the screen's action.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class FabricatorPatternsGameTests {
    private static final ResourceLocation STICK = ResourceLocation.withDefaultNamespace("stick");
    private static final ResourceLocation CHEST = ResourceLocation.withDefaultNamespace("chest");
    private static final ResourceLocation BOWL = ResourceLocation.withDefaultNamespace("bowl");
    private static final ResourceLocation FURNACE = ResourceLocation.withDefaultNamespace("furnace");

    private static FabricatorBlockEntity fabricatorAt(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
        return (FabricatorBlockEntity) level.getBlockEntity(pos);
    }

    private static List<ResourceLocation> ids(FabricatorBlockEntity fabricator) {
        return fabricator.savedPatterns().stream().map(SavedPattern::recipe).toList();
    }

    /** Saved in the order given, once each, up to the most it is told; forgetting one frees its place, and saving again puts it last. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aFabricatorSavesPatternsInOrderAndStopsAtTheMost(GameTestHelper helper) {
        BlockPos pos = new BlockPos(600_600, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            helper.assertTrue(fabricator.savedPatterns().isEmpty(), "a new Fabricator has patterns: " + ids(fabricator));
            helper.assertTrue(fabricator.savePattern(STICK, 3) && fabricator.savePattern(CHEST, 3) && fabricator.savePattern(BOWL, 3)
                    && ids(fabricator).equals(List.of(STICK, CHEST, BOWL)), "three patterns, in the order saved: " + ids(fabricator));
            helper.assertTrue(fabricator.savePattern(STICK, 3) && ids(fabricator).size() == 3, "saving one it holds should change nothing: " + ids(fabricator));
            helper.assertTrue(!fabricator.savePattern(FURNACE, 3) && ids(fabricator).size() == 3 && !fabricator.hasSavedPattern(FURNACE),
                    "a fourth went past the most of three: " + ids(fabricator));
            helper.assertTrue(fabricator.forgetPattern(CHEST) && !fabricator.forgetPattern(CHEST) && ids(fabricator).equals(List.of(STICK, BOWL)),
                    "forgetting should say true once, then false: " + ids(fabricator));
            helper.assertTrue(fabricator.savePattern(CHEST, 3) && ids(fabricator).equals(List.of(STICK, BOWL, CHEST)), "a pattern saved again goes last: " + ids(fabricator));
            helper.assertTrue(!fabricator.savePattern(FURNACE, 1) && ids(fabricator).size() == 3, "a lower most should stop more, not drop what it holds: " + ids(fabricator));
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * Saved with the block, in order; one that can't be read is kept as saved and counts against the most; a client is sent the readable
     * ones and never the others; a tag that is no list is kept whole.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void thePatternsAreSavedWithTheBlockAndWhatCantBeReadIsKept(GameTestHelper helper) {
        BlockPos pos = new BlockPos(600_800, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var registries = level.registryAccess();
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            helper.assertTrue(fabricator.savePattern(STICK, 8) && fabricator.savePattern(BOWL, 8), "the patterns were refused");
            CompoundTag saved = fabricator.saveWithFullMetadata(registries);
            ListTag list = saved.getList("saved_patterns", Tag.TAG_COMPOUND);
            helper.assertTrue(list.size() == 2 && "minecraft:stick".equals(list.getCompound(0).getString("recipe")) && "minecraft:bowl".equals(list.getCompound(1).getString("recipe")),
                    "saved with the block, in order: " + list);
            // One a pack might leave behind: kept as saved, after the rest.
            CompoundTag odd = new CompoundTag();
            odd.putString("recipe", "Not An Id!");
            list.add(odd);
            fabricator.loadCustomOnly(saved, registries);
            helper.assertTrue(ids(fabricator).equals(List.of(STICK, BOWL)) && fabricator.unreadSavedPatternCount() == 1,
                    "two read and one not: " + ids(fabricator) + ", unread " + fabricator.unreadSavedPatternCount());
            helper.assertTrue(!fabricator.savePattern(CHEST, 3) && fabricator.savePattern(CHEST, 4), "the one it can't read should count against the most");
            ListTag disk = fabricator.saveWithFullMetadata(registries).getList("saved_patterns", Tag.TAG_COMPOUND);
            helper.assertTrue(disk.size() == 4 && disk.getCompound(3).equals(odd), "the one it can't read should be kept as saved, after the rest: " + disk);
            fabricator.forgetPattern(CHEST);
            // What a client is sent: the readable two, in order, and none of the odd one; and a client that loads it holds the same.
            CompoundTag shown = fabricator.getUpdateTag(registries);
            ListTag sent = shown.getList("saved_patterns", Tag.TAG_COMPOUND);
            helper.assertTrue(sent.size() == 2 && !sent.contains(odd), "the update tag should hold the two readable patterns alone: " + sent);
            FabricatorBlockEntity client = fabricatorAt(level, pos.east());
            client.loadCustomOnly(shown, registries);
            helper.assertTrue(ids(client).equals(List.of(STICK, BOWL)) && client.unreadSavedPatternCount() == 0,
                    "a client should hold the readable patterns and none unread: " + ids(client) + ", unread " + client.unreadSavedPatternCount());
            // Letting go of what can't be read is a choice, said once.
            helper.assertTrue(fabricator.clearUnreadSavedPatterns() == 1 && fabricator.clearUnreadSavedPatterns() == 0 && fabricator.unreadSavedPatternCount() == 0,
                    "clearing should say how many it let go, then none");
            helper.assertTrue(fabricator.saveWithFullMetadata(registries).getList("saved_patterns", Tag.TAG_COMPOUND).size() == 2, "the cleared one was saved again");
            // A tag that is no list at all is kept whole and does not stop the patterns saved after it.
            CompoundTag odder = fabricator.saveWithFullMetadata(registries);
            odder.putString("saved_patterns", "not a list");
            fabricator.loadCustomOnly(odder, registries);
            helper.assertTrue(ids(fabricator).isEmpty() && fabricator.unreadSavedPatternCount() == 1, "a tag that is no list: " + fabricator.unreadSavedPatternCount() + " unread");
            helper.assertTrue(fabricator.savePattern(STICK, 8), "a pattern after it was refused");
            ListTag whole = fabricator.saveWithFullMetadata(registries).getList("saved_patterns", Tag.TAG_COMPOUND);
            helper.assertTrue(whole.size() == 2 && "not a list".equals(whole.getCompound(1).getString("unread_saved_patterns")), "the tag that is no list should be kept whole: " + whole);
            level.removeBlock(pos.east(), false);
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * The screen's action acts only for the open screen of that Fabricator, and saves only a recipe the player could queue now: not one
     * that is not there or that a furnace runs, not one of ours behind a milestone they have not reached, and in a world that limits crafting
     * not one they have not learned. It stops at the config's most and is off at 0, and forgetting one works the same way.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_patterns_screen")
    public static void theScreenSavesAPatternOnlyForARecipeThePlayerCouldQueue(GameTestHelper helper) {
        BlockPos pos = new BlockPos(601_000, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            int was = Config.FABRICATOR_PATTERNS.get();
            GameRules.BooleanValue limited = level.getGameRules().getRule(GameRules.RULE_LIMITED_CRAFTING);
            boolean limitedWas = limited.get();
            try {
                helper.assertTrue(!FabricatorActionPayload.savePattern(pos, STICK).apply(player) && fabricator.savedPatterns().isEmpty(), "a pattern was saved with no screen open");
                player.openMenu(fabricator);
                helper.assertTrue(FabricatorActionPayload.savePattern(pos, STICK).apply(player) && ids(fabricator).equals(List.of(STICK)), "a pattern for the stick was not saved: " + ids(fabricator));
                helper.assertTrue(!FabricatorActionPayload.savePattern(pos, STICK).apply(player) && ids(fabricator).size() == 1, "saving one it holds said it changed something");
                helper.assertTrue(!FabricatorActionPayload.savePattern(pos.east(), BOWL).apply(player) && !fabricator.hasSavedPattern(BOWL), "a pattern was saved for another Fabricator's screen");
                helper.assertTrue(!FabricatorActionPayload.savePattern(pos, ResourceLocation.withDefaultNamespace("no_such_recipe")).apply(player), "a recipe that is not there was saved");
                helper.assertTrue(!FabricatorActionPayload.savePattern(pos, ResourceLocation.withDefaultNamespace("charcoal")).apply(player), "a furnace's recipe was saved");
                // One of ours behind a milestone: refused until the player has reached it.
                ResourceLocation gated = ResourceLocation.parse("void_reclaimer_test:fabricator/locked");
                RecipeHolder<com.voidreclaimer.fabricator.FabricatingRecipe> locked = Fabricator.fabricating(level, gated);
                helper.assertTrue(locked != null && locked.value().milestone().isPresent(), "the test pack's locked recipe is not there");
                helper.assertTrue(!FabricatorActionPayload.savePattern(pos, gated).apply(player) && !fabricator.hasSavedPattern(gated), "a pattern behind a milestone was saved");
                Replicator.store(player, Replicator.data(player).withUnlocked(locked.value().milestone().get()));
                helper.assertTrue(FabricatorActionPayload.savePattern(pos, gated).apply(player) && fabricator.hasSavedPattern(gated), "a pattern behind a milestone the player reached was refused");
                // In a world that limits crafting: refused until the recipe is learned.
                var bowl = Fabricator.recipe(level, BOWL);
                helper.assertTrue(bowl != null, "the bowl recipe is not there");
                limited.set(true, level.getServer());
                player.resetRecipes(List.<RecipeHolder<?>>of(bowl));
                boolean unlearned = FabricatorActionPayload.savePattern(pos, BOWL).apply(player);
                player.awardRecipes(List.<RecipeHolder<?>>of(bowl));
                boolean learned = FabricatorActionPayload.savePattern(pos, BOWL).apply(player);
                limited.set(limitedWas, level.getServer());
                helper.assertTrue(!unlearned && learned && fabricator.hasSavedPattern(BOWL), "limited crafting: unlearned " + unlearned + ", learned " + learned);
                // The most, and off.
                Config.FABRICATOR_PATTERNS.set(3);
                helper.assertTrue(ids(fabricator).size() == 3 && !FabricatorActionPayload.savePattern(pos, CHEST).apply(player) && !fabricator.hasSavedPattern(CHEST), "a pattern was saved past the most");
                Config.FABRICATOR_PATTERNS.set(0);
                helper.assertTrue(!FabricatorActionPayload.savePattern(pos, CHEST).apply(player) && !fabricator.hasSavedPattern(CHEST), "a pattern was saved with patterns off");
                Config.FABRICATOR_PATTERNS.set(was);
                // Forgetting.
                helper.assertTrue(FabricatorActionPayload.forgetPattern(pos, STICK).apply(player) && !fabricator.hasSavedPattern(STICK) && ids(fabricator).size() == 2, "the pattern was not forgotten");
                helper.assertTrue(!FabricatorActionPayload.forgetPattern(pos, STICK).apply(player), "forgetting what was not there said it changed something");
                helper.assertTrue(!FabricatorActionPayload.forgetPattern(pos.east(), BOWL).apply(player) && fabricator.hasSavedPattern(BOWL), "a pattern was forgotten through another Fabricator's screen");
            } finally {
                Config.FABRICATOR_PATTERNS.set(was);
                limited.set(limitedWas, level.getServer());
            }
            player.closeContainer();
            level.removeBlock(pos, false);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
