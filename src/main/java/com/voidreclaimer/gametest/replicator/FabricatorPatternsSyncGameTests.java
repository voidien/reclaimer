package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.FabricatorPatternsPayload;
import com.voidreclaimer.registry.ModBlocks;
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
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What a Fabricator's screen is sent of its saved patterns (the owner's answer of 2026-11-14: a Patterns tab): they are not in the block's
 * updates, so the screen's menu sends them when it opens and again whenever they change, and only then.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class FabricatorPatternsSyncGameTests {
    private static final ResourceLocation STICK = ResourceLocation.withDefaultNamespace("stick");
    private static final ResourceLocation CHEST = ResourceLocation.withDefaultNamespace("chest");
    private static final ResourceLocation BOWL = ResourceLocation.withDefaultNamespace("bowl");

    /**
     * Sent at once when the screen opens, then once for each save, forgetting, what can't be read appearing and its being let go, and
     * not for what changes nothing (saving one already held, forgetting one that is not there). The client's menu takes what it is sent,
     * and only for its own block.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aScreenIsSentTheSavedPatternsWhenItOpensAndWhenTheyChange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(602_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            helper.assertTrue(fabricator.savePattern(STICK, 8) && fabricator.savePattern(BOWL, 8), "the patterns were refused");
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            // Not opened with openMenu: opening adds the player as a listener, which broadcasts at once, and the patterns are sent then,
            // before this test asks (as they are to a real player). The menu is the player's open one all the same.
            FabricatorMenu menu = new FabricatorMenu(1, player.getInventory(), fabricator);
            player.containerMenu = menu;
            FabricatorPatternsPayload first = menu.patternsUpdate();
            helper.assertTrue(first != null && first.pos().equals(pos) && first.recipes().equals(List.of(STICK, BOWL)) && first.unread() == 0,
                    "the screen should be sent both patterns as it opens: " + first);
            helper.assertTrue(menu.patternsUpdate() == null, "the same patterns were sent twice");
            // A save, once.
            helper.assertTrue(fabricator.savePattern(CHEST, 8), "the third pattern was refused");
            FabricatorPatternsPayload saved = menu.patternsUpdate();
            helper.assertTrue(saved != null && saved.recipes().equals(List.of(STICK, BOWL, CHEST)), "a save should be sent: " + saved);
            helper.assertTrue(menu.patternsUpdate() == null, "the save was sent twice");
            // What changes nothing is not sent.
            helper.assertTrue(fabricator.savePattern(CHEST, 8) && menu.patternsUpdate() == null, "saving one already held was sent as a change");
            helper.assertTrue(!fabricator.forgetPattern(ResourceLocation.withDefaultNamespace("furnace")) && menu.patternsUpdate() == null,
                    "forgetting one that is not there was sent as a change");
            // Forgetting, once.
            helper.assertTrue(fabricator.forgetPattern(STICK), "the pattern was not forgotten");
            FabricatorPatternsPayload forgot = menu.patternsUpdate();
            helper.assertTrue(forgot != null && forgot.recipes().equals(List.of(BOWL, CHEST)), "forgetting should be sent: " + forgot);
            helper.assertTrue(menu.patternsUpdate() == null, "forgetting was sent twice");
            // What can't be read is counted, in what is sent, and then let go.
            CompoundTag edited = fabricator.saveWithFullMetadata(registries);
            ListTag list = edited.getList("saved_patterns", Tag.TAG_COMPOUND);
            CompoundTag odd = new CompoundTag();
            odd.putString("recipe", "Not An Id!");
            list.add(odd);
            fabricator.loadCustomOnly(edited, registries);
            FabricatorPatternsPayload unread = menu.patternsUpdate();
            helper.assertTrue(unread != null && unread.recipes().equals(List.of(BOWL, CHEST)) && unread.unread() == 1, "one that can't be read should be counted: " + unread);
            helper.assertTrue(fabricator.clearUnreadSavedPatterns() == 1, "the one that can't be read was not let go");
            FabricatorPatternsPayload cleared = menu.patternsUpdate();
            helper.assertTrue(cleared != null && cleared.unread() == 0, "letting it go should be sent: " + cleared);
            helper.assertTrue(menu.patternsUpdate() == null, "letting it go was sent twice");
            // The client's menu takes what it is sent, and only for the block its screen is open on.
            helper.assertTrue(menu.patterns().isEmpty() && menu.unreadPatterns() == 0, "the menu held patterns before it was told any");
            helper.assertTrue(!new FabricatorPatternsPayload(pos.east(), List.of(CHEST), 3).apply(player) && menu.patterns().isEmpty(),
                    "patterns for another block changed this menu");
            helper.assertTrue(unread.apply(player) && menu.patterns().equals(List.of(BOWL, CHEST)) && menu.unreadPatterns() == 1,
                    "the menu should hold what it was sent: " + menu.patterns() + ", unread " + menu.unreadPatterns());
            player.closeContainer();
            helper.assertTrue(!unread.apply(player), "patterns were taken with no Fabricator screen open");
            level.removeBlock(pos, false);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
