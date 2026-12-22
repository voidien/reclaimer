package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.machines.ObtainabilityGameTests;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorData;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Diver in survival: its Remote Shell made at First Structure by a starter Drone, set down and climbed into, and its spare pieces. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DiverMadeGameTests {
    /** What a player at First Structure has reached, and nothing after it. */
    private static final Set<ResourceKey<Milestone>> REACHED =
            Set.of(Milestones.AWAKENING, Milestones.FIRST_DUST, Milestones.DIVERSIFIED, Milestones.FIRST_STRUCTURE);
    private static final BlockPos SPOT = new BlockPos(1_707_000, 300, 0);

    private DiverMadeGameTests() {}

    /**
     * Given nothing but dust: a starter Drone holds the shell's price as it is, with no pod. The shell is set down and climbed into with a
     * right-click, and the player's own body is a whole Diver on a Mk I core. The Drone stays beside it as it was, issued parts and all.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFirstStructurePlayersDiverIsAShellClimbedInto(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, SPOT, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, SPOT.getX() + 0.5, SPOT.getY(), SPOT.getZ() + 0.5);
            Inventory inventory = player.getInventory();
            IssuedParts.issueStarter(player);
            inventory.clearContent();
            ReplicatorData reached = ReplicatorData.EMPTY;
            for (ResourceKey<Milestone> milestone : REACHED) {
                reached = reached.withUnlocked(milestone);
            }
            Replicator.store(player, reached);

            BodyData drone = Bodies.data(player);
            inventory.setItem(0, new ItemStack(ModItems.DIVER_SUIT.get()));
            BodyRules.Check check = Bodies.installSection(player, "hull", 0);
            helper.assertTrue(check == BodyRules.Check.OTHER_FRAME && Bodies.data(player).equals(drone), "a Diver suit in a Drone's hull: " + check);
            inventory.clearContent();

            RecipeHolder<ReplicatorRecipe> shell = FirstMechGameTests.only(helper, player, ModItems.DIVER_SHELL.get());
            FirstMechGameTests.fill(player, shell.value().cost(), DustData.capacity(player));
            FirstMechGameTests.make(helper, player, shell);
            ItemStack folded = inventory.removeItemNoUpdate(TestPlayers.slotOf(inventory, ModItems.DIVER_SHELL.get()));
            inventory.selected = 0;
            inventory.setItem(0, folded);
            folded.use(player.level(), player, InteractionHand.MAIN_HAND);
            List<BodyHost> stood = FirstMechGameTests.shells(player);
            helper.assertTrue(stood.size() == 1 && inventory.getItem(0).isEmpty(), stood.size() + " shells were set down, and the hand holds " + inventory.getItem(0));
            UUID diver = stood.get(0).getUUID();
            // It stands some blocks ahead: fly up to it, and let it stand a few ticks.
            player.setPos(stood.get(0).position().add(2.0, 0.0, 0.0));
            player.setOldPosAndRot();
            helper.runAfterDelay(5, () -> {
                BodyHost standing = (BodyHost) player.serverLevel().getEntity(diver);
                standing.interact(player, InteractionHand.MAIN_HAND);
                var view = Bodies.view(player);
                helper.assertTrue(view.stats().size().equals(BuiltinBodies.DIVER_SIZE) && !Links.state(player).linked(),
                        "after the right-click the player's own body is a " + view.stats().size().location() + ", linked: " + Links.state(player).linked());
                helper.assertTrue(view.missing().isEmpty(), "the Diver is missing " + view.missing());
                helper.assertTrue(view.stats().coreTier() == 1, "it runs on a core of tier " + view.stats().coreTier());
                List<BodyHost> left = FirstMechGameTests.shells(player);
                helper.assertTrue(left.size() == 1, left.size() + " bodies stand beside the Diver");
                helper.assertTrue(Bodies.data(left.get(0)).equals(drone), "the Drone left is not as it was: " + Bodies.data(left.get(0)).sections());
                left.forEach(BodyHost::discard);
                player.setData(ModAttachments.LINK, LinkState.NONE);
                TestPlayers.remove(player);
                helper.succeed();
            });
        });
    }

    /** Each piece is a spare for a worn one: open by First Structure, for dust the Diver holds, and it goes in where the old one is. */
    @GameTest(template = "empty")
    public static void everyPieceOfADiverIsMadeAtFirstStructureAndReplacesAWornOne(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        try {
            Bodies.store(player, Bodies.preset(BuiltinBodies.DIVER));
            Map<String, Item> pieces = new LinkedHashMap<>();
            pieces.put("suit", ModItems.DIVER_SUIT.get());
            pieces.put("helmet", ModItems.DIVER_HELMET.get());
            pieces.put("left_arm", ModItems.DIVER_ARM.get());
            pieces.put("right_leg", ModItems.DIVER_LEG.get());
            pieces.put("left_tank", ModItems.DIVER_TANK.get());
            pieces.forEach((socket, item) -> {
                RecipeHolder<ReplicatorRecipe> recipe = FirstMechGameTests.only(helper, player, item);
                helper.assertTrue(REACHED.contains(recipe.value().milestone()), item + " opens at " + recipe.value().milestone().location());
                String error = ObtainabilityGameTests.craft(player, recipe);
                helper.assertTrue(error == null, item + ": " + error);
                BodyRules.Check check = Bodies.installSection(player, socket, TestPlayers.slotOf(player.getInventory(), item));
                helper.assertTrue(check == BodyRules.Check.OK, item + " in " + socket + " refused: " + check);
            });
            helper.assertTrue(Bodies.view(player).missing().isEmpty(), "missing " + Bodies.view(player).missing());
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
