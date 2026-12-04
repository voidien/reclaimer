package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyInventoryMenu;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.debug.ItemCensus;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.BodySnapshot;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Remote control: the move between bodies. Uses ticking chunks, because a shell has to be found by id once it is back. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LinkSwapGameTests {
    /** Along z from a spot at z 0, so a shell stays in the chunk the test waited for: entity lookups see nothing in a chunk still waiting. */
    private static final Vec3 AWAY = new Vec3(0.0, 0.0, 4.0);

    /** A test pack recipe that takes items as well as dust (3 iron, a plank and 5 metallic). */
    private static final net.minecraft.resources.ResourceLocation ITEMS_TOO =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "replicator/items_too");

    private LinkSwapGameTests() {}

    /** A player in a Mech and their Ship shell a few blocks off, each holding something of its own. */
    private static void withShell(GameTestHelper helper, BlockPos origin, BiConsumer<ServerPlayer, BodyHost> test) {
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            UUID id = null;
            try {
                LinkGameTests.kit(player, Bodies.preset(BuiltinBodies.SHIP, true), Items.EMERALD, 2, MobEffects.LUCK, origin);
                BodySnapshot inShell = BodySnapshot.take(player);
                BodyHost shell = BodyHost.spawn(space, player.position().add(AWAY), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
                id = shell.getUUID();
                inShell.applyTo(shell);
                LinkGameTests.kitOne(player, Bodies.preset(BuiltinBodies.MECH));
                test.accept(player, shell);
            } finally {
                // By id: a move leaves a new entity in the shell's place, and the world persists between runs.
                if (id != null && space.getEntity(id) != null) {
                    space.getEntity(id).discard();
                }
                TestPlayers.remove(helper.getLevel().getServer().getPlayerList().getPlayer(player.getUUID()));
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLinkAndAWakeSwapTheBodiesAndNothingIsLost(GameTestHelper helper) {
        withShell(helper, new BlockPos(77_000, 80, 0), (player, shell) -> {
            var registries = player.registryAccess();
            ServerLevel space = player.serverLevel();
            DustData dust = DustData.of(10f, 20f, 30f, 40f);
            player.setData(ModAttachments.DUST, dust);
            Vec3 from = player.position();
            Vec3 there = shell.position();
            UUID id = shell.getUUID();
            long epoch = shell.epoch();
            BodySnapshot home = BodySnapshot.take(player);
            BodySnapshot inShell = BodySnapshot.of(shell);
            ItemCensus everything = ItemCensus.of(home, registries).plus(ItemCensus.of(inShell, registries));

            var held = com.voidreclaimer.flight.FlightInput.of(true, false, false, false, false, false);
            player.setData(ModAttachments.FLIGHT_INPUT, held);
            player.getData(ModAttachments.FLIGHT_TRACKER).record(player.position(), 20);
            player.fallDistance = 7f;
            player.getData(ModAttachments.RECALL_STATE);
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            // The client only reports a change, so keys held through a move inside one dimension have to stay as they are.
            helper.assertTrue(player.getData(ModAttachments.FLIGHT_INPUT).equals(held), "the server lost keys the client will not send again");
            helper.assertTrue(player.getData(ModAttachments.FLIGHT_TRACKER).size() == 0, "the speed check still measures from the old place");
            helper.assertTrue(player.fallDistance == 0f, "a fall came along");
            helper.assertFalse(player.hasData(ModAttachments.RECALL_STATE), "a held recall came along");
            helper.assertTrue(shell.isRemoved(), "the shell is still in the world");
            helper.assertTrue(player.position().distanceTo(there) < 0.01, "not at the shell: " + player.position());
            helper.assertTrue(Bodies.data(player).equals(inShell.body()), "not wearing the shell's body");
            helper.assertTrue(player.getData(ModAttachments.DUST).equals(dust), "dust belongs to the mind, and it changed");
            helper.assertTrue(ItemCensus.of(player).plus(ItemCensus.inLink(player)).equals(everything), "items changed in the link");
            helper.assertTrue(Links.state(player).link().orElseThrow().epoch() == epoch + 1, "the link's epoch");
            helper.assertTrue(Links.state(player).link().orElseThrow().from().position().distanceTo(from) < 0.01, "where the body was left");

            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
            helper.assertTrue(player.position().distanceTo(from) < 0.01, "not back home: " + player.position());
            helper.assertTrue(BodySnapshot.take(player).equals(home), "the main body changed");
            helper.assertTrue(player.getData(ModAttachments.DUST).equals(dust), "the dust changed on the way back");
            BodyHost back = space.getEntity(id) instanceof BodyHost found ? found : null;
            helper.assertTrue(back != null, "the shell did not come back with its id");
            helper.assertTrue(BodySnapshot.of(back).equals(inShell), "the shell's body changed");
            helper.assertTrue(back.role() == HostRole.SHELL && player.getUUID().equals(back.owner()), "not the player's shell");
            helper.assertTrue(back.epoch() == epoch + 1, "the shell's epoch " + back.epoch());
            helper.assertTrue(back.position().distanceTo(there) < 0.01, "the shell moved: " + back.position());
            helper.assertTrue(ItemCensus.of(player).plus(ItemCensus.of(BodySnapshot.of(back), registries)).equals(everything), "items changed in the wake");
            LinkState state = Links.state(player);
            helper.assertTrue(!state.linked() && state.outbox(id).isPresent(), "no outbox for the shell");
            helper.assertTrue(Links.link(player, back) == Links.Result.LINKED, "no second link");
            helper.assertTrue(Links.state(player).outbox(id).isEmpty(), "a stale outbox would rebuild the shell the player is in");
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no second wake");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRefusedLinkChangesNothing(GameTestHelper helper) {
        withShell(helper, new BlockPos(77_300, 80, 0), (player, shell) -> {
            BodySnapshot before = BodySnapshot.take(player);
            Vec3 at = player.position();
            shell.setRole(HostRole.WRECK);
            helper.assertTrue(Links.link(player, shell) == Links.Result.NOT_A_SHELL, "linked to a wreck");
            shell.setRole(HostRole.SHELL);
            BodyHost someoneElses = BodyHost.spawn(player.serverLevel(), shell.position(), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), UUID.randomUUID());
            helper.assertTrue(Links.link(player, someoneElses) == Links.Result.NOT_YOURS, "linked to another player's shell");
            someoneElses.discard();
            helper.assertTrue(Links.link(player, someoneElses) == Links.Result.NOT_A_SHELL, "linked to a shell that is gone");
            helper.assertTrue(Links.wake(player) == Links.Result.NOT_LINKED, "woke with no link");
            helper.assertTrue(BodySnapshot.take(player).equals(before) && player.position().distanceTo(at) < 0.01, "a refusal changed the player");
            helper.assertFalse(Links.state(player).linked() || shell.isRemoved(), "a refusal changed the link");
            helper.succeed();
        });
    }

    /** One link at a time: the second would overwrite the record of the main body. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSecondLinkIsRefusedAndTheMainBodyKept(GameTestHelper helper) {
        withShell(helper, new BlockPos(77_600, 80, 0), (player, shell) -> {
            BodyHost second = BodyHost.spawn(player.serverLevel(), shell.position().add(AWAY), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            var link = Links.state(player).link();
            helper.assertTrue(Links.link(player, second) == Links.Result.ALREADY_LINKED, "linked twice");
            helper.assertTrue(Links.state(player).link().equals(link) && !second.isRemoved(), "the second link changed something");
            Links.wake(player);
            second.discard();
            helper.succeed();
        });
    }

    /** The teleport is the last thing that can refuse, so when it does nothing has changed. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLockedDimensionStopsALinkBeforeAnythingChanges(GameTestHelper helper) {
        withShell(helper, new BlockPos(77_900, 80, 0), (player, shell) -> {
            BodyHost locked = BodyHost.spawn(helper.getLevel(), new Vec3(0.5, 100, 0.5), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            BodySnapshot before = BodySnapshot.take(player);
            ServerLevel level = player.serverLevel();
            helper.assertTrue(BodyInventoryMenu.open(player), "no body inventory");
            player.containerMenu.setCarried(new ItemStack(Items.GOLD_INGOT, 2));
            helper.assertTrue(Links.link(player, locked) == Links.Result.CANNOT_REACH, "linked into a locked dimension");
            helper.assertTrue(player.containerMenu instanceof BodyInventoryMenu, "a refusal closed the screen");
            helper.assertTrue(player.containerMenu.getCarried().is(Items.GOLD_INGOT), "a refusal took the cursor stack");
            player.containerMenu.setCarried(ItemStack.EMPTY);
            helper.assertTrue(player.serverLevel() == level, "the player left");
            helper.assertTrue(BodySnapshot.take(player).equals(before), "the body changed");
            helper.assertFalse(Links.state(player).linked() || locked.isRemoved(), "the link went ahead");
            locked.discard();
            helper.succeed();
        });
    }

    /**
     * A wake home can be refused too, for instance after a player linked from a dimension that is locked to them now. Asked again
     * and again it must not eat anything, above all the stack on the cursor with no room for it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRefusedWakeChangesNothingHoweverOftenItIsAsked(GameTestHelper helper) {
        withShell(helper, new BlockPos(79_400, 80, 0), (player, shell) -> {
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            LinkState.Link link = Links.state(player).link().orElseThrow();
            player.setData(ModAttachments.LINK, LinkState.NONE.withLink(new LinkState.Link(link.shell(), link.epoch(), new CompoundTag(), link.from())));
            Inventory inventory = player.getInventory();
            for (int slot = 0; slot < inventory.items.size(); slot++) {
                inventory.setItem(slot, new ItemStack(Items.DIRT, 64));
            }
            helper.assertTrue(BodyInventoryMenu.open(player), "no body inventory");
            player.containerMenu.setCarried(new ItemStack(Items.GOLD_INGOT, 2));
            ItemCensus before = ItemCensus.of(player);
            for (int asked = 0; asked < 3; asked++) {
                helper.assertTrue(Links.wake(player) == Links.Result.HOME_UNREADABLE, "woke into a body nobody can read");
            }
            helper.assertTrue(ItemCensus.of(player).equals(before), "a refused wake cost items");
            helper.assertTrue(player.containerMenu instanceof BodyInventoryMenu, "a refused wake closed the screen");
            helper.assertTrue(player.containerMenu.getCarried().is(Items.GOLD_INGOT), "a refused wake took the cursor stack");
            helper.assertTrue(Links.state(player).linked(), "the link ended");
            player.containerMenu.setCarried(ItemStack.EMPTY);
            player.closeContainer();
            player.setData(ModAttachments.LINK, LinkState.NONE.withLink(link));
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no way home");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLinkAndAWakeCrossDimensions(GameTestHelper helper) {
        withShell(helper, new BlockPos(565_000, 80, 0), (player, shell) -> {
            ServerLevel space = player.serverLevel();
            ServerLevel earth = helper.getLevel().getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
            earth.getChunk(0, 0);
            Optional<BodyHost> onEarth = BodyHost.restore(earth, new LinkState.Place(earth.dimension(), new Vec3(8.5, 200, 8.5), 0f, 0f), UUID.randomUUID(), 0L,
                    BodySnapshot.of(shell), player.getUUID());
            helper.assertTrue(onEarth.isPresent(), "no shell on Earth");
            UUID id = onEarth.get().getUUID();
            ItemCensus everything = ItemCensus.of(BodySnapshot.take(player), player.registryAccess()).plus(ItemCensus.of(BodySnapshot.of(onEarth.get()), player.registryAccess()));
            helper.assertTrue(Links.link(player, onEarth.get()) == Links.Result.LINKED, "no link");
            helper.assertTrue(player.serverLevel() == earth, "the player is not on Earth");
            helper.assertTrue(Bodies.data(player).equals(BodySnapshot.of(shell).body()), "not wearing the shell's body on Earth");
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
            helper.assertTrue(player.serverLevel() == space, "the player did not come home");
            BodyHost back = earth.getEntity(id) instanceof BodyHost found ? found : null;
            if (back != null) {
                helper.assertTrue(ItemCensus.of(player).plus(ItemCensus.of(BodySnapshot.of(back), player.registryAccess())).equals(everything), "items changed across dimensions");
                back.discard();
            } else {
                helper.assertTrue(Links.state(player).outbox(id).isPresent(), "the shell is neither back nor in the outbox");
            }
            helper.succeed();
        });
    }

    /**
     * A shell lost on Earth with a job it paid for in items queued (the mod review of 2026-11-06, fixed 2026-11-12): the mind wakes home
     * in deep space, the job ends with its items in the shell's wreck, and what the move home wrote to the Replicator data stays, so
     * deep space is on the visited list though it was not when the job ended. Before the fix the data from before the move was stored
     * over it, and a set-foot milestone waited for the next login.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShellLostOnEarthEndsItsItemJobAndKeepsTheWayHomeVisited(GameTestHelper helper) {
        BlockPos origin = new BlockPos(82_100, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            ServerLevel earth = helper.getLevel().getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
            earth.getChunk(0, 0);
            BodyHost drone = BodyHost.spawn(space, player.position().add(AWAY), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            BodySnapshot shell = BodySnapshot.of(drone);
            drone.discard();
            Optional<BodyHost> onEarth = BodyHost.restore(earth, new LinkState.Place(earth.dimension(), new Vec3(8.5, 220, 8.5), 0f, 0f), UUID.randomUUID(), 0L,
                    shell, player.getUUID());
            helper.assertTrue(onEarth.isPresent(), "no shell on Earth");
            UUID id = onEarth.get().getUUID();
            helper.assertTrue(Links.link(player, onEarth.get()) == Links.Result.LINKED, "no link");
            helper.assertTrue(player.serverLevel() == earth, "the player is not on Earth");
            // Only Earth visited so far: the wake home is what puts deep space on the list.
            com.voidreclaimer.replicator.Replicator.store(player, com.voidreclaimer.replicator.ReplicatorData.EMPTY
                    .withUnlocked(com.voidreclaimer.replicator.Milestones.AWAKENING).withDimensionVisited(earth.dimension().location()));
            player.setData(ModAttachments.DUST, DustData.of(10, 0, 0, 0));
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 3));
            player.getInventory().setItem(1, new ItemStack(Items.OAK_PLANKS, 1));
            helper.assertTrue(com.voidreclaimer.replicator.Replicator.queue(player, ITEMS_TOO) == com.voidreclaimer.replicator.ReplicatorLogic.QueueResult.QUEUED,
                    "the job was not queued");
            player.hasChangedDimension();
            player.hurt(earth.damageSources().genericKill(), Float.MAX_VALUE);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertFalse(Links.state(player).linked(), "still in the shell"))
                    .thenExecute(() -> {
                        var data = com.voidreclaimer.replicator.Replicator.data(player);
                        boolean home = player.serverLevel() == space;
                        BodyHost wreck = earth.getEntity(id) instanceof BodyHost found ? found : null;
                        // What salvage gives: a wreck's items. Its body is only its look, and still lists the parts and the job's items.
                        int iron = wreck != null ? ironIn(wreck.items(), player.registryAccess()) : -1;
                        boolean inOutbox = Links.state(player).outbox(id).isPresent();
                        if (wreck != null) {
                            wreck.discard();
                        }
                        player.setData(ModAttachments.LINK, LinkState.NONE);
                        TestPlayers.remove(player);
                        helper.assertTrue(home, "the mind did not wake home in deep space");
                        helper.assertTrue(data.jobs().isEmpty(), "the lost shell's item job is still queued: " + data.jobs());
                        helper.assertTrue(data.dimensionsVisited().contains(space.dimension().location()) && data.dimensionsVisited().contains(earth.dimension().location()),
                                "the visited list after the wake is " + data.dimensionsVisited());
                        helper.assertTrue(iron == 3 || wreck == null && inOutbox, "the wreck holds " + iron + " of the job's 3 iron (in the outbox: " + inOutbox + ")");
                        helper.succeed();
                    });
        });
    }

    private static int ironIn(net.minecraft.nbt.ListTag items, net.minecraft.core.HolderLookup.Provider registries) {
        int iron = 0;
        for (int i = 0; i < items.size(); i++) {
            iron += ItemStack.parse(registries, items.getCompound(i)).filter(stack -> stack.is(Items.IRON_INGOT)).map(ItemStack::getCount).orElse(0);
        }
        return iron;
    }

    /** A request holds ids: a player who logged out before it ran must not take a shell's body with them. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRequestForAPlayerWhoLeftChangesNothing(GameTestHelper helper) {
        BlockPos origin = new BlockPos(80_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            BodyHost shell = BodyHost.spawn(player.serverLevel(), player.position().add(AWAY), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            List<Links.Result> heard = new ArrayList<>();
            Links.requestLink(player, shell, heard::add);
            TestPlayers.remove(player);
            helper.runAfterDelay(2, () -> {
                boolean kept = !shell.isRemoved();
                shell.discard();
                helper.assertTrue(heard.equals(List.of(Links.Result.PLAYER_GONE)), "heard " + heard);
                helper.assertTrue(kept, "the shell went with a player who was gone");
                helper.succeed();
            });
        });
    }

    /** A stale object must be refused too, for whatever holds one: the file would never hear about the move. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMoveRefusesAPlayerWhoIsGoneOrDead(GameTestHelper helper) {
        withShell(helper, new BlockPos(564_000, 80, 0), (player, shell) -> {
            player.setHealth(0f);
            Links.Result result = Links.link(player, shell);
            helper.assertTrue(result == Links.Result.PLAYER_GONE, "a corpse linked: " + result);
            helper.assertFalse(shell.isRemoved(), "a corpse took the shell");
            player.setHealth(10f);
            helper.succeed();
        });
    }

    /** A dying shell is not a body: its contents belong to the wreck, not to whoever gets there first. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDyingShellCannotBeLinked(GameTestHelper helper) {
        withShell(helper, new BlockPos(80_600, 80, 0), (player, shell) -> {
            shell.setHealth(0f);
            helper.assertTrue(Links.link(player, shell) == Links.Result.NOT_A_SHELL, "linked to a dying shell");
            helper.succeed();
        });
    }

    /** An addon's listener throwing part way through a link: the move is undone and nothing is lost on either side. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFailureDuringALinkIsUndone(GameTestHelper helper) {
        withShell(helper, new BlockPos(80_900, 80, 0), (player, shell) -> {
            var registries = player.registryAccess();
            BodySnapshot home = BodySnapshot.take(player);
            BodySnapshot inShell = BodySnapshot.of(shell);
            Vec3 at = player.position();
            player.addTag(TestEventListeners.THROW_ON_BODY_CHANGE);
            helper.assertTrue(Links.link(player, shell) == Links.Result.FAILED, "the failure was not reported");
            helper.assertFalse(Links.state(player).linked(), "still linked");
            helper.assertFalse(shell.isRemoved(), "the shell went");
            helper.assertTrue(player.position().distanceTo(at) < 0.01, "the player did not come back: " + player.position());
            helper.assertTrue(BodySnapshot.take(player).equals(home), "the main body changed");
            helper.assertTrue(BodySnapshot.of(shell).equals(inShell), "the shell changed");
            helper.succeed();
        });
    }

    /** The same on the way home: the player stays in the shell, and no second copy of it is left in the world. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFailureDuringAWakeIsUndone(GameTestHelper helper) {
        withShell(helper, new BlockPos(81_200, 80, 0), (player, shell) -> {
            UUID id = shell.getUUID();
            ItemCensus everything = ItemCensus.of(BodySnapshot.take(player), player.registryAccess()).plus(ItemCensus.of(BodySnapshot.of(shell), player.registryAccess()));
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            Vec3 at = player.position();
            player.addTag(TestEventListeners.THROW_ON_BODY_CHANGE);
            helper.assertTrue(Links.wake(player) == Links.Result.FAILED, "the failure was not reported");
            helper.assertTrue(Links.state(player).linked(), "the link ended");
            helper.assertTrue(player.serverLevel().getEntity(id) == null, "a copy of the shell is in the world while the player wears it");
            helper.assertTrue(player.position().distanceTo(at) < 0.01, "the player did not stay: " + player.position());
            helper.assertTrue(ItemCensus.of(player).plus(ItemCensus.inLink(player)).equals(everything), "items changed");
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "the wake cannot be tried again");
            helper.succeed();
        });
    }

    /** A copy of the shell still in the world when it comes back gives way. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aStaleCopyOfAShellGivesWayToTheOneComingBack(GameTestHelper helper) {
        withShell(helper, new BlockPos(81_500, 80, 0), (player, shell) -> {
            ServerLevel space = player.serverLevel();
            UUID id = shell.getUUID();
            LinkState.Place at = new LinkState.Place(space.dimension(), shell.position(), 0f, 0f);
            Optional<BodyHost> fresh = BodyHost.restore(space, at, id, 9L, BodySnapshot.of(shell), player.getUUID());
            helper.assertTrue(fresh.isPresent(), "refused");
            helper.assertTrue(shell.isRemoved(), "the stale copy stayed");
            helper.assertTrue(space.getEntity(id) == fresh.get() && fresh.get().epoch() == 9L, "not the new copy");
            helper.succeed();
        });
    }

    /** An id the level will not take leaves the body with the caller, who keeps it in the outbox, instead of pretending. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShellTheLevelRefusesIsReported(GameTestHelper helper) {
        withShell(helper, new BlockPos(81_800, 80, 0), (player, shell) -> {
            ServerLevel space = player.serverLevel();
            ArmorStand taken = new ArmorStand(space, shell.getX(), shell.getY(), shell.getZ());
            UUID id = UUID.randomUUID();
            taken.setUUID(id);
            space.addFreshEntity(taken);
            LinkState.Place at = new LinkState.Place(space.dimension(), shell.position(), 0f, 0f);
            Optional<BodyHost> refused = BodyHost.restore(space, at, id, 1L, BodySnapshot.of(shell), player.getUUID());
            taken.discard();
            helper.assertTrue(refused.isEmpty(), "a refused shell was reported as restored");
            helper.succeed();
        });
    }

    /**
     * {@code link census} counts the main body waiting in the link (the owner's idea n1117h-census-counts-link): linked, the total is
     * the shell's body flown and the main body together, and after the wake it is what it was before the link. A main body that can't
     * be read is counted from its saved items, a gone mod's behind {@link ItemCensus#UNREAD}.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theCensusCountsTheMainBodyWaitingInTheLink(GameTestHelper helper) {
        withShell(helper, new BlockPos(78_400, 80, 0), (player, shell) -> {
            var registries = player.registryAccess();
            var source = player.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            var dispatcher = player.getServer().getCommands().getDispatcher();
            String census = "void_reclaimer link census " + player.getScoreboardName();
            try {
                helper.assertTrue(ItemCensus.inLink(player).total() == 0, "counted a link before there was one");
                int before = dispatcher.execute(census, source);
                int inShell = ItemCensus.of(BodySnapshot.of(shell), registries).total();
                helper.assertTrue(inShell > 0 && before > 0, "nothing to count: " + before + " carried, " + inShell + " in the shell");
                helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
                int linked = dispatcher.execute(census, source);
                helper.assertTrue(linked == before + inShell,
                        "linked, the census counted " + linked + ", not the shell's " + inShell + " and the main body's " + before);

                LinkState.Link link = Links.state(player).link().orElseThrow();
                ItemCensus readable = ItemCensus.inLink(player);
                CompoundTag damaged = link.home().copy();
                damaged.getCompound("body").putString("active_tool", "broken");
                CompoundTag gone = new CompoundTag();
                gone.putString("id", "gone_mod:part");
                gone.putInt("count", 2);
                damaged.getList("items", net.minecraft.nbt.Tag.TAG_COMPOUND).add(gone);
                helper.assertTrue(BodySnapshot.load(damaged, registries).isEmpty(), "the damaged main body could be read");
                player.setData(ModAttachments.LINK, LinkState.NONE.withLink(new LinkState.Link(link.shell(), link.epoch(), damaged, link.from())));
                ItemCensus unreadable = ItemCensus.inLink(player);
                helper.assertTrue(unreadable.since(readable).equals(java.util.Map.of(ItemCensus.UNREAD + "gone_mod:part", 2)),
                        "the main body that can't be read counted differently: " + unreadable.since(readable));
                player.setData(ModAttachments.LINK, LinkState.NONE.withLink(link));

                helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                helper.assertTrue(ItemCensus.inLink(player).total() == 0, "still counted the link after the wake");
                int after = dispatcher.execute(census, source);
                helper.assertTrue(after == before, "after the wake the census counted " + after + ", not the " + before + " of before the link");
                helper.succeed();
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                helper.fail("the command did not parse: " + e.getMessage());
            }
        });
    }

    /** A main body is never traded for a guess: the player stays where they are, and the tag stays in the player file. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anUnreadableMainBodyLeavesThePlayerInTheShell(GameTestHelper helper) {
        withShell(helper, new BlockPos(78_200, 80, 0), (player, shell) -> {
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            LinkState.Link link = Links.state(player).link().orElseThrow();
            CompoundTag good = link.home();
            CompoundTag damaged = good.copy();
            damaged.remove("body");
            player.setData(ModAttachments.LINK, LinkState.NONE.withLink(new LinkState.Link(link.shell(), link.epoch(), damaged, link.from())));
            Vec3 at = player.position();
            helper.assertTrue(Links.wake(player) == Links.Result.HOME_UNREADABLE, "woke into a damaged body");
            helper.assertTrue(Links.state(player).link().orElseThrow().home().equals(damaged), "the tag was touched");
            helper.assertTrue(player.position().distanceTo(at) < 0.01, "the player moved");
            player.setData(ModAttachments.LINK, LinkState.NONE.withLink(link));
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "the good tag did not wake");
            helper.succeed();
        });
    }

    /**
     * {@code link break-home} and {@code link mend-home} (the owner's idea n1117h-break-home-debug): broken, the main body in the link
     * can't be read and the wake refuses it, the rest of the link as it was; mended, it is the same tag again and wakes. Neither acts on
     * a player with no link, and each refuses what is already so.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void breakHomeAndMendHomeMakeTheMainBodyUnreadableAndBack(GameTestHelper helper) {
        withShell(helper, new BlockPos(76_600, 80, 0), (player, shell) -> {
            var source = player.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            var dispatcher = player.getServer().getCommands().getDispatcher();
            String breakHome = "void_reclaimer link break-home " + player.getScoreboardName();
            String mendHome = "void_reclaimer link mend-home " + player.getScoreboardName();
            try {
                helper.assertTrue(dispatcher.execute(breakHome, source) == 0, "broke a main body with no link");
                helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
                LinkState.Link link = Links.state(player).link().orElseThrow();
                helper.assertTrue(dispatcher.execute(mendHome, source) == 0, "mended a main body that was not broken");
                helper.assertTrue(dispatcher.execute(breakHome, source) == 1, "break-home refused");
                LinkState.Link broken = Links.state(player).link().orElseThrow();
                helper.assertTrue(BodySnapshot.load(broken.home(), player.registryAccess()).isEmpty(), "the broken main body can still be read");
                helper.assertTrue(broken.shell().equals(link.shell()) && broken.epoch() == link.epoch() && broken.from().equals(link.from())
                        && broken.seat().equals(link.seat()) && broken.drone().equals(link.drone()), "break-home changed the link besides its main body");
                helper.assertTrue(dispatcher.execute(breakHome, source) == 0, "broke it twice");
                Vec3 at = player.position();
                helper.assertTrue(Links.wake(player) == Links.Result.HOME_UNREADABLE, "woke into a broken main body");
                helper.assertTrue(player.position().distanceTo(at) < 0.01, "the player moved");
                helper.assertTrue(dispatcher.execute(mendHome, source) == 1, "mend-home refused");
                helper.assertTrue(Links.state(player).link().orElseThrow().home().equals(link.home()), "the mended main body is not the one broken");
                helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "the mended main body did not wake");
                // One damaged by other means, with no body at all, is left alone: there is nothing to move aside.
                BodyHost back = player.serverLevel().getEntity(shell.getUUID()) instanceof BodyHost found ? found : null;
                helper.assertTrue(back != null && Links.link(player, back) == Links.Result.LINKED, "no second link");
                LinkState.Link again = Links.state(player).link().orElseThrow();
                CompoundTag damaged = again.home().copy();
                damaged.remove("body");
                player.setData(ModAttachments.LINK, Links.state(player).withLink(new LinkState.Link(again.shell(), again.epoch(), damaged, again.from())));
                helper.assertTrue(dispatcher.execute(breakHome, source) == 0 && Links.state(player).link().orElseThrow().home().equals(damaged),
                        "break-home acted on a main body with no body");
                player.setData(ModAttachments.LINK, Links.state(player).withLink(again));
                helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "the second link did not wake");
                helper.succeed();
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                helper.fail("the command did not parse: " + e.getMessage());
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRelogWhileLinkedKeepsTheMainBody(GameTestHelper helper) {
        withShell(helper, new BlockPos(78_500, 80, 0), (player, shell) -> {
            BodySnapshot home = BodySnapshot.take(player);
            BodySnapshot inShell = BodySnapshot.of(shell);
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            ServerPlayer back = TestPlayers.rejoin(helper, player);
            helper.assertTrue(Links.state(back).linked(), "the link was lost in the relog");
            helper.assertTrue(Bodies.data(back).equals(inShell.body()), "not in the shell's body after the relog");
            helper.assertTrue(Links.wake(back) == Links.Result.WOKEN, "no wake after the relog");
            helper.assertTrue(BodySnapshot.take(back).equals(home), "the main body changed in the relog");
            helper.assertTrue(back.serverLevel().getEntity(shell.getUUID()) instanceof BodyHost restored && BodySnapshot.of(restored).equals(inShell), "the shell did not come back whole");
            helper.succeed();
        });
    }

    /** The mind's dust stays with it, so a shell's own storage parts neither add to the reserve nor cut it down. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShellReadsTheMainBodysDustStorage(GameTestHelper helper) {
        withShell(helper, new BlockPos(79_100, 80, 0), (player, shell) -> {
            float mech = DustData.capacity(player);
            float fullShip = Bodies.stats(shell).dustCapacity() + com.voidreclaimer.Config.DUST_CAPACITY.get().floatValue();
            helper.assertTrue(mech != fullShip, "the two bodies store the same, so this checks nothing: " + mech);
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            helper.assertTrue(DustData.capacity(player) == mech, "in the shell the storage is " + DustData.capacity(player) + ", not the main body's " + mech);
            ServerPlayer back = TestPlayers.rejoin(helper, player);
            helper.assertTrue(DustData.capacity(back) == mech, "a relog changed the storage: " + DustData.capacity(back));
            helper.assertTrue(Links.wake(back) == Links.Result.WOKEN, "no wake");
            helper.assertTrue(back.getData(ModAttachments.HOME_DUST_CAPACITY) == DustData.NOT_LINKED, "still reading a stored value at home");
            helper.assertTrue(DustData.capacity(back) == mech, "at home the storage is " + DustData.capacity(back));
            Bodies.store(back, Bodies.preset(BuiltinBodies.SHIP, true));
            helper.assertTrue(DustData.capacity(back) == fullShip, "at home a new body should count: " + DustData.capacity(back));
            helper.succeed();
        });
    }

    /**
     * The move runs between ticks, never inside anything else's tick. This test waits for those ticks, so it cannot use
     * {@link #withShell}, which cleans up as soon as its test returns.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theCommandsLinkAndWakeAtTheEndOfTheTick(GameTestHelper helper) {
        BlockPos origin = new BlockPos(78_800, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            BodyHost shell = BodyHost.spawn(player.serverLevel(), player.position().add(AWAY), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            var source = player.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            var dispatcher = helper.getLevel().getServer().getCommands().getDispatcher();
            String name = player.getScoreboardName();
            try {
                helper.assertTrue(dispatcher.execute("void_reclaimer link status " + name, source) == 0, "linked at the start");
                helper.assertTrue(dispatcher.execute("void_reclaimer link force " + name + " " + shell.getUUID(), source) == 1, "not asked for");
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                helper.fail("the command did not parse: " + e.getMessage());
            }
            boolean ranInside = Links.state(player).linked();
            helper.runAfterDelay(2, () -> {
                boolean linked = Links.state(player).linked();
                try {
                    helper.assertTrue(dispatcher.execute("void_reclaimer link status " + name, source) == (linked ? 1 : 0), "status");
                    dispatcher.execute("void_reclaimer link wake " + name, source);
                } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                    helper.fail("the command did not parse: " + e.getMessage());
                }
                helper.runAfterDelay(2, () -> {
                    boolean stillLinked = Links.state(player).linked();
                    UUID id = shell.getUUID();
                    if (player.serverLevel().getEntity(id) != null) {
                        player.serverLevel().getEntity(id).discard();
                    }
                    TestPlayers.remove(player);
                    helper.assertFalse(ranInside, "the link ran inside the command");
                    helper.assertTrue(linked, "the link never ran");
                    helper.assertFalse(stillLinked, "the wake never ran");
                    helper.succeed();
                });
            });
        });
    }
}
