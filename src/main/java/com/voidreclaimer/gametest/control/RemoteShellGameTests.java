package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.machine.ConfigChoiceCondition;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Remote Shell items, which put remote control within reach in survival. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RemoteShellGameTests {
    private RemoteShellGameTests() {}

    private static List<BodyHost> shells(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(BodyHost.class, new AABB(player.blockPosition()).inflate(32.0));
    }

    private static void use(ServerPlayer player, Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        item.use(player.level(), player, InteractionHand.MAIN_HAND);
    }

    /**
     * A flying body never sneaks: Shift is its down thruster and its client clears the sneak. With thrust down held, a click on its own
     * shell scraps it and a Body Blueprint used in the air saves over its design, as a sneaking click and use do (known issue L22).
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aFlyingBodyHoldingThrustDownScrapsAShellAndSavesOverABlueprint(GameTestHelper helper) {
        BlockPos origin = new BlockPos(149_800, 80, 1_600);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            var down = com.voidreclaimer.flight.FlightInput.of(false, false, false, false, false, true);
            try {
                player.setShiftKeyDown(false);
                use(player, ModItems.MECH_SHELL.get());
                List<BodyHost> found = shells(player);
                helper.assertTrue(found.size() == 1, "found " + found.size() + " shells");
                BodyHost shell = found.get(0);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.setData(ModAttachments.FLIGHT_INPUT, down);
                boolean handUsable = shell.usedByHand(player);
                shell.interact(player, InteractionHand.MAIN_HAND);
                HostRole after = shell.role();
                // The Blueprint: saved from a Mech, the body loses a hand, and a use with thrust down saves the new body over it.
                Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                ItemStack paper = new ItemStack(ModItems.BODY_BLUEPRINT.get());
                com.voidreclaimer.body.Blueprints.save(player, paper);
                Bodies.store(player, com.voidreclaimer.body.BodyRules.removeSection(Bodies.view(player), "left_hand").body());
                player.setItemInHand(InteractionHand.MAIN_HAND, paper);
                paper.getItem().use(player.level(), player, InteractionHand.MAIN_HAND);
                var design = player.getMainHandItem().get(com.voidreclaimer.registry.ModDataComponents.BLUEPRINT.get());
                helper.assertTrue(handUsable, "thrust down held, a click on the player's own shell is not the hand's");
                helper.assertTrue(after == HostRole.WRECK, "thrust down held, a click did not scrap the shell: it is " + after);
                helper.assertTrue(design != null && design.differsFrom(Bodies.data(player)).isEmpty(),
                        "thrust down held, the Blueprint was not saved over: it differs in " + (design == null ? "everything" : design.differsFrom(Bodies.data(player))));
                helper.succeed();
            } finally {
                player.setData(ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
                shells(player).forEach(Entity::discard);
                player.setData(ModAttachments.LINK, LinkState.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aRemoteShellUnfoldsIntoItsBody(GameTestHelper helper) {
        BlockPos origin = new BlockPos(149_800, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            use(player, ModItems.MECH_SHELL.get());
            List<BodyHost> found = shells(player);
            helper.assertTrue(found.size() == 1, "found " + found.size() + " shells: " + found.stream().map(host -> host.role() + " of "
                    + (player.getUUID().equals(host.owner()) ? "the player" : String.valueOf(host.owner())) + " " + host.getUUID() + " at "
                    + host.blockPosition().toShortString() + ", " + host.tickCount + " ticks old").toList());
            BodyHost shell = found.get(0);
            helper.assertTrue(player.getMainHandItem().isEmpty(), "the item was not used up");
            helper.assertTrue(shell.role() == HostRole.SHELL && player.getUUID().equals(shell.owner()), "not the player's shell");
            Object worn = Bodies.chassis(level.registryAccess(), Bodies.data(shell));
            Object mech = Bodies.chassis(level.registryAccess(), Bodies.preset(BuiltinBodies.MECH));
            helper.assertTrue(worn.equals(mech), "it wears " + worn);
            helper.assertTrue(Links.state(player).known(shell.getUUID()).isPresent(), "not on the player's list");
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "it cannot be linked to");
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
            shells(player).forEach(Entity::discard);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A shell whose chassis is unknown, or declares no basic body, does not unfold and stays in the hand: it unfolded as a Drone before.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aShellOfAChassisWithNoBasicBodyStaysFolded(GameTestHelper helper) {
        BlockPos origin = new BlockPos(149_800, 80, 400);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            try {
                ItemStack shell = new ItemStack(ModItems.DRONE_SHELL.get());
                shell.set(com.voidreclaimer.registry.ModDataComponents.SHELL_BODY.get(),
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "no_such_chassis"));
                player.setItemInHand(InteractionHand.MAIN_HAND, shell);
                shell.getItem().use(player.level(), player, InteractionHand.MAIN_HAND);
                helper.assertTrue(shells(player).isEmpty(), "it unfolded into " + shells(player).size() + " shells");
                helper.assertTrue(player.getMainHandItem().is(ModItems.DRONE_SHELL.get()), "the shell was used up");
                Chassis tripod = tripod(player);
                Chassis bare = new Chassis(tripod.sizeClass(), tripod.coreSocket(), tripod.sockets(), tripod.name(), tripod.cockpit(),
                        tripod.walks(), tripod.halfOf(), tripod.trim(), java.util.Optional.empty());
                helper.assertTrue(Bodies.basic(bare) == null, "a chassis that declares no basic body still has one");
                helper.succeed();
            } finally {
                shells(player).forEach(Entity::discard);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * A shell of a datapack's chassis unfolds into the basic body its data declares (the test pack's tripod: its core section, two of
     * its three legs), with a Mk I core and a Mk I thruster on every mount that takes one (the owner's yes of 2026-11-06).
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aShellOfADatapackChassisUnfoldsIntoItsBasicBody(GameTestHelper helper) {
        BlockPos origin = new BlockPos(149_800, 80, 800);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            try {
                ItemStack shell = new ItemStack(ModItems.DRONE_SHELL.get());
                shell.set(com.voidreclaimer.registry.ModDataComponents.SHELL_BODY.get(),
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "tripod"));
                player.setItemInHand(InteractionHand.MAIN_HAND, shell);
                shell.getItem().use(player.level(), player, InteractionHand.MAIN_HAND);
                List<BodyHost> found = shells(player);
                helper.assertTrue(found.size() == 1, "it unfolded into " + found.size() + " shells");
                helper.assertTrue(player.getMainHandItem().isEmpty(), "the item was not used up");
                com.voidreclaimer.body.BodyData body = Bodies.data(found.get(0));
                Chassis worn = Bodies.chassis(player.registryAccess(), body);
                helper.assertTrue(worn.equals(tripod(player)), "it wears a body with core socket " + worn.coreSocket());
                helper.assertTrue(!body.section("body").isEmpty() && body.section("leg_1").is(ModItems.ROTOR_ARM.get())
                        && body.section("leg_2").is(ModItems.ROTOR_ARM.get()) && body.section("leg_3").isEmpty(), "its sections: " + body.sections());
                var modules = body.modules();
                helper.assertTrue(modules.size() == 3, "its modules: " + modules);
                helper.assertTrue(modules.getOrDefault(new com.voidreclaimer.body.BodyData.Mount("body", com.voidreclaimer.api.body.ModuleKind.CORE, 0),
                        ItemStack.EMPTY).is(ModItems.CORE_MK1.get()), "no Mk I core: " + modules);
                helper.assertTrue(modules.getOrDefault(new com.voidreclaimer.body.BodyData.Mount("leg_2", com.voidreclaimer.api.body.ModuleKind.THRUSTER, 0),
                        ItemStack.EMPTY).is(ModItems.THRUSTER_MK1.get()), "no thruster on the second leg: " + modules);
                helper.succeed();
            } finally {
                shells(player).forEach(Entity::discard);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * The Mech declares its basic body in its data, core and all (the owner's answer of 2026-11-11): it is the body the preset
     * command gives, its core is high enough for its own parts, and every limb that comes off goes back on. Under a Mk I core
     * its tier 2 limbs came off and stayed off, in a Mech shell too.
     */
    @GameTest(template = "empty")
    public static void theMechsBasicBodyIsInItsDataAndTakesItsLimbsBack(GameTestHelper helper) {
        net.minecraft.core.RegistryAccess access = helper.getLevel().registryAccess();
        Chassis mech = access.registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.CHASSIS).get(com.voidreclaimer.body.BuiltinBodies.MECH);
        com.voidreclaimer.body.BodyData declared = Bodies.basic(mech);
        helper.assertTrue(declared != null, "the Mech's data declares no basic body");
        ItemStack shell = new ItemStack(ModItems.MECH_SHELL.get());
        com.voidreclaimer.body.BodyData unfolded = com.voidreclaimer.link.RemoteShellItem.bodyOf(shell, access);
        com.voidreclaimer.body.BodyData preset = Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH);
        for (com.voidreclaimer.body.BodyData other : List.of(unfolded, preset)) {
            helper.assertTrue(declared.sections().keySet().equals(other.sections().keySet()),
                    "sections " + declared.sections().keySet() + " against " + other.sections().keySet());
            declared.sections().forEach((socket, stack) -> helper.assertTrue(ItemStack.matches(stack, other.section(socket)),
                    socket + " holds " + stack + " against " + other.section(socket)));
            helper.assertTrue(declared.modules().keySet().equals(other.modules().keySet()),
                    "modules " + declared.modules().keySet() + " against " + other.modules().keySet());
            declared.modules().forEach((mount, stack) -> helper.assertTrue(ItemStack.matches(stack, other.modules().get(mount)),
                    mount + " holds " + stack + " against " + other.modules().get(mount)));
        }
        com.voidreclaimer.body.BodyView view = Bodies.preview(declared, access);
        int limbs = 0;
        for (String socket : declared.sections().keySet()) {
            if (socket.equals(declared.coreSocket())) {
                continue;
            }
            ItemStack limb = declared.section(socket);
            com.voidreclaimer.body.BodyData without = com.voidreclaimer.body.BodyRules.removeSection(view, socket).body();
            com.voidreclaimer.body.BodyRules.Check check = com.voidreclaimer.body.BodyRules.canInstallSection(Bodies.preview(without, access), socket, limb);
            helper.assertTrue(check == com.voidreclaimer.body.BodyRules.Check.OK, socket + " came off and will not go back on: " + check);
            limbs++;
        }
        helper.assertTrue(limbs >= 15, "only " + limbs + " limbs were tried");
        helper.succeed();
    }

    /**
     * A datapack's Replicator recipe can give a shell of its own chassis: the result's {@code shell_body} component comes through
     * the job to the item in the hand, and that item unfolds into the chassis (the test pack's {@code replicator/tripod_shell}).
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aRecipeGivesAShellOfADatapackChassis(GameTestHelper helper) {
        BlockPos origin = new BlockPos(149_800, 80, 1_200);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            try {
                net.minecraft.resources.ResourceLocation tripod =
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "tripod");
                player.getInventory().clearContent();
                com.voidreclaimer.replicator.Replicator.store(player, com.voidreclaimer.replicator.Replicator.data(player)
                        .withUnlocked(com.voidreclaimer.replicator.Milestones.AWAKENING));
                player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(10, 0, 0, 0));
                helper.assertTrue(com.voidreclaimer.replicator.Replicator.queue(player,
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "replicator/tripod_shell"))
                        == com.voidreclaimer.replicator.ReplicatorLogic.QueueResult.QUEUED, "the shell recipe was not queued");
                var data = com.voidreclaimer.replicator.Replicator.data(player);
                var job = data.jobs().get(0);
                com.voidreclaimer.replicator.Replicator.store(player, data.withJobs(List.of(new com.voidreclaimer.replicator.ReplicatorJob(
                        job.recipe(), job.results(), job.paid(), job.items(), job.paidBy(), job.total() - 1, job.total()))));
                player.doTick();
                player.doTick();
                int slot = -1;
                for (int i = 0; i < player.getInventory().items.size(); i++) {
                    if (player.getInventory().items.get(i).is(ModItems.DRONE_SHELL.get())) {
                        slot = i;
                    }
                }
                helper.assertTrue(slot >= 0, "no shell was delivered");
                ItemStack shell = player.getInventory().removeItemNoUpdate(slot);
                helper.assertTrue(tripod.equals(shell.get(com.voidreclaimer.registry.ModDataComponents.SHELL_BODY.get())),
                        "the delivered shell is of " + shell.get(com.voidreclaimer.registry.ModDataComponents.SHELL_BODY.get()));
                player.setItemInHand(InteractionHand.MAIN_HAND, shell);
                shell.getItem().use(player.level(), player, InteractionHand.MAIN_HAND);
                List<BodyHost> found = shells(player);
                helper.assertTrue(found.size() == 1, "it unfolded into " + found.size() + " shells");
                Chassis worn = Bodies.chassis(player.registryAccess(), Bodies.data(found.get(0)));
                helper.assertTrue(worn.equals(tripod(player)), "it wears a body with core socket " + worn.coreSocket());
                helper.succeed();
            } finally {
                shells(player).forEach(Entity::discard);
                TestPlayers.remove(player);
            }
        });
    }

    private static Chassis tripod(ServerPlayer player) {
        return player.registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.CHASSIS)
                .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "tripod"));
    }

    /** One tick: the recipes are what make remote control reachable in survival. */
    @GameTest(template = "empty")
    public static void theSeatAndTheShellsCanBeMade(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        for (String name : List.of("uplink_seat", "drone_shell_parts", "mech_shell_parts", "ship_shell_parts", "shuttle_shell_parts", "colossus_shell_parts")) {
            helper.assertTrue(recipes.byKey(VoidReclaimer.id("replicator/" + name)).isPresent(), "no recipe for " + name);
        }
        helper.succeed();
    }

    /**
     * Its parts cost more than any body holds, so it is paid in real sections and a fee a Titan can hold, and a Core Mk IV for the second
     * core it unfolds with, on the neck.
     */
    @GameTest(template = "empty")
    public static void theTitanShellTakesTheCoreSectionsAndAFeeABodyCanHold(GameTestHelper helper) {
        var recipe = helper.getLevel().getServer().getRecipeManager().byKey(VoidReclaimer.id("replicator/titan_shell_parts"));
        helper.assertTrue(recipe.isPresent(), "no recipe for the Titan shell");
        var value = (com.voidreclaimer.replicator.ReplicatorRecipe) recipe.get().value();
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        player.getInventory().clearContent();
        com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.TITAN));
        for (var mount : List.copyOf(com.voidreclaimer.body.Bodies.data(player).modules().keySet())) {
            if (mount.kind() == com.voidreclaimer.api.body.ModuleKind.STORAGE) {
                com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.data(player).withModule(mount, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.STORAGE_MK2.get())));
            }
        }
        float capacity = com.voidreclaimer.dust.DustData.capacity(player);
        var dust = com.voidreclaimer.dust.DustData.of(0, 0, 0, 0);
        for (var cost : value.cost().amounts().entrySet()) {
            helper.assertTrue(cost.getValue() <= capacity, "a Titan can't hold the fee: " + cost);
            dust = dust.with(cost.getKey(), cost.getValue());
        }
        player.setData(com.voidreclaimer.registry.ModAttachments.DUST, dust);
        com.voidreclaimer.replicator.Replicator.store(player, com.voidreclaimer.replicator.Replicator.data(player).withUnlocked(value.milestone()));
        var id = VoidReclaimer.id("replicator/titan_shell_parts");
        helper.assertTrue(com.voidreclaimer.replicator.Replicator.queue(player, id) == com.voidreclaimer.replicator.ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "queued with no sections");
        player.getInventory().add(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.TITAN_SAUCER.get()));
        player.getInventory().add(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.TITAN_NECK.get()));
        player.getInventory().add(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.TITAN_BRIDGE.get()));
        helper.assertTrue(com.voidreclaimer.replicator.Replicator.queue(player, id) == com.voidreclaimer.replicator.ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "queued with no second core");
        player.getInventory().add(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.CORE_MK4.get()));
        helper.assertTrue(com.voidreclaimer.replicator.Replicator.queue(player, id) == com.voidreclaimer.replicator.ReplicatorLogic.QueueResult.QUEUED, "not queued with the sections, the core and the fee");
        helper.assertTrue(player.getInventory().isEmpty(), "the sections stayed");
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * A survival player in deep space with what the Titan shell's recipe asks but its second core: the fee in dust, its milestone and the three
     * sections, in a clear inventory.
     */
    private static ServerPlayer playerWithTheTitanSections(GameTestHelper helper) {
        var id = VoidReclaimer.id("replicator/titan_shell_parts");
        var value = (com.voidreclaimer.replicator.ReplicatorRecipe) helper.getLevel().getServer().getRecipeManager().byKey(id).orElseThrow().value();
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        player.getInventory().clearContent();
        var dust = com.voidreclaimer.dust.DustData.of(0, 0, 0, 0);
        for (var cost : value.cost().amounts().entrySet()) {
            dust = dust.with(cost.getKey(), cost.getValue());
        }
        player.setData(com.voidreclaimer.registry.ModAttachments.DUST, dust);
        com.voidreclaimer.replicator.Replicator.store(player, com.voidreclaimer.replicator.Replicator.data(player).withUnlocked(value.milestone()));
        player.getInventory().add(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.TITAN_SAUCER.get()));
        player.getInventory().add(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.TITAN_NECK.get()));
        player.getInventory().add(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.TITAN_BRIDGE.get()));
        return player;
    }

    /**
     * The extension point {@code #void_reclaimer:tier4_cores}: the second core is any item of the tag. The GameTest pack adds a clock to it, so a clock
     * pays it as a Core Mk IV does, and a Core Mk III, which is in no such tag, does not.
     */
    @GameTest(template = "empty")
    public static void theTitanShellsSecondCoreIsAnyItemOfTheTier4CoresTag(GameTestHelper helper) {
        var id = VoidReclaimer.id("replicator/titan_shell_parts");
        ServerPlayer player = playerWithTheTitanSections(helper);
        player.getInventory().add(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.CORE_MK3.get()));
        helper.assertTrue(com.voidreclaimer.replicator.Replicator.queue(player, id) == com.voidreclaimer.replicator.ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS,
                "a Core Mk III, in no tier 4 tag, paid the second core");
        player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CLOCK));
        helper.assertTrue(com.voidreclaimer.replicator.Replicator.queue(player, id) == com.voidreclaimer.replicator.ReplicatorLogic.QueueResult.QUEUED,
                "an item the tag was given by a pack did not pay the second core");
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * The tag's built-in members: the Core Mk IV, and the Solar Core Mk IV (the owner's answer of 2026-11-14, the CC track's list): a Solar Core Mk IV
     * pays the Titan shell's second core as a Core Mk IV does, and a Solar Core Mk III, a lesser core, does not.
     */
    @GameTest(template = "empty")
    public static void aSolarCoreMk4PaysTheTitanShellsSecondCore(GameTestHelper helper) {
        var id = VoidReclaimer.id("replicator/titan_shell_parts");
        ServerPlayer player = playerWithTheTitanSections(helper);
        player.getInventory().add(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.SOLAR_CORE_MK3.get()));
        helper.assertTrue(com.voidreclaimer.replicator.Replicator.queue(player, id) == com.voidreclaimer.replicator.ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS,
                "a Solar Core Mk III paid the second core");
        player.getInventory().add(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.SOLAR_CORE_MK4.get()));
        helper.assertTrue(com.voidreclaimer.replicator.Replicator.queue(player, id) == com.voidreclaimer.replicator.ReplicatorLogic.QueueResult.QUEUED,
                "a Solar Core Mk IV did not pay the second core");
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * A shell paid in dust alone costs at least what its parts cost at their dust-only prices, as {@code link.shellPrices} "parts"
     * says, so making one and scrapping it is no cheaper way to its parts: every section and module of the body it unfolds into,
     * each priced by its own Replicator recipe.
     */
    @GameTest(template = "empty")
    public static void aDustOnlyShellCostsAtLeastItsParts(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var access = helper.getLevel().registryAccess();
        List<String> under = new java.util.ArrayList<>();
        for (var shell : List.of(ModItems.DRONE_SHELL, ModItems.MECH_SHELL, ModItems.SHIP_SHELL, ModItems.SHUTTLE_SHELL, ModItems.COLOSSUS_SHELL)) {
            var recipe = (com.voidreclaimer.replicator.ReplicatorRecipe) recipes.byKey(VoidReclaimer.id("replicator/" + shell.getId().getPath() + "_parts"))
                    .orElseThrow().value();
            helper.assertTrue(recipe.inputs().isEmpty(), "the " + shell.getId().getPath() + " takes items");
            var body = com.voidreclaimer.link.RemoteShellItem.bodyOf(new ItemStack(shell.get()), access);
            helper.assertTrue(body != null, "no body in the " + shell.getId().getPath());
            List<ItemStack> parts = new java.util.ArrayList<>(body.sections().values());
            parts.addAll(body.modules().values());
            var total = new java.util.HashMap<net.minecraft.resources.ResourceLocation, Float>();
            for (ItemStack part : parts) {
                var id = VoidReclaimer.id("replicator/" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(part.getItem()).getPath());
                var own = recipes.byKey(id);
                helper.assertTrue(own.isPresent(), "no recipe " + id + " for a part of the " + shell.getId().getPath());
                var ownRecipe = (com.voidreclaimer.replicator.ReplicatorRecipe) own.get().value();
                float made = ownRecipe.results().getFirst().getCount();
                ownRecipe.dustOnly().orElse(ownRecipe.cost()).amounts().forEach((kind, amount) -> total.merge(kind, amount / made, Float::sum));
            }
            total.forEach((kind, amount) -> {
                if (recipe.cost().amounts().getOrDefault(kind, 0f) < amount) {
                    under.add(shell.getId().getPath() + " " + recipe.cost().amounts().getOrDefault(kind, 0f) + " " + kind.getPath() + ", its parts " + amount);
                }
            });
        }
        helper.assertTrue(under.isEmpty(), "under its parts: " + under);
        helper.succeed();
    }

    /** A Colossus shell rides a probe, as the Mech's and the Frigate's do (row n1119m-colossus-small); the Titan's is too big. */
    @GameTest(template = "empty")
    public static void aColossusShellRidesAProbe(GameTestHelper helper) {
        helper.assertTrue(new ItemStack(ModItems.COLOSSUS_SHELL.get()).is(com.voidreclaimer.registry.ModTags.PROBE_PAYLOADS), "a Colossus shell can't ride a probe");
        helper.assertFalse(new ItemStack(ModItems.TITAN_SHELL.get()).is(com.voidreclaimer.registry.ModTags.PROBE_PAYLOADS), "a Titan shell rides a probe");
        helper.succeed();
    }

    /** The extension point: one setting of a config choice keeps one set of recipes. */
    @GameTest(template = "empty")
    public static void theConfigKeepsOneSetOfShellPrices(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        for (String setting : List.of("cheap", "reduced", "premium")) {
            helper.assertTrue(recipes.byKey(VoidReclaimer.id("replicator/ship_shell_" + setting)).isEmpty(), "a second price for the ship shell: " + setting);
            helper.assertTrue(recipes.byKey(VoidReclaimer.id("replicator/shuttle_shell_" + setting)).isEmpty(), "a second price for the shuttle shell: " + setting);
            helper.assertTrue(recipes.byKey(VoidReclaimer.id("replicator/titan_shell_" + setting)).isEmpty(), "a second price for the titan shell: " + setting);
            helper.assertTrue(recipes.byKey(VoidReclaimer.id("replicator/colossus_shell_" + setting)).isEmpty(), "a second price for the colossus shell: " + setting);
        }
        helper.assertTrue(new ConfigChoiceCondition("shellPrices", "parts").test(null), "the default did not pass");
        helper.assertFalse(new ConfigChoiceCondition("shellPrices", "cheap").test(null), "another setting passed");
        helper.assertFalse(new ConfigChoiceCondition("noSuchChoice", "parts").test(null), "an unknown choice passed");
        helper.succeed();
    }
}
