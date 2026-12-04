package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.InventoryLock;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.debug.ItemCensus;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.flight.DroneSpeed;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.DroneBodies;
import com.voidreclaimer.link.DroneRows;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.Outboxes;
import com.voidreclaimer.link.ShellReach;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Flying one of your helper drones (drone takeover, PR 2b): the drone becomes the body for the link, and every way out makes it again. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DroneTakeoverGameTests {
    private DroneTakeoverGameTests() {}

    private static List<String> events(ServerPlayer player) {
        return TestEventListeners.LINK_EVENTS.getOrDefault(player.getUUID(), List.of());
    }

    private static void done(GameTestHelper helper, ServerPlayer player, BlockPos origin) {
        player.setData(ModAttachments.LINK, LinkState.NONE);
        player.getInventory().clearContent();
        ServerLevel level = player.serverLevel();
        AABB area = new AABB(origin).inflate(48.0);
        level.getEntitiesOfClass(ItemEntity.class, area).forEach(Entity::discard);
        level.getEntitiesOfClass(HelperDrone.class, area).forEach(Entity::discard);
        level.getEntitiesOfClass(BodyHost.class, area).forEach(Entity::discard);
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * Linked, the drone leaves the world and the player wears its body: no claw, only its own parts, its stack in slot 0, its battery as
     * the share of energy. Flown off and left, it is a drone again where its body was, at the new number, with what slot 0 held and the
     * energy left; anything else the body held goes home with the player. Both ends are reported as a shell's are.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDroneFlownAndLeftIsADroneAgainWithWhatItsBodyHeld(GameTestHelper helper) {
        BlockPos origin = new BlockPos(162_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            ServerLevel level = player.serverLevel();
            TestEventListeners.LINK_EVENTS.remove(player.getUUID());
            // Links to two places with nothing there: the drone waits idle, and its job must come back as it went.
            HelperLinks job = new HelperLinks(Optional.of(origin.offset(-6, 0, 0)), Optional.of(origin.offset(6, 0, 0))).madeIn(level.dimension());
            HelperDrone drone = HelperDrone.spawn(level, player.position().add(0.0, 0.0, 4.0), job, player.getUUID());
            drone.setCarried(new ItemStack(Items.COBBLESTONE, 5));
            drone.setBattery(0.5f);
            UUID id = drone.getUUID();
            HelperLinks links = drone.links();
            helper.assertTrue(!links.equals(HelperLinks.EMPTY), "the drone has no job, so the test shows nothing");
            BodyData home = Bodies.data(player);
            ItemCensus homeItems = ItemCensus.of(player);
            helper.assertTrue(Links.link(player, drone) == Links.Result.LINKED, "no link to the drone");
            helper.assertTrue(drone.isRemoved() && level.getEntity(id) == null, "the drone stayed in the world");
            LinkState state = Links.state(player);
            helper.assertTrue(state.link().filter(link -> link.shell().equals(id) && link.flyingADrone() && link.epoch() == 1L).isPresent(),
                    "the link is not to the drone, at number 1: " + state.link());
            helper.assertTrue(state.known(id).filter(row -> row.drone() && row.epoch() == 1L).isPresent(), "the drone's row went, or kept its number: " + state.known(id));
            BodyData worn = Bodies.data(player);
            helper.assertTrue(!worn.sections().containsKey("tool_claw"), "the drone body has a claw");
            helper.assertTrue(worn.sections().values().stream().allMatch(DroneBodies::own) && worn.modules().values().stream().allMatch(DroneBodies::own),
                    "a part of the drone body is not its own: " + worn);
            // Its own parts never leave it: taken off or swapped out, each linking would make a free set.
            String section = worn.sections().keySet().stream().filter(socket -> !socket.equals(worn.coreSocket())).findFirst().orElseThrow();
            BodyData.Mount thruster = worn.modules().keySet().stream().filter(mount -> mount.kind() == ModuleKind.THRUSTER).findFirst().orElseThrow();
            helper.assertTrue(Bodies.removeSection(player, section) == BodyRules.Check.REQUIRED && Bodies.removeModule(player, thruster) == BodyRules.Check.REQUIRED,
                    "a part of the drone body came off");
            // It carries no tools (PR 3): no section that holds a tool, and no tool module.
            player.getInventory().setItem(2, new ItemStack(ModItems.TOOL_CLAW.get()));
            BodyRules.Check claw = Bodies.installSection(player, "tool_claw", 2);
            player.getInventory().setItem(2, new ItemStack(ModItems.SALVAGE_TOOL.get()));
            BodyRules.Check tool = Bodies.installModule(player, new BodyData.Mount("tool_claw", ModuleKind.TOOL, 0), 2);
            player.getInventory().setItem(2, ItemStack.EMPTY);
            helper.assertTrue(claw == BodyRules.Check.WRONG_SOCKET && tool == BodyRules.Check.WRONG_MOUNT,
                    "a tool went on the drone body: the claw " + claw + ", a tool module " + tool);
            helper.assertTrue(Bodies.data(player).equals(worn), "the drone body changed: " + Bodies.data(player));
            helper.assertTrue(player.getInventory().getItem(0).is(Items.COBBLESTONE) && player.getInventory().getItem(0).getCount() == 5,
                    "slot 0 holds " + player.getInventory().getItem(0) + ", not the drone's stack");
            // One slot open (PR 3): its cargo stack's. What it picks up goes there or nowhere.
            boolean[] locks = {InventoryLock.isLocked(player, 0), InventoryLock.isLocked(player, 1), InventoryLock.isLocked(player, 8),
                    InventoryLock.isLocked(player, 35)};
            boolean dirt = player.getInventory().add(new ItemStack(Items.DIRT));
            boolean more = player.getInventory().add(new ItemStack(Items.COBBLESTONE, 2));
            helper.assertTrue(!locks[0] && locks[1] && locks[2] && locks[3] && !dirt && more && player.getInventory().getItem(0).getCount() == 7
                            && player.getInventory().countItem(Items.DIRT) == 0,
                    "the drone body's slots: 0 locked " + locks[0] + ", 1 " + locks[1] + ", 8 " + locks[2] + ", 35 " + locks[3] + "; dirt taken " + dirt
                            + ", cobblestone taken " + more + ", slot 0 " + player.getInventory().getItem(0));
            // The drone's own top speed (PR 3): helper.speed, sent to the client too, whose common config may differ.
            double droneSpeed = Config.HELPER_SPEED.get();
            double own = Bodies.stats(player).flight().maxSpeed();
            helper.assertTrue(own > droneSpeed, "the drone body's own top speed " + own + " is under helper.speed " + droneSpeed + ", so the cap shows nothing");
            DroneSpeed.send(player);
            helper.assertTrue(Math.abs(Handling.of(player).maxSpeed() - droneSpeed) < 1e-6 && player.getData(ModAttachments.DRONE_SPEED) == (float) droneSpeed,
                    "the drone body's top speed is " + Handling.of(player).maxSpeed() + " (its own " + own + "), the client was sent "
                            + player.getData(ModAttachments.DRONE_SPEED) + ", not helper.speed " + droneSpeed);
            // The body panel's line (PR 4): the drone's top speed too.
            helper.assertTrue(Math.abs(Handling.unburned(player).maxSpeed() - droneSpeed) < 1e-6 && InventoryLock.openSlots(player) == 1,
                    "the body panel shows a top speed of " + Handling.unburned(player).maxSpeed() + ", not helper.speed " + droneSpeed + ", and "
                            + InventoryLock.openSlots(player) + " open slots, not 1");
            EnergyData energy = player.getData(ModAttachments.ENERGY);
            helper.assertTrue(energy.capacity() > 0f && Math.abs(energy.energy() - 0.5f * energy.capacity()) < 0.01f * energy.capacity(),
                    "the body's energy is " + energy.energy() + " of " + energy.capacity() + ", not the battery's half");
            Vec3 flown = player.position().add(3.0, 1.0, 0.0);
            player.teleportTo(level, flown.x, flown.y, flown.z, 0f, 0f);
            player.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 7));
            player.getInventory().setItem(1, new ItemStack(Items.IRON_INGOT, 2));
            player.setData(ModAttachments.ENERGY, new EnergyData(0.25f * energy.capacity(), energy.capacity(), false));
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
            helper.assertTrue(level.getEntity(id) instanceof HelperDrone, "the drone was not made again");
            HelperDrone back = (HelperDrone) level.getEntity(id);
            helper.assertTrue(back.linkEpoch() == 1L && !DroneRows.stale(back), "the drone came back at number " + back.linkEpoch() + ", or as an old copy");
            helper.assertTrue(back.position().distanceTo(flown) < 0.01, "the drone came back at " + back.position() + ", not where its body was: " + flown);
            helper.assertTrue(back.carried().is(Items.COBBLESTONE) && back.carried().getCount() == 7, "the drone carries " + back.carried() + ", not slot 0's stack");
            helper.assertTrue(Math.abs(back.battery() - 0.25f) < 0.01f, "the drone's battery is " + back.battery() + ", not the energy left");
            helper.assertTrue(player.getUUID().equals(back.owner()) && back.links().equals(links), "the drone came back with another owner or job");
            helper.assertTrue(Links.state(player).outbox(id).filter(outbox -> outbox.drone().isPresent() && outbox.epoch() == 1L).isPresent(),
                    "no outbox holds the drone until it is on disk");
            helper.assertTrue(Links.state(player).known(id).filter(row -> row.drone() && row.epoch() == 1L).isPresent(), "the row is not the drone's");
            List<ItemStack> pending = Bodies.data(player).pending();
            helper.assertTrue(pending.size() == home.pending().size() + 1 && pending.stream().anyMatch(stack -> stack.is(Items.IRON_INGOT) && stack.getCount() == 2),
                    "what the drone body held besides its stack did not come home: " + pending);
            Map<String, Integer> change = ItemCensus.of(player).since(homeItems);
            helper.assertTrue(change.equals(Map.of("minecraft:iron_ingot", 2)), "the main body changed by " + change);
            helper.assertTrue(Handling.of(player).maxSpeed() == Bodies.stats(player).flight().maxSpeed(),
                    "the main body is still capped at " + Handling.of(player).maxSpeed() + ", not its own " + Bodies.stats(player).flight().maxSpeed());
            helper.assertTrue(Handling.unburned(player).maxSpeed() == Bodies.stats(player).flight().maxSpeed()
                            && InventoryLock.openSlots(player) == Bodies.stats(player).inventorySlots(),
                    "the body panel still shows the main body capped at " + Handling.unburned(player).maxSpeed() + ", or with "
                            + InventoryLock.openSlots(player) + " open slots");
            helper.assertTrue(events(player).equals(List.of("started", "ended LEFT")), "reported " + events(player));
            done(helper, player, origin);
        });
    }

    /** Runs {@code link drone} for the player and returns each line it sends, as read. */
    private static List<String> linkDrone(ServerPlayer player) {
        List<String> lines = new java.util.ArrayList<>();
        net.minecraft.commands.CommandSource capture = new net.minecraft.commands.CommandSource() {
            @Override
            public void sendSystemMessage(net.minecraft.network.chat.Component message) {
                lines.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        var source = player.createCommandSourceStack().withSource(capture).withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS);
        player.getServer().getCommands().performPrefixedCommand(source, "void_reclaimer link drone " + player.getScoreboardName());
        return lines;
    }

    /**
     * {@code link drone} (the owner's idea n1117e-link-drone-readout): flown, it shows the drone tag the link took, with the drone's stack,
     * battery and job; left, its row, its outbox's tag and the live drone, each at the new number, with the same stack, battery and job.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void linkDroneShowsTheTagsTheLinkKeepsBesideTheLiveDrone(GameTestHelper helper) {
        BlockPos origin = new BlockPos(165_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            ServerLevel level = player.serverLevel();
            helper.assertTrue(linkDrone(player).equals(List.of("No helper drone in the link state.")), "with no drone: " + linkDrone(player));
            HelperLinks job = new HelperLinks(Optional.of(origin.offset(-6, 0, 0)), Optional.of(origin.offset(6, 0, 0))).madeIn(level.dimension());
            HelperDrone drone = HelperDrone.spawn(level, player.position().add(0.0, 0.0, 4.0), job, player.getUUID());
            drone.setCarried(new ItemStack(Items.COBBLESTONE, 5));
            drone.setBattery(0.5f);
            String id = drone.getUUID().toString().substring(0, 8);
            String held = "carrying 5 minecraft:cobblestone, battery 50%, job ferry";
            helper.assertTrue(Links.link(player, drone) == Links.Result.LINKED, "no link to the drone");
            List<String> flown = linkDrone(player);
            // The tag the link took is the drone's as it was: its own old number (the link holds the new one) and no stack, which is in
            // slot 0 of the body worn (Links.link).
            helper.assertTrue(flown.size() == 3 && flown.get(0).startsWith("Flown now: drone " + id + " at link 1;")
                            && flown.get(0).contains("its tag as the link took it: link 0, carrying nothing, battery 50%, job ferry, at ")
                            && flown.get(1).startsWith("Drone " + id + ": its row at link 1") && flown.get(1).endsWith(", flown now")
                            && flown.get(2).equals("  Live: none loaded in " + level.dimension().location() + " (it is the body flown)"),
                    "flown, link drone says " + flown);
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
            List<String> left = linkDrone(player);
            helper.assertTrue(left.size() == 3 && left.get(0).startsWith("Drone " + id + ": its row at link 1") && !left.get(0).contains("flown")
                            && left.get(1).startsWith("  Its outbox at link 1") && left.get(1).contains("; its tag: link 1, " + held)
                            && left.get(2).startsWith("  Live: link 1, " + held),
                    "left, link drone says " + left);
            done(helper, player, origin);
        });
    }

    /**
     * Reached by its id, as the seat's picker will, a drone is linked like a shell. A drone body that dies wakes the player at home and
     * leaves a wreck holding the Helper Drone item, the stack and what else it held (a main body's issued part too), and nothing of the
     * body; no drone is left.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aDroneBodyThatDiesLeavesAWreckHoldingTheDroneAndItsStack(GameTestHelper helper) {
        BlockPos origin = new BlockPos(162_200, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            ServerLevel level = player.serverLevel();
            HelperDrone drone = HelperDrone.spawn(level, player.position().add(0.0, 0.0, 4.0), HelperLinks.EMPTY, player.getUUID());
            drone.setCarried(new ItemStack(Items.COBBLESTONE, 5));
            UUID id = drone.getUUID();
            Vec3 at = drone.position();
            AtomicReference<Links.Result> result = new AtomicReference<>();
            ShellReach.request(player, id, 100, result::set);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(result.get() != null, "the link by id has not ended"))
                    .thenExecute(() -> {
                        helper.assertTrue(result.get() == Links.Result.LINKED, "the link by id ended " + result.get());
                        // A part of the main body's own issue, carried in the drone body: leaving would take it home, so its wreck keeps it.
                        player.getInventory().setItem(1, IssuedParts.issue(new ItemStack(ModItems.THRUSTER_MK1.get()), IssuedParts.current(player)));
                        player.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
                        helper.assertTrue(player.isAlive(), "the player died in the drone body");
                    })
                    .thenWaitUntil(() -> helper.assertFalse(Links.state(player).linked(), "still in the drone body"))
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(level.getEntity(id) instanceof BodyHost wreck && wreck.role() == HostRole.WRECK, "no wreck where the drone body died");
                        BodyHost wreck = (BodyHost) level.getEntity(id);
                        helper.assertTrue(wreck.position().distanceTo(at) < 0.01, "the wreck is at " + wreck.position());
                        helper.assertTrue(level.getEntitiesOfClass(HelperDrone.class, new AABB(origin).inflate(32.0)).isEmpty(), "a drone is left");
                        helper.assertTrue(Links.state(player).known(id).filter(row -> row.wrecked() && !row.drone()).isPresent(),
                                "the list does not say wreck: " + Links.state(player).known(id));
                        helper.assertTrue(ItemCensus.nearby(player, 16.0).total() == 0, "items fell");
                        ItemCensus before = ItemCensus.of(player);
                        wreck.interact(player, InteractionHand.MAIN_HAND);
                        Map<String, Integer> salvaged = ItemCensus.of(player).since(before);
                        // A Helper Drone item's census name carries its links' hash: count it by the item's own id.
                        String droneItem = ModItems.HELPER_DRONE.getId().toString();
                        int drones = salvaged.entrySet().stream().filter(entry -> entry.getKey().startsWith(droneItem)).mapToInt(Map.Entry::getValue).sum();
                        String thrusterItem = ModItems.THRUSTER_MK1.getId().toString();
                        int thrusters = salvaged.entrySet().stream().filter(entry -> entry.getKey().startsWith(thrusterItem)).mapToInt(Map.Entry::getValue).sum();
                        helper.assertTrue(drones == 1 && salvaged.getOrDefault("minecraft:cobblestone", 0) == 5 && thrusters == 1 && salvaged.size() == 3,
                                "salvaged " + salvaged + ", not the drone, its stack and the main body's thruster, and nothing of the drone body");
                        done(helper, player, origin);
                    });
        });
    }

    /**
     * A drone put back goes on with its job at once, so its outbox follows it (the outbox's one look a session would otherwise make it
     * again where it was left, beside itself), and picked up before the outbox ends it takes its outbox with it, so nothing makes it again.
     * A drone left in another dimension than its links were made in comes back with no job, as a drone is never released there.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDroneLeftTakesItsOutboxAlongAndAPickUpEndsIt(GameTestHelper helper) {
        BlockPos origin = new BlockPos(162_400, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            ServerLevel level = player.serverLevel();
            HelperLinks elsewhere = new HelperLinks(Optional.of(origin.offset(-6, 0, 0)), Optional.of(origin.offset(6, 0, 0))).madeIn(net.minecraft.world.level.Level.OVERWORLD);
            HelperDrone drone = HelperDrone.spawn(level, player.position().add(0.0, 0.0, 4.0), elsewhere, player.getUUID());
            drone.setCarried(new ItemStack(Items.COBBLESTONE, 5));
            UUID id = drone.getUUID();
            helper.assertTrue(Links.link(player, drone) == Links.Result.LINKED, "no link to the drone");
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
            HelperDrone back = (HelperDrone) level.getEntity(id);
            helper.assertTrue(back != null && back.links().equals(HelperLinks.EMPTY), "a drone left in deep space kept links made in the overworld: "
                    + (back == null ? null : back.links()));
            Vec3 away = back.position().add(40.0, 0.0, 0.0);
            back.teleportTo(away.x, away.y, away.z);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).outbox(id).filter(outbox -> outbox.at().position().distanceTo(away) < 1.0).isPresent(),
                            "the outbox stayed where the drone was left: " + Links.state(player).outbox(id)))
                    .thenExecute(() -> {
                        player.setShiftKeyDown(true);
                        back.interact(player, InteractionHand.MAIN_HAND);
                        player.setShiftKeyDown(false);
                        helper.assertTrue(back.isRemoved(), "the drone was not picked up");
                        helper.assertTrue(Links.state(player).outbox(id).isEmpty() && Links.state(player).known(id).isEmpty(),
                                "the drone's outbox or row outlived it: " + Links.state(player).outbox(id) + " " + Links.state(player).known(id));
                        Outboxes.lookAgain(id);
                    })
                    .thenExecuteAfter(45, () -> {
                        helper.assertTrue(level.getEntity(id) == null, "the picked-up drone was made again");
                        done(helper, player, origin);
                    });
        });
    }

    private static final UUID RESTART_PLAYER = new UUID(0x7E57L, 0xD20E3L);
    private static final BlockPos RESTART_SPOT = new BlockPos(162_600, 80, 0);

    /** A drone on disk for real, then taken over, and a crash: the drone's old copy is still on disk, and the player file has the link. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aFlownDroneOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, RESTART_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, RESTART_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, RESTART_SPOT.getX() + 0.5, RESTART_SPOT.getY(), RESTART_SPOT.getZ() - 3.5, 0f, 0f);
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(RESTART_SPOT), HelperLinks.EMPTY, player.getUUID());
            drone.setCarried(new ItemStack(Items.COBBLESTONE, 5));
            space.save(null, true, false);
            helper.assertTrue(Links.link(player, drone) == Links.Result.LINKED, "no link to the drone");
            RestartTests.crash();
        });
    }

    /** After the crash the player is still in the drone body, the old copy has gone, and leaving makes the drone again with its stack. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aFlownDroneOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, RESTART_PLAYER);
        helper.assertTrue(Links.state(player).link().filter(LinkState.Link::flyingADrone).isPresent(), "the player file came back without the drone's link");
        UUID id = Links.state(player).link().orElseThrow().shell();
        AABB around = new AABB(RESTART_SPOT).inflate(32.0);
        TestAreas.inEntityTickingArea(helper, space, RESTART_SPOT, 1, () -> helper.startSequence()
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertTrue(space.getEntitiesOfClass(HelperDrone.class, around).isEmpty(), "the drone's old copy is still there beside the link");
                    helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                    List<HelperDrone> drones = space.getEntitiesOfClass(HelperDrone.class, around);
                    helper.assertTrue(drones.size() == 1 && drones.get(0).getUUID().equals(id), "there are " + drones.size() + " drones, not the one flown");
                    HelperDrone drone = drones.get(0);
                    helper.assertTrue(drone.linkEpoch() == 1L && drone.carried().is(Items.COBBLESTONE) && drone.carried().getCount() == 5,
                            "the drone came back at number " + drone.linkEpoch() + " carrying " + drone.carried());
                    done(helper, player, RESTART_SPOT);
                }));
    }
}
