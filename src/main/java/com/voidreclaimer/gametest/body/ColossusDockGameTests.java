package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BoxCollision;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.Docks;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Mech rides in the Colossus as its core (colossus-takes-mech), by the rules the Drone rides in the Mech by ({@code DockingGameTests} has
 * those rules one by one): the dock, the undock, the escape pod, what is refused, and all of it across a crash.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ColossusDockGameTests {
    private static final BlockPos ROUND_TRIP = new BlockPos(1_625_000, 300, 0);
    private static final BlockPos REFUSALS = new BlockPos(1_625_100, 300, 0);
    private static final BlockPos ESCAPE = new BlockPos(1_625_200, 300, 0);
    private static final BlockPos CRASH = new BlockPos(1_625_300, 300, 0);
    /** Beside the Colossus's box, three wide, and within the dock's reach of two. */
    private static final Vec3 BESIDE = new Vec3(3.0, 0.0, 0.0);

    private ColossusDockGameTests() {}

    /** A basic Mech with {@code core} in it and no storage pods, so that it opens fewer rows than the Colossus and some stay there. */
    private static BodyData mech(Item core) {
        BodyData mech = Bodies.preset(BuiltinBodies.MECH);
        for (BodyData.Mount mount : List.copyOf(mech.modules().keySet())) {
            if (mount.kind() == ModuleKind.STORAGE) {
                mech = mech.withModule(mount, ItemStack.EMPTY);
            } else if (mount.kind() == ModuleKind.CORE) {
                mech = mech.withModule(mount, new ItemStack(core));
            }
        }
        return mech;
    }

    private static BodyData mechMk3() {
        return mech(ModItems.CORE_MK3.get());
    }

    private static BodyHost colossus(ServerPlayer player, Vec3 at, UUID id) {
        BodyHost frame = BodyHost.spawnWithId(player.serverLevel(), at, HostRole.SHELL, Bodies.preset(BuiltinBodies.COLOSSUS), player.getUUID(), id);
        frame.setOldPosAndRot();
        return frame;
    }

    private static ListTag cargo(ServerPlayer player, ItemStack stack, int slot) {
        CompoundTag tag = (CompoundTag) stack.save(player.registryAccess());
        tag.putByte("Slot", (byte) slot);
        ListTag all = new ListTag();
        all.add(tag);
        return all;
    }

    private static int holds(BodyHost host, Item item) {
        int count = 0;
        for (int i = 0; i < host.items().size(); i++) {
            ItemStack stack = ItemStack.parseOptional(host.registryAccess(), host.items().getCompound(i));
            count += stack.is(item) ? stack.getCount() : 0;
        }
        return count;
    }

    private static int waiting(BodyData body, Item item) {
        return body.pending().stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static int rows(ServerPlayer player, BodyData body) {
        return Bodies.preview(body, player.registryAccess()).stats().inventorySlots();
    }

    private static boolean isColossus(BodyData body) {
        return Bodies.chassisKey(body).filter(BuiltinBodies.COLOSSUS::equals).isPresent();
    }

    /**
     * A right-click docks a Mech with a Core Mk III into its parked Colossus: one body, a Colossus on the Mech's core with the Mech's items and
     * the Colossus's. It undocks, and the Colossus is a parked shell again with the rows the Mech lacks, the Mech as it was and free to leave.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMechDocksIntoItsColossusAndLeavesWithNothingLost(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, ROUND_TRIP, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, ROUND_TRIP.getX() + 0.5, ROUND_TRIP.getY(), ROUND_TRIP.getZ() + 0.5);
            BodyData mech = mechMk3();
            Bodies.store(player, mech);
            player.setHealth(player.getMaxHealth() * 0.5f);
            float mechHealth = player.getHealth();
            int open = rows(player, mech);
            helper.assertTrue(open < 36, "the Mech opens every row, so nothing can stay in the Colossus: " + open);
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
            UUID id = UUID.randomUUID();
            BodyHost frame = colossus(player, player.position().add(BESIDE), id);
            BodyData bare = Bodies.data(frame);
            float frameHealth = frame.getHealth();
            frame.setItems(cargo(player, new ItemStack(Items.GOLD_INGOT, 3), open));
            BodyStats mechStats = Bodies.preview(mech, player.registryAccess()).stats();
            BodyStats bareStats = Bodies.preview(bare, player.registryAccess()).stats();

            helper.assertTrue(frame.usedByHand(player), "a Colossus does not take a right-click from a Mech");
            frame.interact(player, InteractionHand.MAIN_HAND);
            BodyData whole = Bodies.data(player);
            helper.assertTrue(frame.isRemoved() && isColossus(whole) && mech.equals(whole.docked()), "the right-click did not dock the Mech into its Colossus");
            BodyStats both = Bodies.stats(player);
            helper.assertTrue(both.coreTier() == 3 && both.energyCapacity() == mechStats.energyCapacity() && both.size().equals(bareStats.size()),
                    "the two are not a Colossus on the Mech's core: tier " + both.coreTier() + ", energy " + both.energyCapacity() + ", size " + both.size());
            helper.assertTrue(Math.abs(both.mass() - bareStats.mass() - mechStats.mass()) < 1.0E-3, "the Mech aboard does not weigh what it does: " + both.mass());
            // 12.7 of 12 (row n1222y-q-colossus-dock-mass): a little over its budget, so a little slower, and no more than that.
            helper.assertTrue(both.mass() <= both.massBudget() * 1.1f, "a basic Mech aboard puts a basic Colossus far over its budget: " + both.mass() + " of " + both.massBudget());
            helper.assertTrue(Math.abs(player.getHealth() - frameHealth) < 0.01f, "the two do not fly on the Colossus's health: " + player.getHealth());
            helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 7 && waiting(whole, Items.GOLD_INGOT) == 3, "the items did not join: " + whole.pending());

            // The gold handed out to a row the Mech does not open, as the waiting items would be.
            Bodies.store(player, whole.withPending(List.of()));
            player.getInventory().setItem(open, new ItemStack(Items.GOLD_INGOT, 3));
            Links.Result result = Docks.undock(player);
            helper.assertTrue(result == Links.Result.UNDOCKED, "it did not undock: " + result);
            helper.assertTrue(Bodies.data(player).equals(mech) && Math.abs(player.getHealth() - mechHealth) < 0.01f, "the player is not the Mech it docked as");
            helper.assertTrue(player.serverLevel().getEntity(id) instanceof BodyHost, "the Colossus is not back");
            BodyHost back = (BodyHost) player.serverLevel().getEntity(id);
            helper.assertTrue(back.role() == HostRole.SHELL && Bodies.data(back).equals(bare), "the Colossus is back as a " + back.role() + ", or not as it was built");
            helper.assertTrue(holds(back, Items.GOLD_INGOT) == 3 && player.getInventory().countItem(Items.GOLD_INGOT) == 0
                    && player.getInventory().countItem(Items.DIAMOND) == 7, "the rows did not part: the Colossus holds " + holds(back, Items.GOLD_INGOT) + " gold");
            Vec3 up = new Vec3(0.0, 0.5, 0.0);
            helper.assertTrue(BoxCollision.move(player, up).move().equals(up), "the Mech is stuck in its Colossus");
            back.discard();
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * What a Colossus refuses, and in what words: a Mech whose core is too weak for its heavy pieces; a Mech with a Drone docked in it, which
     * keeps its Drone (one body in one frame, as for the Frigate, the Shuttle and the Titan); and a Drone alone, which it has no place for.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aColossusRefusesAWeakCoreAMechWithADroneInItAndADrone(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, REFUSALS, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, REFUSALS.getX() + 0.5, REFUSALS.getY(), REFUSALS.getZ() + 0.5);
            BodyHost frame = colossus(player, player.position().add(BESIDE), UUID.randomUUID());
            BodyData weak = mech(ModItems.CORE_MK2.get());
            helper.assertTrue(BodyRules.coreRuns(Bodies.preview(weak, player.registryAccess()).stats().coreTier(), weak), "the Mk II core does not run its own Mech, so this proves nothing");
            Bodies.store(player, weak);
            refuses(helper, player, frame, Links.Result.CORE_TOO_WEAK, "link.void_reclaimer.result.core_too_weak");

            BodyData drone = Bodies.preset(BuiltinBodies.DRONE);
            for (Map.Entry<BodyData.Mount, ItemStack> module : drone.modules().entrySet()) {
                if (module.getKey().kind() == ModuleKind.CORE) {
                    drone = drone.withModule(module.getKey(), new ItemStack(ModItems.CORE_MK3.get()));
                    break;
                }
            }
            Bodies.store(player, mechMk3().withDocked(drone));
            refuses(helper, player, frame, Links.Result.ONE_DOCK, "link.void_reclaimer.result.one_dock");
            helper.assertTrue(drone.equals(Bodies.data(player).docked()), "the Mech lost the Drone in it to a refused dock");

            Bodies.store(player, drone);
            helper.assertTrue(!frame.usedByHand(player), "a Colossus takes a right-click from a Drone");
            refuses(helper, player, frame, Links.Result.WRONG_FRAME, "link.void_reclaimer.result.wrong_frame");

            Bodies.store(player, mechMk3());
            helper.assertTrue(Docks.dock(player, frame) == Links.Result.DOCKED, "a bare Mech with a Core Mk III did not dock, so the refusals prove nothing");
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static void refuses(GameTestHelper helper, ServerPlayer player, BodyHost frame, Links.Result want, String key) {
        BodyData before = Bodies.data(player);
        Links.Result result = Docks.dock(player, frame);
        helper.assertTrue(result == want, "the Colossus answered " + result + ", not " + want);
        helper.assertTrue(result.text().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents said && said.getKey().equals(key),
                want + " is said as " + result.text());
        helper.assertTrue(!frame.isRemoved() && Bodies.data(player).equals(before), "a refused dock changed a body: " + want);
    }

    /** The escape pod: a Colossus dies, and the Mech in it flies on with its own health, beside the wreck of the Colossus and what it carried. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMechGetsOutOfItsColossusAliveAndLeavesItAWreck(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, ESCAPE, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, ESCAPE.getX() + 0.5, ESCAPE.getY(), ESCAPE.getZ() + 0.5);
            BodyData mech = mechMk3();
            Bodies.store(player, mech);
            player.setHealth(player.getMaxHealth() * 0.5f);
            float health = player.getHealth();
            int open = rows(player, mech);
            UUID id = UUID.randomUUID();
            BodyHost frame = colossus(player, player.position().add(BESIDE), id);
            helper.assertTrue(Docks.dock(player, frame) == Links.Result.DOCKED, "it did not dock");
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
            player.getInventory().setItem(open, new ItemStack(Items.GOLD_INGOT, 3));

            TestPlayers.endSpawnProtection(player);
            player.hurt(player.serverLevel().damageSources().generic(), Float.MAX_VALUE);
            helper.assertTrue(player.isAlive() && Bodies.data(player).equals(mech), "the Mech did not get out alive as it went in");
            helper.assertTrue(Math.abs(player.getHealth() - health) < 0.01f, "the Mech has health " + player.getHealth() + " for " + health);
            helper.assertTrue(player.serverLevel().getEntity(id) instanceof BodyHost, "no Colossus is left where the two died");
            BodyHost wreck = (BodyHost) player.serverLevel().getEntity(id);
            helper.assertTrue(wreck.role() == HostRole.WRECK && player.getUUID().equals(wreck.owner()), "the Colossus is left a " + wreck.role());
            helper.assertTrue(holds(wreck, Items.GOLD_INGOT) == 3 && holds(wreck, ModItems.COLOSSUS_TORSO.get()) == 1
                    && player.getInventory().countItem(Items.GOLD_INGOT) == 0 && player.getInventory().countItem(Items.DIAMOND) == 7,
                    "the wreck holds " + holds(wreck, Items.GOLD_INGOT) + " of 3 gold and " + holds(wreck, ModItems.COLOSSUS_TORSO.get()) + " torso");
            helper.assertTrue(player.getDeltaMovement().length() > 0.2, "the Mech was not thrown clear: " + player.getDeltaMovement());
            wreck.discard();
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static final UUID CRASH_PLAYER = new UUID(0x7E57L, 0xC010L);
    private static final UUID CRASH_LOST = new UUID(0x7E57L, 0xC011L);
    private static final UUID CRASH_WORN = new UUID(0x7E57L, 0xC012L);

    /**
     * Two Colossi on disk. The Mech docks into the first and is lost with it, and gets out; then it docks into the second, which held emeralds,
     * and the game crashes with nothing saved since but the player file: the player is the Mech in the second Colossus with the emeralds, the
     * first is a wreck with its gold, and the second's old copy gives way.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMechAndItsColossiOutliveACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, CRASH, 2, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, CRASH_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, CRASH.getX() + 0.5, CRASH.getY(), CRASH.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.hasChangedDimension();
            player.getInventory().clearContent();
            BodyData mech = mechMk3();
            Bodies.store(player, mech);
            int open = rows(player, mech);
            BodyHost lost = colossus(player, player.position().add(BESIDE), CRASH_LOST);
            BodyHost worn = colossus(player, player.position().add(-14.0, 0.0, 0.0), CRASH_WORN);
            worn.setItems(cargo(player, new ItemStack(Items.EMERALD, 5), open));
            player.server.saveEverything(true, true, true);

            helper.assertTrue(Docks.dock(player, lost) == Links.Result.DOCKED, "it did not dock into the first");
            player.getInventory().setItem(open, new ItemStack(Items.GOLD_INGOT, 3));
            TestPlayers.endSpawnProtection(player);
            player.hurt(space.damageSources().generic(), Float.MAX_VALUE);
            helper.assertTrue(player.isAlive() && space.getEntity(CRASH_LOST) instanceof BodyHost wreck && wreck.role() == HostRole.WRECK, "the Mech did not get out");
            player.setDeltaMovement(Vec3.ZERO);
            player.teleportTo(space, worn.getX() + BESIDE.x, worn.getY(), worn.getZ(), 0f, 0f);
            Links.Result result = Docks.dock(player, worn);
            helper.assertTrue(result == Links.Result.DOCKED, "it did not dock into the second: " + result);
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMechAndItsColossiOutliveACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, CRASH_PLAYER);
        BodyData whole = Bodies.data(player);
        LinkState state = Links.state(player);
        helper.assertTrue(isColossus(whole) && mechMk3().equals(whole.docked()), "the player is not the Mech in its Colossus");
        helper.assertTrue(state.docks().size() == 1 && state.docks().get(0).frame().equals(CRASH_WORN), "the dock is not the second Colossus's: " + state.docks());
        helper.assertTrue(state.known(CRASH_WORN).filter(LinkState.KnownShell::gone).isPresent() && state.known(CRASH_LOST).filter(LinkState.KnownShell::wrecked).isPresent(),
                "the rows do not say gone and wrecked: " + state.known(CRASH_WORN) + ", " + state.known(CRASH_LOST));
        helper.assertTrue(waiting(whole, Items.EMERALD) + player.getInventory().countItem(Items.EMERALD) == 5
                && waiting(whole, Items.GOLD_INGOT) + player.getInventory().countItem(Items.GOLD_INGOT) == 0, "the player does not hold the 5 emeralds and no gold");
        TestAreas.inEntityTickingArea(helper, CRASH, 2, () -> helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntity(CRASH_LOST) instanceof BodyHost first && !first.isRemoved()
                        && Links.state(player).known(CRASH_LOST).filter(known -> known.epoch() == first.epoch()).isPresent(), "the first Colossus is not back at its row's link number"))
                .thenExecuteAfter(60, () -> {
                    BodyHost first = (BodyHost) space.getEntity(CRASH_LOST);
                    HostRole role = first.role();
                    int gold = holds(first, Items.GOLD_INGOT);
                    boolean secondGone = !(space.getEntity(CRASH_WORN) instanceof BodyHost second) || second.isRemoved();
                    first.discard();
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    helper.assertTrue(role == HostRole.WRECK && gold == 3, "the first Colossus is a " + role + " with " + gold + " of 3 gold");
                    helper.assertTrue(secondGone, "the second Colossus's old copy is still here, with what it carried");
                    helper.succeed();
                }));
    }
}
