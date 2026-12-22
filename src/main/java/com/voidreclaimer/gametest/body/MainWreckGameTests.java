package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.control.LinkOutboxGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The main body destroyed: it stays as a wreck with all it had, and the player goes on in a new starter body. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MainWreckGameTests {
    private MainWreckGameTests() {}

    private static void destroy(ServerPlayer player, ServerLevel level) {
        // Vanilla leaves a player invulnerable until the client says it has changed dimension, and a test player never says so.
        player.hasChangedDimension();
        player.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
    }

    private static int count(ListTag items, Item item, HolderLookup.Provider registries) {
        int count = 0;
        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = ItemStack.parseOptional(registries, items.getCompound(i));
            count += stack.is(item) ? stack.getCount() : 0;
        }
        return count;
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDestroyedMainBodyLeavesAWreckWithAllItHad(GameTestHelper helper) {
        BlockPos origin = new BlockPos(97_600, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.COLOSSUS));
            int sections = Bodies.data(player).sections().size();
            player.getInventory().setItem(3, new ItemStack(Items.IRON_INGOT, 5));
            player.getInventory().armor.set(0, new ItemStack(Items.IRON_BOOTS));
            player.getInventory().offhand.set(0, new ItemStack(Items.SHIELD));
            var told = TestPlayers.record(player, com.voidreclaimer.network.DeathShellsPayload.TYPE);
            destroy(player, space);
            TestPlayers.stopRecording(player);
            // The death screen's line is the backup line: something came back (n1118g-bh-death-line).
            helper.assertTrue(told.count(com.voidreclaimer.network.DeathShellsPayload.class) == 1 && !told.lastSent(com.voidreclaimer.network.DeathShellsPayload.class).nothingCameBack(),
                    "a death that left a wreck told the screen " + told);
            UUID id = TestEventListeners.WRECKS.remove(player.getUUID());
            helper.assertTrue(id != null, "no event said a body was wrecked");
            helper.assertTrue(space.getEntity(id) instanceof BodyHost, "no wreck where the body died");
            BodyHost wreck = (BodyHost) space.getEntity(id);
            helper.assertTrue(wreck.role() == HostRole.WRECK, "it is a " + wreck.role());
            helper.assertTrue(player.getUUID().equals(wreck.owner()), "it has no owner");
            HolderLookup.Provider registries = player.registryAccess();
            helper.assertTrue(count(wreck.items(), Items.IRON_INGOT, registries) == 5, "the ingots are not in the wreck");
            helper.assertTrue(count(wreck.items(), Items.IRON_BOOTS, registries) == 1, "the boots are not in the wreck");
            helper.assertTrue(count(wreck.items(), Items.SHIELD, registries) == 1, "the shield is not in the wreck");
            helper.assertTrue(wreck.items().size() >= sections + 3, "the sections are not in the wreck: " + wreck.items().size() + " stacks");
            // The death screen's line on the way back: the wreck's stacks and the new body's (n1123e-death-trips).
            var screen = told.lastSent(com.voidreclaimer.network.DeathShellsPayload.class);
            helper.assertTrue(screen.wreckStacks() == wreck.items().size(),
                    "the screen was told the wreck holds " + screen.wreckStacks() + " stacks, and it holds " + wreck.items().size());
            helper.assertTrue(screen.carryStacks() == 18, "the screen was told the new Drone carries " + screen.carryStacks() + " stacks, not its 18");
            helper.assertTrue(player.getInventory().isEmpty(), "the player still has items");
            helper.assertTrue(Bodies.data(player).equals(Bodies.starter(com.voidreclaimer.body.IssuedParts.current(player))), "the player is not in a new starter body");
            helper.assertTrue(player.isDeadOrDying(), "the player is not dead");
            LinkState state = Links.state(player);
            helper.assertTrue(state.outbox(id).isPresent(), "the body is not in the outbox");
            helper.assertTrue(state.known(id).filter(LinkState.KnownShell::wrecked).isPresent(), "the wreck is not on the list");
            helper.assertTrue(space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(32.0)).isEmpty(), "items fell on the floor");
            wreck.discard();
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * Dying in a new starter body leaves no free parts: its issued parts stay out of the wreck, installed or carried, while a thruster the
     * player made goes in as before. Without this every death would leave a set of Drone parts to loot (i047).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWreckLeavesOutTheStarterBodysIssuedParts(GameTestHelper helper) {
        BlockPos origin = new BlockPos(222_000, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.starter());
            helper.assertTrue(Bodies.data(player).sections().values().stream().allMatch(IssuedParts::issued), "a starter section is not issued");
            player.getInventory().setItem(0, new ItemStack(ModItems.THRUSTER_MK1.get()));
            player.getInventory().setItem(1, IssuedParts.issue(new ItemStack(ModItems.THRUSTER_MK1.get()), 0));
            player.getInventory().setItem(2, new ItemStack(Items.IRON_INGOT, 4));
            destroy(player, space);
            UUID id = TestEventListeners.WRECKS.remove(player.getUUID());
            helper.assertTrue(id != null && space.getEntity(id) instanceof BodyHost, "no wreck where the body died");
            BodyHost wreck = (BodyHost) space.getEntity(id);
            HolderLookup.Provider registries = player.registryAccess();
            ListTag items = wreck.items();
            for (int i = 0; i < items.size(); i++) {
                ItemStack stack = ItemStack.parseOptional(registries, items.getCompound(i));
                helper.assertFalse(IssuedParts.issued(stack), "the wreck kept an issued " + stack.getHoverName().getString());
            }
            helper.assertTrue(count(items, ModItems.THRUSTER_MK1.get(), registries) == 1, "the wreck has "
                    + count(items, ModItems.THRUSTER_MK1.get(), registries) + " thrusters, not the one the player made");
            helper.assertTrue(count(items, ModItems.CORE_MK1.get(), registries) == 0, "the wreck kept the starter core");
            helper.assertTrue(count(items, Items.IRON_INGOT, registries) == 4, "the ingots are not in the wreck");
            helper.assertTrue(Bodies.data(player).equals(Bodies.starter(com.voidreclaimer.body.IssuedParts.current(player))), "the player is not in a new starter body");
            wreck.discard();
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A shell's wreck keeps issued parts: only the main body's death leaves them out, so scrapping a shell built from them gives them back. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShellsWreckKeepsItsIssuedParts(GameTestHelper helper) {
        BlockPos origin = new BlockPos(222_400, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 6.0), HostRole.SHELL, Bodies.starter(), player.getUUID());
            shell.hurt(space.damageSources().genericKill(), Float.MAX_VALUE);
            helper.assertTrue(shell.role() == HostRole.WRECK, "the shell is a " + shell.role());
            HolderLookup.Provider registries = player.registryAccess();
            helper.assertTrue(count(shell.items(), ModItems.CORE_MK1.get(), registries) == 1, "the shell's wreck lost its issued core");
            helper.assertTrue(count(shell.items(), ModItems.DRONE_HULL.get(), registries) == 1, "the shell's wreck lost its issued hull");
            shell.discard();
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** Ruined Earth's void kills whatever falls in, and the wreck of a body that fell must not go the same way, or everything is lost for good. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBodyLostInTheVoidLeavesAWreckTheVoidCannotTake(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
        BlockPos spot = new BlockPos(50_000, earth.getMinBuildHeight() - 80, 50_000);
        TestAreas.inEntityTickingArea(helper, earth, spot, 0, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 98_900.5, 300, 0.5);
            player.teleportTo(earth, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0f, 0f);
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
            destroy(player, earth);
            UUID id = TestEventListeners.WRECKS.remove(player.getUUID());
            helper.assertTrue(id != null && earth.getEntity(id) instanceof BodyHost, "no wreck");
            BodyHost wreck = (BodyHost) earth.getEntity(id);
            helper.assertTrue(wreck.getY() >= earth.getMinBuildHeight(), "the wreck is at " + wreck.getY() + ", below the world");
            helper.runAfterDelay(60, () -> {
                helper.assertFalse(wreck.isRemoved(), "the void took the wreck");
                helper.assertTrue(wreck.role() == HostRole.WRECK, "it is a " + wreck.role());
                helper.assertTrue(count(wreck.items(), Items.DIAMOND, player.registryAccess()) == 7, "the diamonds went");
                wreck.discard();
                player.setData(ModAttachments.LINK, LinkState.NONE);
                TestPlayers.remove(player);
                helper.succeed();
            });
        });
    }

    /** A crafting grid is carried too: a dead player's closing menu must not throw it on the floor. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void whatIsInACraftingGridGoesInTheWreck(GameTestHelper helper) {
        BlockPos origin = new BlockPos(99_000, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, who) -> new net.minecraft.world.inventory.CraftingMenu(id, inventory, net.minecraft.world.inventory.ContainerLevelAccess.create(space, origin)),
                    net.minecraft.network.chat.Component.empty()));
            player.containerMenu.getSlot(1).set(new ItemStack(Items.DIAMOND, 3));
            destroy(player, space);
            UUID id = TestEventListeners.WRECKS.remove(player.getUUID());
            BodyHost wreck = (BodyHost) space.getEntity(id);
            helper.assertTrue(count(wreck.items(), Items.DIAMOND, player.registryAccess()) == 3, "the diamonds are not in the wreck");
            wreck.discard();
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** The marker stays when the player arrives, follows the wreck as it drifts, and goes when the wreck has been emptied. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWreckDriftsAndItsMarkerStaysUntilItIsEmptied(GameTestHelper helper) {
        BlockPos origin = new BlockPos(98_400, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            destroy(player, space);
            UUID id = TestEventListeners.WRECKS.remove(player.getUUID());
            BodyHost wreck = (BodyHost) space.getEntity(id);
            var start = wreck.position();
            ServerPlayer back = space.getServer().getPlayerList().respawn(player, false, net.minecraft.world.entity.Entity.RemovalReason.KILLED);
            back.teleportTo(space, start.x, start.y, start.z, 0f, 0f);
            helper.runAfterDelay(45, () -> {
                back.tickCount += 20 - back.tickCount % 20;
                back.doTick();
                helper.assertTrue(wreck.position().distanceTo(start) > 0.3, "the wreck stayed at " + wreck.position());
                helper.assertTrue(wreck.position().distanceTo(start) < 3.0, "the wreck flew off to " + wreck.position());
                var marker = back.getData(ModAttachments.DEATH_MARKER);
                helper.assertTrue(marker.wreck().filter(id::equals).isPresent(), "arriving cleared the marker of a full wreck");
                while (!wreck.isRemoved()) {
                    back.getInventory().clearContent();
                    wreck.interact(back, net.minecraft.world.InteractionHand.MAIN_HAND);
                }
                helper.assertTrue(back.getData(ModAttachments.DEATH_MARKER).pos().isEmpty(), "an emptied wreck kept its marker");
                back.setData(ModAttachments.LINK, LinkState.NONE);
                TestPlayers.remove(back);
                helper.succeed();
            });
        });
    }

    /** The death screen's shell card: the player respawns in a new body and is linked to the shell at once, so that body is there to come back to. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPlayerWakesInTheShellTheyChose(GameTestHelper helper) {
        // In the network's range of the spawn, where the player wakes: 600 blocks of the seat range's 1,024.
        BlockPos origin = new BlockPos(600, 64, 0);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 6.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.MECH), player.getUUID());
            UUID id = shell.getUUID();
            destroy(player, space);
            TestEventListeners.WRECKS.remove(player.getUUID());
            Links.chooseWake(player, java.util.Optional.of(UUID.randomUUID()));
            Links.chooseWake(player, java.util.Optional.of(id));
            ServerPlayer back = space.getServer().getPlayerList().respawn(player, false, net.minecraft.world.entity.Entity.RemovalReason.KILLED);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(back).linked(), "not linked"))
                    .thenExecute(() -> {
                        helper.assertTrue(Links.state(back).link().filter(link -> link.shell().equals(id)).isPresent(), "linked to the wrong shell");
                        helper.assertTrue(Bodies.data(back).equals(Bodies.preset(BuiltinBodies.MECH)), "the player is not wearing the shell");
                        helper.assertTrue(Links.wake(back) == Links.Result.WOKEN, "no body to come back to");
                        helper.assertTrue(Bodies.data(back).equals(Bodies.starter(com.voidreclaimer.body.IssuedParts.current(back))), "the body to come back to is not the new Drone");
                        back.setData(ModAttachments.LINK, LinkState.NONE);
                        TestPlayers.remove(back);
                    })
                    .thenSucceed();
        });
    }

    /**
     * The death screen's shell card is a link like any other: a shell out of the network's range from where the player wakes stays where
     * it is, and the player stays in the new Drone, or dying would be a free trip to any shell (i047). The screen says so first: it reads
     * each shell's reach from the spawn, where the new body wakes, not from where the old one died, so the shell beside the wreck is listed
     * out of range (dim, and it can't be chosen), and one beside the spawn ready, each still measured from the death spot.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShellOutOfRangeIsNotWokenInFromTheDeathScreen(GameTestHelper helper) {
        BlockPos origin = new BlockPos(223_000, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 6.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.MECH), player.getUUID());
            UUID id = shell.getUUID();
            destroy(player, space);
            TestEventListeners.WRECKS.remove(player.getUUID());
            UUID home = new UUID(0xDEA7L, 1L);
            LinkState.Place besideSpawn = new LinkState.Place(space.dimension(), com.voidreclaimer.space.SpawnHandler.spawnPosition().add(4.0, 0.0, 0.0), 0f, 0f);
            player.setData(ModAttachments.LINK, Links.state(player).withKnown(new LinkState.KnownShell(home, 0L, besideSpawn, false, false)));
            java.util.List<com.voidreclaimer.link.ShellRow> offered = Links.deathRows(player);
            var near = offered.stream().filter(row -> row.shell().equals(id)).findFirst();
            var atSpawn = offered.stream().filter(row -> row.shell().equals(home)).findFirst();
            helper.assertTrue(near.isPresent() && !near.get().ready() && near.get().distance() < 10.0,
                    "the death screen offers the shell beside the wreck as ready, though the spawn can't reach it, or measures it from the spawn: " + offered);
            helper.assertTrue(atSpawn.isPresent() && atSpawn.get().ready(), "the death screen does not offer the shell beside the spawn as ready: " + offered);
            player.setData(ModAttachments.LINK, Links.state(player).withoutKnown(home));
            Links.chooseWake(player, java.util.Optional.of(id));
            ServerPlayer back = space.getServer().getPlayerList().respawn(player, false, net.minecraft.world.entity.Entity.RemovalReason.KILLED);
            helper.runAfterDelay(20, () -> {
                helper.assertFalse(Links.state(back).linked(), "woke in a shell 223,000 blocks from the spawn");
                helper.assertTrue(Bodies.data(back).equals(Bodies.starter(com.voidreclaimer.body.IssuedParts.current(back))), "the player is not in the new Drone");
                helper.assertTrue(shell.role() == HostRole.SHELL && !shell.isRemoved(), "the shell did not stay where it was");
                shell.discard();
                back.setData(ModAttachments.LINK, LinkState.NONE);
                TestPlayers.remove(back);
                helper.succeed();
            });
        });
    }

    /** With the game rule that keeps inventories, nothing is left behind. Its own batch: the rule is the whole server's. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "keep_inventory")
    public static void keepingInventoriesLeavesNoWreck(GameTestHelper helper) {
        BlockPos origin = new BlockPos(98_000, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.COLOSSUS));
            var body = Bodies.data(player);
            GameRules.BooleanValue rule = space.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
            rule.set(true, space.getServer());
            try {
                destroy(player, space);
            } finally {
                rule.set(false, space.getServer());
            }
            helper.assertTrue(TestEventListeners.WRECKS.remove(player.getUUID()) == null, "a wreck was left");
            helper.assertTrue(Bodies.data(player).equals(body), "the body was lost");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A part from an old starter body doesn't fit the next one (the owner's choice, 2026-11-07): starter parts put away in a chest before a
     * death would otherwise make a set at every death. Each new starter body is issued under the next number. A part made, or one from the
     * body the player is in now, still fits, and a part marked before the number reads as issue 0.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPartFromAnOldBodyNoLongerFits(GameTestHelper helper) {
        BlockPos origin = new BlockPos(222_200, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.starter());
            int first = IssuedParts.current(player);
            ItemStack stashed = IssuedParts.issue(new ItemStack(ModItems.THRUSTER_MK1.get()), first);
            destroy(player, space);
            UUID id = TestEventListeners.WRECKS.remove(player.getUUID());
            helper.assertTrue(IssuedParts.current(player) == first + 1, "the new body is issue " + IssuedParts.current(player) + ", not " + (first + 1));
            helper.assertTrue(Bodies.data(player).sections().values().stream().allMatch(stack -> IssuedParts.fits(player, stack)),
                    "the new body's own parts don't fit it");

            BodyData.Mount free = new BodyData.Mount("rotor_front_right", ModuleKind.THRUSTER, 0);
            player.getInventory().setItem(0, stashed);
            helper.assertTrue(Bodies.installModule(player, free, 0) == BodyRules.Check.OLD_ISSUE, "a thruster from the old body went on");
            helper.assertTrue(Bodies.data(player).module(free).isEmpty() && player.getInventory().getItem(0).getCount() == 1,
                    "the refused thruster left the inventory");
            player.getInventory().setItem(1, new ItemStack(ModItems.THRUSTER_MK1.get()));
            helper.assertTrue(Bodies.installModule(player, free, 1) == BodyRules.Check.OK, "a made thruster did not go on");
            BodyData.Mount own = new BodyData.Mount("rotor_front_left", ModuleKind.THRUSTER, 0);
            helper.assertTrue(Bodies.removeModule(player, own) == BodyRules.Check.OK, "the new body's thruster did not come off");
            int back = TestPlayers.slotOf(player.getInventory(), ModItems.THRUSTER_MK1.get(), stack -> IssuedParts.fits(player, stack) && IssuedParts.issued(stack));
            helper.assertTrue(back >= 0 && Bodies.installModule(player, own, back) == BodyRules.Check.OK, "the new body's own thruster did not go back on");

            // Saved before the number, the mark was an empty compound: a stack saved so reads as issued under number 0.
            net.minecraft.nbt.CompoundTag saved = new net.minecraft.nbt.CompoundTag();
            saved.putString("id", "void_reclaimer:thruster_mk1");
            saved.putInt("count", 1);
            net.minecraft.nbt.CompoundTag components = new net.minecraft.nbt.CompoundTag();
            components.put("void_reclaimer:issued", new net.minecraft.nbt.CompoundTag());
            saved.put("components", components);
            ItemStack old = ItemStack.parseOptional(player.registryAccess(), saved);
            helper.assertTrue(old.is(ModItems.THRUSTER_MK1.get()) && Integer.valueOf(0).equals(old.get(ModDataComponents.ISSUED.get())),
                    "an old mark read as " + old.get(ModDataComponents.ISSUED.get()));

            if (id != null && space.getEntity(id) != null) {
                space.getEntity(id).discard();
            }
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A starter part fits only the main body: a shell refuses it, or swapping one onto a shell would free the shell's own part, unmarked,
     * before each death (the owner's choice, 2026-11-07). Back in the main body, the same part goes on.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aStarterPartFitsOnlyTheMainBody(GameTestHelper helper) {
        BlockPos origin = new BlockPos(222_432, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.starter());
            BodyHost shell = BodyHost.spawn(player.serverLevel(), player.position().add(new net.minecraft.world.phys.Vec3(0.0, 0.0, 4.0)), HostRole.SHELL,
                    Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            UUID id = shell.getUUID();
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            BodyData.Mount mount = new BodyData.Mount("rotor_front_right", ModuleKind.THRUSTER, 0);
            ItemStack shellsOwn = Bodies.data(player).module(mount).copy();
            player.getInventory().setItem(0, IssuedParts.issue(new ItemStack(ModItems.THRUSTER_MK1.get()), IssuedParts.current(player)));
            helper.assertTrue(Bodies.installModule(player, mount, 0) == BodyRules.Check.NOT_MAIN_BODY, "a starter thruster went onto a shell");
            helper.assertTrue(ItemStack.matches(Bodies.data(player).module(mount), shellsOwn) && player.getInventory().getItem(0).getCount() == 1,
                    "the refused swap changed the shell or the inventory");
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
            BodyData.Mount free = new BodyData.Mount("rotor_front_right", ModuleKind.THRUSTER, 0);
            helper.assertTrue(Bodies.data(player).module(free).isEmpty(), "the main body's free mount is taken");
            // A link swaps the whole inventory with the body, so the main body's own starter thruster is handed to it here.
            player.getInventory().setItem(0, IssuedParts.issue(new ItemStack(ModItems.THRUSTER_MK1.get()), IssuedParts.current(player)));
            helper.assertTrue(Bodies.installModule(player, free, 0) == BodyRules.Check.OK, "the starter thruster did not go on the main body");
            LinkOutboxGameTests.finish(helper, player, player.serverLevel(), id);
        });
    }

    /**
     * {@code debug issued <player>}: a player given a new starter body reads every part of it as issued under this issue, and an inventory
     * holding a part of this issue, one of an older issue and a made one reads two issued, one of each.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theDebugIssuedCountsABodysAndAnInventorysIssuedParts(GameTestHelper helper) {
        BlockPos origin = new BlockPos(222_800, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            IssuedParts.issueStarter(player);
            int current = IssuedParts.current(player);
            BodyData body = Bodies.data(player);
            int parts = body.sections().size() + body.modules().size();
            player.getInventory().clearContent();
            player.getInventory().setItem(0, IssuedParts.issue(new ItemStack(ModItems.THRUSTER_MK1.get()), current));
            player.getInventory().setItem(1, IssuedParts.issue(new ItemStack(ModItems.THRUSTER_MK1.get()), current - 1));
            player.getInventory().setItem(2, new ItemStack(ModItems.THRUSTER_MK1.get()));
            String said = String.join("\n", AeronauticsGameTests.command(player.getServer(), player.serverLevel(), origin,
                    "void_reclaimer debug issued " + player.getScoreboardName()));
            for (String part : java.util.List.of("is on starter issue " + current + ", in the main body",
                    "In the body: " + parts + " issued (" + parts + " of this issue, 0 of another)",
                    "In the inventory: 2 issued (1 of this issue, 1 of another)")) {
                helper.assertTrue(said.contains(part), "debug issued did not say \"" + part + "\": " + said);
            }
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
