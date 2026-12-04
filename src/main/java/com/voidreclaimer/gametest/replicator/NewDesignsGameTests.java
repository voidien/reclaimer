package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModRecipeTypes;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.NewDesigns;
import com.voidreclaimer.replicator.Replicator;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** New designs (docs/design/ui.md, "New designs"; {@code replicator/NewDesigns}): what a milestone unlocks is new until the screen shows it. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NewDesignsGameTests {
    private NewDesignsGameTests() {}

    /** Every way of unlocking marks the milestone's designs new, and only those; taking the milestone away takes them back. */
    @GameTest(template = "empty")
    public static void aMilestoneMarksItsDesignsNew(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 185_000.5, 80, 0.5);
        List<ResourceLocation> boot = designs(player, Milestones.AWAKENING);
        List<ResourceLocation> firstDust = designs(player, Milestones.FIRST_DUST);
        helper.assertFalse(boot.isEmpty() || firstDust.isEmpty(), "no designs to test with");
        helper.assertTrue(NewDesigns.of(player).recipes().containsAll(boot), "the boot's designs aren't new: " + NewDesigns.of(player));
        helper.assertTrue(firstDust.stream().noneMatch(NewDesigns.of(player)::has), "a locked design is new");

        Replicator.grant(player, Milestones.FIRST_DUST);
        helper.assertTrue(NewDesigns.of(player).recipes().containsAll(firstDust), "First Dust's designs aren't new: " + NewDesigns.of(player));
        helper.assertTrue(designs(player, Milestones.EXPANSION).stream().noneMatch(NewDesigns.of(player)::has), "another milestone's designs are new");

        Replicator.store(player, Replicator.data(player).withoutUnlocked(Milestones.FIRST_DUST));
        helper.assertTrue(firstDust.stream().noneMatch(NewDesigns.of(player)::has), "a revoked milestone's designs are still new");
        helper.assertTrue(NewDesigns.of(player).recipes().containsAll(boot), "revoking one milestone took another's");
        helper.succeed();
    }

    /** The rows the client says it showed lose their mark; the others keep it, and an id that wasn't new changes nothing. */
    @GameTest(template = "empty")
    public static void seenDesignsAreNewNoMore(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 190_000.5, 80, 0.5);
        List<ResourceLocation> boot = designs(player, Milestones.AWAKENING);
        helper.assertTrue(boot.size() > 1, "the boot has fewer than two designs: " + boot);
        NewDesigns.seen(player, List.of(boot.get(0), VoidReclaimer.id("no_such_design")));
        helper.assertFalse(NewDesigns.of(player).has(boot.get(0)), "a seen design is still new");
        helper.assertTrue(NewDesigns.of(player).recipes().containsAll(boot.subList(1, boot.size())), "an unseen design lost its mark");
        helper.assertFalse(NewDesigns.of(player).has(VoidReclaimer.id("no_such_design")), "an id that wasn't new became new");
        helper.succeed();
    }

    private static List<ResourceLocation> designs(ServerPlayer player, ResourceKey<Milestone> milestone) {
        return player.server.getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get()).stream()
                .filter(holder -> holder.value().milestone().equals(milestone)).map(holder -> holder.id()).sorted().toList();
    }
}
