package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModRecipeTypes;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorData;
import com.voidreclaimer.replicator.ReplicatorJob;
import com.voidreclaimer.replicator.ReplicatorLogic;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A player's first bigger body, from what an Expansion player has: its Remote Shell, set down and climbed into (shell-only-frames). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FirstMechGameTests {
    private static final BodyData.Mount HULL_STORAGE = new BodyData.Mount("hull", ModuleKind.STORAGE, 0);
    private static final BlockPos SPOT = new BlockPos(1_712_000, 300, 0);

    private FirstMechGameTests() {}

    /**
     * Every step on the way, with nothing given but dust: the starter Drone's store is too small for the Mech's shell, one Storage Mk I made
     * from dust alone makes room, the shell is paid, set down and climbed into with a right-click, and the player's own body is a Mech. The
     * Drone stays beside it, issued parts and all, in the shell list; linked to, it refuses the Mech's torso as any Drone does.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anExpansionPlayersFirstMechIsAShellClimbedInto(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, SPOT, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, SPOT.getX() + 0.5, SPOT.getY(), SPOT.getZ() + 0.5);
            Inventory inventory = player.getInventory();
            IssuedParts.issueStarter(player);
            inventory.clearContent();
            Replicator.store(player, ReplicatorData.EMPTY.withUnlocked(Milestones.AWAKENING).withUnlocked(Milestones.FIRST_DUST).withUnlocked(Milestones.EXPANSION));

            RecipeHolder<ReplicatorRecipe> shell = only(helper, player, ModItems.MECH_SHELL.get());
            float room = DustData.capacity(player);
            fill(player, shell.value().cost(), room);
            ReplicatorLogic.QueueResult queued = Replicator.queue(player, shell.id());
            helper.assertTrue(queued == ReplicatorLogic.QueueResult.NOT_ENOUGH_DUST, "the starter Drone holds " + room + " of each dust, and the shell was " + queued);

            RecipeHolder<ReplicatorRecipe> pod = only(helper, player, ModItems.STORAGE_MK1.get());
            make(helper, player, pod);
            helper.assertTrue(Bodies.installModule(player, HULL_STORAGE, slotOf(inventory, ModItems.STORAGE_MK1.get())) == BodyRules.Check.OK, "the starter hull refused the pod");
            fill(player, shell.value().cost(), DustData.capacity(player));
            make(helper, player, shell);
            helper.assertTrue(DustData.capacity(player) > room, "the pod gave no room");

            BodyData drone = Bodies.data(player);
            inventory.selected = 0;
            ItemStack folded = inventory.removeItemNoUpdate(slotOf(inventory, ModItems.MECH_SHELL.get()));
            inventory.setItem(0, folded);
            folded.use(player.level(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(inventory.getItem(0).isEmpty(), "the shell item is still in the hand");
            List<BodyHost> stood = shells(player);
            helper.assertTrue(stood.size() == 1, stood.size() + " shells were set down");
            UUID mech = stood.get(0).getUUID();
            // It stands some blocks ahead: fly up to it, and let it stand a few ticks.
            player.setPos(stood.get(0).position().add(2.0, 0.0, 0.0));
            player.setOldPosAndRot();
            helper.runAfterDelay(5, () -> {
                BodyHost standing = (BodyHost) player.serverLevel().getEntity(mech);
                standing.interact(player, InteractionHand.MAIN_HAND);
                helper.assertTrue(Bodies.stats(player).size().equals(BuiltinBodies.MECH_SIZE) && !Links.state(player).linked(),
                        "after the right-click the player's own body is a " + Bodies.stats(player).size() + ", linked: " + Links.state(player).linked());
                List<BodyHost> left = shells(player);
                helper.assertTrue(left.size() == 1, left.size() + " bodies stand beside the Mech");
                BodyHost old = left.get(0);
                helper.assertTrue(Bodies.data(old).equals(drone) && IssuedParts.issued(Bodies.data(old).core()), "the Drone left is not as it was: " + Bodies.data(old).sections());
                helper.assertTrue(Links.state(player).known(old.getUUID()).filter(known -> !known.gone()).isPresent(), "the shell list doesn't know the old Drone");

                UUID id = old.getUUID();
                helper.assertTrue(Links.link(player, old) == Links.Result.LINKED, "no link to the old Drone");
                inventory.setItem(0, new ItemStack(ModItems.MECH_TORSO.get()));
                BodyRules.Check check = Bodies.installSection(player, "hull", 0);
                helper.assertTrue(check == BodyRules.Check.OTHER_FRAME, "a Mech torso on a linked Drone shell: " + check);
                helper.assertTrue(Links.wake(player) == Links.Result.WOKEN && Bodies.stats(player).size().equals(BuiltinBodies.MECH_SIZE), "no wake back in the Mech");

                shells(player).forEach(BodyHost::discard);
                player.setData(ModAttachments.LINK, LinkState.NONE);
                TestPlayers.remove(player);
                helper.succeed();
            });
        });
    }

    private static List<BodyHost> shells(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(BodyHost.class, player.getBoundingBox().inflate(24.0),
                host -> !host.isRemoved() && host.role() == HostRole.SHELL && player.getUUID().equals(host.owner()));
    }

    /** The one recipe the server has that makes {@code item} alone. */
    private static RecipeHolder<ReplicatorRecipe> only(GameTestHelper helper, ServerPlayer player, Item item) {
        List<RecipeHolder<ReplicatorRecipe>> found = player.server.getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get()).stream()
                .filter(holder -> holder.value().result().is(item) && holder.value().totalCount() == 1).toList();
        helper.assertTrue(found.size() == 1, found.size() + " recipes make " + item);
        return found.get(0);
    }

    /** Gives {@code player} the dust of {@code cost}, no more of a kind than {@code room}. */
    private static void fill(ServerPlayer player, DustCost cost, float room) {
        DustData dust = DustData.of(0, 0, 0, 0);
        for (var entry : cost.amounts().entrySet()) {
            dust = dust.with(entry.getKey(), Math.min(entry.getValue(), room));
        }
        player.setData(ModAttachments.DUST, dust);
    }

    /** Queues {@code recipe} for dust alone, as Replicate does with Shift held, and runs the job to its end. */
    private static void make(GameTestHelper helper, ServerPlayer player, RecipeHolder<ReplicatorRecipe> recipe) {
        ReplicatorLogic.QueueResult queued = Replicator.queueDustAlone(player, recipe.id());
        helper.assertTrue(queued == ReplicatorLogic.QueueResult.QUEUED, recipe.id() + " was not queued with " + player.getData(ModAttachments.DUST) + ": " + queued);
        ReplicatorJob job = Replicator.data(player).jobs().get(0);
        Replicator.store(player, Replicator.data(player).withJobs(List.of(job.withProgress(job.total() - 1))));
        player.doTick();
        player.doTick();
        Replicator.collect(player);
        Item made = recipe.value().result().getItem();
        helper.assertTrue(player.getInventory().countItem(made) == 1, "the finished job did not deliver " + made);
    }

    private static int slotOf(Inventory inventory, Item item) {
        return TestPlayers.slotOf(inventory, item);
    }
}
