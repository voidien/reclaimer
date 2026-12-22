package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.machines.ObtainabilityGameTests;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModRecipeTypes;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Diver in survival: made at First Structure by a Drone on its first core. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DiverMadeGameTests {
    /** What a player at First Structure has reached, and nothing after it. */
    private static final Set<ResourceKey<com.voidreclaimer.api.milestone.Milestone>> REACHED =
            Set.of(Milestones.AWAKENING, Milestones.FIRST_DUST, Milestones.DIVERSIFIED, Milestones.FIRST_STRUCTURE);

    private DiverMadeGameTests() {}

    /**
     * Every piece of the Diver and its shell, made by a starting Drone from recipes open by First Structure for dust it can hold, then
     * fitted on the Mk I core it came with. The old Drone stays beside the player as a shell.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aDroneAtFirstStructureMakesItselfADiverOnItsFirstCore(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_707_000, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            try {
                Bodies.store(player, Bodies.starter());
                float holds = DustData.capacity(player);
                Map<String, Item> pieces = new java.util.LinkedHashMap<>();
                pieces.put("suit", ModItems.DIVER_SUIT.get());
                pieces.put("helmet", ModItems.DIVER_HELMET.get());
                for (String side : List.of("left", "right")) {
                    pieces.put(side + "_arm", ModItems.DIVER_ARM.get());
                    pieces.put(side + "_leg", ModItems.DIVER_LEG.get());
                    pieces.put(side + "_tank", ModItems.DIVER_TANK.get());
                }
                List<Item> wanted = new ArrayList<>(pieces.values());
                wanted.add(ModItems.DIVER_SHELL.get());
                for (Item item : wanted) {
                    RecipeHolder<ReplicatorRecipe> recipe = player.server.getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get()).stream()
                            .filter(holder -> holder.value().makes(item)).findFirst().orElse(null);
                    helper.assertTrue(recipe != null, "nothing makes " + item);
                    helper.assertTrue(REACHED.contains(recipe.value().milestone()), item + " opens at " + recipe.value().milestone().location());
                    recipe.value().dustOnly().orElse(recipe.value().cost()).amounts().forEach((kind, amount) ->
                            helper.assertTrue(amount <= holds, item + " costs " + amount + " " + kind.getPath() + ", a starting Drone holds " + holds));
                    String error = ObtainabilityGameTests.craft(player, recipe);
                    helper.assertTrue(error == null, item + ": " + error);
                }
                player.getInventory().clearContent();
                for (Map.Entry<String, Item> piece : pieces.entrySet()) {
                    player.getInventory().items.set(0, new ItemStack(piece.getValue()));
                    // The suit goes where the Drone's hull is; the body is a Diver from then on.
                    String socket = piece.getKey().equals("suit") ? "hull" : piece.getKey();
                    BodyRules.Check check = Bodies.installSection(player, socket, 0);
                    helper.assertTrue(check == BodyRules.Check.OK, piece.getKey() + " refused: " + check);
                }
                var view = Bodies.view(player);
                helper.assertTrue(view.stats().size().equals(BuiltinBodies.DIVER_SIZE), "it is a " + view.stats().size().location());
                helper.assertTrue(view.missing().isEmpty(), "still missing " + view.missing());
                helper.assertTrue(view.stats().coreTier() == 1, "it runs on a core of tier " + view.stats().coreTier());
                List<BodyHost> left = player.serverLevel().getEntitiesOfClass(BodyHost.class, player.getBoundingBox().inflate(16.0),
                        host -> host.role() == HostRole.SHELL && player.getUUID().equals(host.owner()));
                helper.assertTrue(left.size() == 1 && Bodies.data(left.get(0)).section("hull").is(ModItems.DRONE_HULL.get()),
                        "the old Drone did not stay as a shell: " + left.size());
                left.forEach(net.minecraft.world.entity.Entity::discard);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }
}
