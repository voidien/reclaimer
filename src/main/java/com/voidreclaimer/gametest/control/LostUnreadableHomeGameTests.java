package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.debug.HomeBreak;
import com.voidreclaimer.debug.ItemCensus;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.BodySnapshot;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModDamageTypes;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.SpawnHandler;
import com.voidreclaimer.tether.TetherData;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A body lost while the main body in the link can't be read (known issue L123; the owner's answer on row n1121b-lost-unreadable-home,
 * 2026-12-03, "Wreck + starter shell"): it becomes a wreck as any lost body does, or is gone for good, and the player goes on, still
 * linked, in a new starter shell, never left standing at 1 health with every hit cancelled again. The HUD says the main body can't be
 * read, and the wake waits until it is mended.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LostUnreadableHomeGameTests {
    private static final Vec3 AWAY = new Vec3(0.0, 0.0, 4.0);

    private LostUnreadableHomeGameTests() {}

    private static CommandSourceStack source(ServerPlayer player) {
        return player.createCommandSourceStack().withPermission(4).withSuppressedOutput();
    }

    /** A player linked, with no seat, to a Drone shell carrying cobblestone, and a Mech main body: both bodies have something in them. */
    private static void linked(GameTestHelper helper, BlockPos origin, TestBody test) {
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            BodyHost shell = BodyHost.spawn(level, player.position().add(AWAY), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            ListTag hold = new ListTag();
            CompoundTag stack = (CompoundTag) new ItemStack(Items.COBBLESTONE, 5).save(player.registryAccess());
            stack.putByte("Slot", (byte) 0);
            hold.add(stack);
            shell.setItems(hold);
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Items.EMERALD, 3));
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            test.run(player, level, shell.getUUID());
        });
    }

    @FunctionalInterface
    private interface TestBody {
        void run(ServerPlayer player, ServerLevel level, UUID shell);
    }

    private static void finish(GameTestHelper helper, ServerPlayer player, ServerLevel level, UUID... ids) {
        level.getEntitiesOfClass(BodyHost.class, new AABB(player.blockPosition()).inflate(16.0)).forEach(Entity::discard);
        finishAway(helper, player, level, ids);
    }

    /** {@link #finish} for a player who ended somewhere shared (the spawn): only the bodies named go. */
    private static void finishAway(GameTestHelper helper, ServerPlayer player, ServerLevel level, UUID... ids) {
        for (UUID id : ids) {
            Entity entity = level.getEntity(id);
            if (entity != null) {
                entity.discard();
            }
        }
        LinkState state = Links.state(player);
        state.link().map(LinkState.Link::shell).map(level::getEntity).ifPresent(Entity::discard);
        player.getInventory().clearContent();
        player.setData(ModAttachments.LINK, LinkState.NONE);
        TestPlayers.remove(player);
        helper.succeed();
    }

    /** What a new starter shell holds: the starter Drone of the player's issue, each part marked the shell's own, and nothing else. */
    private static ItemCensus starter(ServerPlayer player) {
        BodySnapshot fresh = new BodySnapshot(Bodies.starterShell(IssuedParts.current(player)), EnergyData.createDefault(), TetherData.NONE, new ListTag(), 0, 1f,
                new ListTag());
        return ItemCensus.of(fresh, player.registryAccess());
    }

    /** What a wreck holds, by kind. */
    private static ItemCensus holds(ServerPlayer player, BodyHost wreck) {
        return ItemCensus.of(new BodySnapshot(BodyData.EMPTY, EnergyData.createDefault(), TetherData.NONE, wreck.items(), 0, 1f, new ListTag()),
                player.registryAccess());
    }

    /** How many of the stacks a wreck holds still carry the mark of a new starter shell's own part. */
    private static long marked(ServerPlayer player, BodyHost wreck) {
        long count = 0;
        for (int i = 0; i < wreck.items().size(); i++) {
            count += ItemStack.parseOptional(player.registryAccess(), wreck.items().getCompound(i)).has(ModDataComponents.STARTER_SHELL.get()) ? 1 : 0;
        }
        return count;
    }

    /** A part a new starter shell was made with, as one taken off it into the hold: still marked. */
    private static ItemStack markedPart(int issue) {
        return IssuedParts.starterShell(IssuedParts.issue(new ItemStack(ModItems.THRUSTER_MK1.get()), issue));
    }

    /** The keys of the link's chat lines (not the action bar, nor what every player hears, a join) the recording holds, oldest first. */
    private static List<String> chatKeys(List<net.minecraft.network.protocol.Packet<?>> said) {
        return said.stream().filter(packet -> packet instanceof ClientboundSystemChatPacket chat && !chat.overlay())
                .map(packet -> ((ClientboundSystemChatPacket) packet).content().getContents() instanceof TranslatableContents words ? words.getKey() : "?")
                .filter(key -> key.startsWith("message.void_reclaimer.link."))
                .toList();
    }

    private static final String LOST_LINE = "message.void_reclaimer.link.lost_new_shell";
    private static final String AWAY_LINE = "message.void_reclaimer.link.lost_new_shell_away";

    /** The link events {@code player} was told after the first {@code before}. */
    private static List<String> eventsSince(ServerPlayer player, int before) {
        List<String> all = TestEventListeners.LINK_EVENTS.getOrDefault(player.getUUID(), List.of());
        return List.copyOf(all.subList(Math.min(before, all.size()), all.size()));
    }

    private static int eventCount(ServerPlayer player) {
        return TestEventListeners.LINK_EVENTS.getOrDefault(player.getUUID(), List.of()).size();
    }

    /** The player is linked, and not to {@code lost}: a move took them on. */
    private static void movedOn(GameTestHelper helper, ServerPlayer player, UUID lost) {
        helper.assertTrue(Links.state(player).link().filter(link -> !link.shell().equals(lost)).isPresent(),
                "still in the lost shell, at " + player.getHealth() + " health");
    }

    /** How long, in ticks, the HUD's flag may take to follow the link by itself: the readout runs once a second. */
    private static final int READOUT_TICKS = 25;

    /** The player is linked to a new starter shell, with the main body's tag kept as it was, unreadable, and the HUD's flag up. */
    private static UUID inANewStarterShell(GameTestHelper helper, ServerPlayer player, UUID lost, CompoundTag brokenHome, int issue) {
        LinkState.Link link = Links.state(player).link().orElse(null);
        helper.assertTrue(link != null, "the link ended: the player woke into a main body nobody can read");
        UUID fresh = link.shell();
        helper.assertTrue(!fresh.equals(lost), "the link is still to the lost body");
        helper.assertTrue(link.home().equals(brokenHome), "the main body's tag was touched");
        helper.assertTrue(!link.flyingADrone(), "the new shell is flown as a drone");
        helper.assertTrue(IssuedParts.current(player) == issue, "a new starter issue was taken: the main body's parts would no longer fit it");
        helper.assertTrue(ItemCensus.of(player).counts().equals(starter(player).counts()),
                "the new shell is not a bare starter shell: " + ItemCensus.of(player).counts() + ", a starter holds " + starter(player).counts());
        helper.assertTrue(player.getHealth() == player.getMaxHealth() && player.getHealth() > 1f, "the new shell stands at " + player.getHealth() + " health");
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        helper.assertTrue(energy.energy() >= energy.capacity() - 0.01f, "the new shell is not fully charged: " + energy);
        LinkState.KnownShell row = Links.state(player).known(fresh).orElse(null);
        helper.assertTrue(row != null && !row.wrecked() && !row.gone() && !row.drone(), "the new shell is not on the list as a shell: " + row);
        helper.assertTrue(player.getData(ModAttachments.HOME_UNREADABLE), "the HUD is not told the main body can't be read");
        return fresh;
    }

    /**
     * A shell lost while the main body in the link can't be read becomes a wreck with everything it carried, and the player goes on in a
     * new starter shell beside it, at full health, still linked with the main body's tag as it was: a second hit is an ordinary hit, not
     * another cancelled death at 1 health. The wake waits while the main body can't be read; mended, it wakes, and the starter shell is
     * left in the world as any shell is.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShellLostWithAnUnreadableMainBodyLeavesAWreckAndANewStarterShell(GameTestHelper helper) {
        linked(helper, new BlockPos(731_000, 80, 0), (player, level, lost) -> {
            ItemCensus carried = ItemCensus.of(player);
            int issue = IssuedParts.current(player);
            helper.assertTrue(HomeBreak.breakHome(source(player), player) == 1, "break-home refused");
            CompoundTag broken = Links.state(player).link().orElseThrow().home();
            ItemCensus home = ItemCensus.inLink(player);
            Vec3 where = player.position();
            long[] since = {helper.getTick()};
            int heard = eventCount(player);
            UUID[] fresh = new UUID[1];
            var said = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
            helper.startSequence()
                    // The readout finds the broken main body by itself, once a second, before anything is lost.
                    .thenWaitUntil(() -> helper.assertTrue(player.getData(ModAttachments.HOME_UNREADABLE), "the HUD is never told the main body can't be read"))
                    .thenExecute(() -> {
                        helper.assertTrue(helper.getTick() - since[0] <= READOUT_TICKS, "the HUD was told after " + (helper.getTick() - since[0]) + " ticks");
                        player.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
                        helper.assertTrue(player.isAlive(), "the player died in the shell");
                    })
                    .thenWaitUntil(() -> movedOn(helper, player, lost))
                    .thenExecute(() -> {
                        fresh[0] = inANewStarterShell(helper, player, lost, broken, issue);
                        helper.assertTrue(level.getEntity(lost) instanceof BodyHost wreck && wreck.role() == HostRole.WRECK, "no wreck where the shell was lost");
                        BodyHost wreck = (BodyHost) level.getEntity(lost);
                        helper.assertTrue(Links.state(player).known(lost).filter(LinkState.KnownShell::wrecked).isPresent(), "the list does not say wreck");
                        helper.assertTrue(player.position().distanceTo(wreck.position()) < 0.5 && player.position().distanceTo(where) < 0.5,
                                "the new shell is not beside the wreck: " + player.position() + ", the wreck at " + wreck.position());
                        helper.assertTrue(ItemCensus.inLink(player).counts().equals(home.counts()), "the main body in the link changed");
                        helper.assertTrue(ItemCensus.nearby(player, 16.0).total() == 0, "items fell");
                        helper.assertTrue(player.getData(ModAttachments.DEATH_MARKER).pos().isEmpty(), "a death marker was set");
                        helper.assertTrue(holds(player, wreck).counts().equals(carried.counts()),
                                "the wreck holds " + holds(player, wreck).counts() + ", the shell held " + carried.counts());
                        // A loss told as a hop, saying so: not gone for good (the owner's answer of 2026-12-03).
                        helper.assertTrue(eventsSince(player, heard).equals(List.of("hopped from " + lost + " lost")), "reported " + eventsSince(player, heard));
                        helper.assertTrue(chatKeys(said).equals(List.of(LOST_LINE)), "the chat said " + chatKeys(said) + ", not that the new shell is beside the wreck");
                        TestPlayers.stopRecording(player);

                        // A hit is a hit again: no death to cancel, so the health drops and stays.
                        float full = player.getHealth();
                        // The cancelled death's own hit leaves the usual moment of invulnerability, and a new test player its spawn's,
                        // so the hit is one that passes both, as the lethal one did.
                        player.hasChangedDimension();
                        player.invulnerableTime = 0;
                        player.hurt(level.damageSources().genericKill(), 1f);
                        helper.assertTrue(player.getHealth() < full && player.getHealth() > 1f, "a hit left " + player.getHealth() + " health of " + full);

                        helper.assertTrue(Links.wake(player) == Links.Result.HOME_UNREADABLE, "woke into a main body nobody can read");
                        // One of the starter shell's parts taken off into its hold: still marked, left in the shell by the wake.
                        player.getInventory().setItem(1, markedPart(issue));
                        helper.assertTrue(HomeBreak.mendHome(source(player), player) == 1, "mend-home refused");
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "the mended main body did not wake");
                        helper.assertTrue(level.getEntity(fresh[0]) instanceof BodyHost left && left.role() == HostRole.SHELL, "the starter shell was not left in the world");
                        since[0] = helper.getTick();
                    })
                    // And the readout lets the line go by itself once the player is home.
                    .thenWaitUntil(() -> helper.assertFalse(player.getData(ModAttachments.HOME_UNREADABLE), "the HUD still says the main body can't be read"))
                    .thenExecute(() -> {
                        helper.assertTrue(helper.getTick() - since[0] <= READOUT_TICKS, "the HUD let go after " + (helper.getTick() - since[0]) + " ticks");
                        // A scrap is not a loss: the starter shell's parts stay in its wreck, without the mark, a spare set of the issue.
                        BodyHost left = (BodyHost) level.getEntity(fresh[0]);
                        ListTag spare = new ListTag();
                        spare.add(IssuedParts.issue(new ItemStack(ModItems.THRUSTER_MK1.get()), issue).save(player.registryAccess()));
                        ItemCensus parts = ItemCensus.of(new BodySnapshot(Bodies.starter(IssuedParts.current(player)), EnergyData.createDefault(), TetherData.NONE,
                                spare, 0, 1f, new ListTag()), player.registryAccess());
                        player.setShiftKeyDown(true);
                        left.interact(player, InteractionHand.MAIN_HAND);
                        player.setShiftKeyDown(false);
                        helper.assertTrue(left.role() == HostRole.WRECK, "the starter shell was not scrapped");
                        helper.assertTrue(holds(player, left).counts().equals(parts.counts()),
                                "the scrapped starter shell holds " + holds(player, left).counts() + ", not its parts and the one carried, unmarked, " + parts.counts());
                        helper.assertTrue(marked(player, left) == 0, "a scrapped starter shell's parts, or the one it carried, still carry the mark");
                        finish(helper, player, level, lost, fresh[0]);
                    });
        });
    }

    /**
     * Gone for good (a black hole's edge, {@code #void_reclaimer:leaves_no_wreck}) with the main body unreadable: no wreck, the list marks
     * it gone, and the new starter shell starts where a wake would have gone, not at the edge that took the last one.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShellGoneForGoodWithAnUnreadableMainBodyStartsANewShellWhereAWakeWouldGo(GameTestHelper helper) {
        linked(helper, new BlockPos(732_000, 80, 0), (player, level, lost) -> {
            int issue = IssuedParts.current(player);
            LinkState.Place from = Links.state(player).link().orElseThrow().from();
            helper.assertTrue(HomeBreak.breakHome(source(player), player) == 1, "break-home refused");
            CompoundTag broken = Links.state(player).link().orElseThrow().home();
            int heard = eventCount(player);
            player.hurt(level.damageSources().source(ModDamageTypes.BLACK_HOLE), Float.MAX_VALUE);
            helper.assertTrue(player.isAlive(), "the player died in the shell");
            helper.startSequence()
                    .thenWaitUntil(() -> movedOn(helper, player, lost))
                    .thenExecute(() -> {
                        UUID fresh = inANewStarterShell(helper, player, lost, broken, issue);
                        helper.assertTrue(eventsSince(player, heard).equals(List.of("hopped from " + lost + " lost gone")), "reported " + eventsSince(player, heard));
                        helper.assertTrue(level.getEntity(lost) == null, "a shell gone for good left something in the world: " + level.getEntity(lost));
                        helper.assertTrue(Links.state(player).known(lost).filter(LinkState.KnownShell::gone).isPresent(), "the list does not say gone");
                        helper.assertTrue(Links.state(player).outbox(lost).isEmpty(), "a shell gone for good is in the outbox");
                        helper.assertTrue(player.position().distanceTo(from.position()) < 0.5,
                                "the new shell is not where a wake would go: " + player.position() + ", not " + from.position());
                        finish(helper, player, level, lost, fresh);
                    });
        });
    }

    /**
     * The way L123 was found (stuck-drone-body): from a drone body with a main body that can't be read, a hop to a shell goes, and that
     * shell lost then leaves a wreck and a new starter shell, not the old trap. The drone is back at its job from the hop, and the events
     * say the player hopped from the lost shell to the new one, with no end.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShellHoppedToFromAStuckDroneBodyLeavesAWreckAndANewStarterShell(GameTestHelper helper) {
        LinkHopGameTests.linkedAtASeat(helper, new BlockPos(733_000, 80, 0), true, (scene, sequence) -> sequence.thenExecute(() -> {
            ServerPlayer player = scene.player();
            ServerLevel level = scene.level();
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(scene.seat()).add(-4.0, 2.0, 0.0), HelperLinks.EMPTY, player.getUUID());
            drone.setCarried(new ItemStack(Items.COBBLESTONE, 4));
            UUID droneId = drone.getUUID();
            int issue = IssuedParts.current(player);
            helper.assertTrue(Links.hop(player, drone) == Links.Result.LINKED, "no hop to the drone");
            helper.assertTrue(HomeBreak.breakHome(source(player), player) == 1, "break-home refused");
            CompoundTag broken = Links.state(player).link().orElseThrow().home();
            UUID shell = scene.first();
            helper.assertTrue(Links.hop(player, (BodyHost) level.getEntity(shell)) == Links.Result.LINKED, "no hop from the stuck drone body to a shell");
            List<String> heard = List.copyOf(scene.events());
            player.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            helper.assertTrue(player.isAlive(), "the player died in the shell");
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).link().filter(link -> !link.shell().equals(shell)).isPresent(),
                            "still in the lost shell, at " + player.getHealth() + " health"))
                    .thenExecute(() -> {
                        UUID fresh = inANewStarterShell(helper, player, shell, broken, issue);
                        helper.assertTrue(level.getEntity(shell) instanceof BodyHost wreck && wreck.role() == HostRole.WRECK, "no wreck where the shell was lost");
                        helper.assertTrue(level.getEntity(droneId) instanceof HelperDrone back && back.carried().getCount() == 4, "the drone is not back with its stack");
                        List<String> events = scene.events().subList(heard.size(), scene.events().size());
                        helper.assertTrue(events.equals(List.of("hopped from " + shell + " lost")), "reported " + events + " for the lost shell");
                        helper.assertTrue(Links.wake(player) == Links.Result.HOME_UNREADABLE, "woke into a main body nobody can read");
                        Entity wreck = level.getEntity(shell);
                        if (wreck != null) {
                            wreck.discard();
                        }
                        Entity left = level.getEntity(fresh);
                        if (left != null) {
                            left.discard();
                        }
                        level.getEntity(droneId).discard();
                        player.getInventory().clearContent();
                        scene.finish(helper);
                    });
        }));
    }

    /**
     * Two losses queued in one tick (a lethal hit, then a black hole's damage, which passes the cooldown): the first leaves the wreck and
     * the new starter shell, and the second, for the body already lost, does nothing. It must not lose the new shell, which was never
     * hit: one wreck, one starter shell, one event.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void twoLossesInOneTickLeaveOneWreckAndOneStarterShell(GameTestHelper helper) {
        linked(helper, new BlockPos(734_000, 80, 0), (player, level, lost) -> {
            int issue = IssuedParts.current(player);
            helper.assertTrue(HomeBreak.breakHome(source(player), player) == 1, "break-home refused");
            CompoundTag broken = Links.state(player).link().orElseThrow().home();
            int heard = eventCount(player);
            player.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            player.hurt(level.damageSources().source(ModDamageTypes.BLACK_HOLE), Float.MAX_VALUE);
            helper.assertTrue(player.getLastDamageSource() != null && player.getLastDamageSource().is(ModDamageTypes.BLACK_HOLE),
                    "the second hit did not land, so there is no second loss to test");
            helper.assertTrue(player.isAlive(), "the player died in the shell");
            helper.startSequence()
                    .thenWaitUntil(() -> movedOn(helper, player, lost))
                    .thenIdle(2)
                    .thenExecute(() -> {
                        UUID fresh = inANewStarterShell(helper, player, lost, broken, issue);
                        helper.assertTrue(eventsSince(player, heard).equals(List.of("hopped from " + lost + " lost")),
                                "reported " + eventsSince(player, heard) + ": the second loss landed on the new shell");
                        helper.assertTrue(level.getEntity(lost) instanceof BodyHost wreck && wreck.role() == HostRole.WRECK, "no wreck where the shell was lost");
                        helper.assertTrue(Links.state(player).shells().stream().filter(row -> !row.shell().equals(lost) && !row.shell().equals(fresh)).findAny().isEmpty(),
                                "the list has another body: " + Links.state(player).shells());
                        finish(helper, player, level, lost, fresh);
                    });
        });
    }

    /**
     * A new starter shell lost in its turn (the owner's answer of 2026-12-03): its wreck leaves out the parts it was made with, as a flown
     * drone body's does, and keeps what the player put into it. And it was lost within a second of being made, so the next starts at the
     * spawn, not where the last two were taken: what took them there is not given a new body every tick.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStarterShellLostLeavesItsOwnPartsOutAndTheNextWithinASecondStartsAtTheSpawn(GameTestHelper helper) {
        linked(helper, new BlockPos(735_000, 80, 0), (player, level, lost) -> {
            helper.assertTrue(HomeBreak.breakHome(source(player), player) == 1, "break-home refused");
            int heard = eventCount(player);
            UUID[] first = new UUID[1];
            var said = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
            player.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            helper.startSequence()
                    .thenWaitUntil(() -> movedOn(helper, player, lost))
                    .thenExecute(() -> {
                        first[0] = Links.state(player).link().orElseThrow().shell();
                        player.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 7));
                        player.getInventory().setItem(1, markedPart(IssuedParts.current(player)));
                        player.hasChangedDimension();
                        player.invulnerableTime = 0;
                        player.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
                    })
                    .thenWaitUntil(() -> movedOn(helper, player, first[0]))
                    .thenExecute(() -> {
                        UUID next = Links.state(player).link().orElseThrow().shell();
                        helper.assertTrue(level.getEntity(first[0]) instanceof BodyHost wreck && wreck.role() == HostRole.WRECK, "no wreck where the starter shell was lost");
                        BodyHost wreck = (BodyHost) level.getEntity(first[0]);
                        ListTag putIn = new ListTag();
                        putIn.add(new ItemStack(Items.COBBLESTONE, 7).save(player.registryAccess()));
                        putIn.add(IssuedParts.issue(new ItemStack(ModItems.THRUSTER_MK1.get()), IssuedParts.current(player)).save(player.registryAccess()));
                        ItemCensus carried = ItemCensus.of(new BodySnapshot(BodyData.EMPTY, EnergyData.createDefault(), TetherData.NONE, putIn, 0, 1f, new ListTag()),
                                player.registryAccess());
                        helper.assertTrue(holds(player, wreck).counts().equals(carried.counts()),
                                "the starter shell's wreck holds " + holds(player, wreck).counts() + ", not only what was put into it, unmarked: " + carried.counts());
                        helper.assertTrue(marked(player, wreck) == 0, "the starter shell's wreck holds a marked part");
                        helper.assertTrue(chatKeys(said).equals(List.of(LOST_LINE, AWAY_LINE)),
                                "the chat said " + chatKeys(said) + ": the second shell, at the spawn, is not beside its wreck");
                        TestPlayers.stopRecording(player);
                        helper.assertTrue(player.level().dimension() == ModDimensions.DEEP_SPACE && player.position().distanceTo(SpawnHandler.spawnPosition()) < 0.5,
                                "a second new shell within a second is not at the spawn: " + player.position() + ", the spawn " + SpawnHandler.spawnPosition());
                        helper.assertTrue(eventsSince(player, heard).equals(List.of("hopped from " + lost + " lost", "hopped from " + first[0] + " lost")),
                                "reported " + eventsSince(player, heard));
                        Entity old = level.getEntity(lost);
                        if (old != null) {
                            old.discard();
                        }
                        wreck.discard();
                        finishAway(helper, player, player.serverLevel(), next);
                    });
        });
    }

    /**
     * A shell gone for good with its link's start inside a black hole's edge (a seat aboard a ship the black hole took): the new starter
     * shell starts at the first place a wake would go that lies outside every black hole's reach (here the spawn), not at the start, where
     * the edge would take it at once, and the next, with no end. And it is not taken there.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShellGoneWithItsStartInsideABlackHoleStartsANewShellClearOfIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        linked(helper, new BlockPos(736_000, 80, 0), (player, level, lost) -> {
            LinkState.Link link = Links.state(player).link().orElseThrow();
            LinkState.Place inside = new LinkState.Place(space.dimension(), hole.centre().add(0.0, 0.0, hole.edge() * 0.5), 0f, 0f);
            player.setData(ModAttachments.LINK, Links.state(player).withLink(new LinkState.Link(link.shell(), link.epoch(), link.home(), inside, link.seat(),
                    link.since(), link.shielded(), link.seatEnd(), link.drone(), link.aboard())));
            helper.assertTrue(HomeBreak.breakHome(source(player), player) == 1, "break-home refused");
            int heard = eventCount(player);
            UUID[] fresh = new UUID[1];
            player.hurt(level.damageSources().source(ModDamageTypes.BLACK_HOLE), Float.MAX_VALUE);
            helper.startSequence()
                    .thenWaitUntil(() -> movedOn(helper, player, lost))
                    .thenExecute(() -> {
                        fresh[0] = Links.state(player).link().orElseThrow().shell();
                        double out = player.position().distanceTo(hole.centre());
                        helper.assertTrue(out > hole.reach(), "the new shell starts " + out + " blocks from the black hole, within its reach " + hole.reach());
                        helper.assertTrue(player.position().distanceTo(SpawnHandler.spawnPosition()) < 0.5,
                                "the new shell is not at the spawn, the first place clear of it: " + player.position());
                        for (int i = 0; i < 3; i++) {
                            player.doTick();
                        }
                    })
                    // A take only queues a move, which runs at the end of the server's tick: after a few whole ticks one would have run.
                    .thenIdle(5)
                    .thenExecute(() -> {
                        helper.assertTrue(player.isAlive() && Links.state(player).link().filter(now -> now.shell().equals(fresh[0])).isPresent(),
                                "the new shell was taken too: " + Links.state(player).link());
                        helper.assertTrue(eventsSince(player, heard).equals(List.of("hopped from " + lost + " lost gone")), "reported " + eventsSince(player, heard));
                        finishAway(helper, player, player.serverLevel(), fresh[0]);
                    });
        });
    }

    /**
     * A shell lost (not gone for good) inside a black hole's reach, outside its edge: the wreck stays where the shell was lost, and the new
     * starter shell starts where a wake would go, clear of the reach, not beside the wreck, where the pull would drag a starter Drone that
     * cannot climb out to the edge. The chat says it is away from the wreck.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShellLostInsideABlackHolesReachStartsANewShellClearOfItAwayFromItsWreck(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        Vec3 inReach = hole.centre().add((hole.edge() + hole.reach()) * 0.5, 0.0, 0.0);
        TestAreas.inEntityTickingArea(helper, space, BlockPos.containing(inReach), 1, () -> linked(helper, new BlockPos(738_000, 80, 0), (player, level, lost) -> {
            LinkState.Place from = Links.state(player).link().orElseThrow().from();
            helper.assertTrue(HomeBreak.breakHome(source(player), player) == 1, "break-home refused");
            player.teleportTo(space, inReach.x, inReach.y, inReach.z, 0f, 0f);
            player.hasChangedDimension();
            player.invulnerableTime = 0;
            int heard = eventCount(player);
            var said = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
            player.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            helper.startSequence()
                    .thenWaitUntil(() -> movedOn(helper, player, lost))
                    .thenExecute(() -> {
                        UUID fresh = Links.state(player).link().orElseThrow().shell();
                        double out = player.position().distanceTo(hole.centre());
                        helper.assertTrue(out > hole.reach(), "the new shell starts " + out + " blocks from the black hole, within its reach " + hole.reach());
                        helper.assertTrue(player.position().distanceTo(from.position()) < 0.5,
                                "the new shell is not where a wake would go: " + player.position() + ", not " + from.position());
                        helper.assertTrue(space.getEntity(lost) instanceof BodyHost wreck && wreck.role() == HostRole.WRECK
                                        && wreck.position().distanceTo(hole.centre()) < hole.reach(),
                                "no wreck where the shell was lost, in the reach: " + space.getEntity(lost));
                        helper.assertTrue(eventsSince(player, heard).equals(List.of("hopped from " + lost + " lost")), "reported " + eventsSince(player, heard));
                        helper.assertTrue(chatKeys(said).equals(List.of(AWAY_LINE)), "the chat said " + chatKeys(said) + ", not that the new shell is away from the wreck");
                        TestPlayers.stopRecording(player);
                        space.getEntity(lost).discard();
                        finish(helper, player, level, fresh);
                    });
        }));
    }

    private static final UUID RESTART_PLAYER = new UUID(0x7E57L, 0xA123L);
    private static final BlockPos RESTART_SPOT = new BlockPos(737_000, 80, 0);

    /**
     * Across a crash: a shell lost with the main body unreadable, then the JVM ends at once. The player file and the outbox were saved with
     * the move, the chunk was not: the wreck comes back from the outbox, holding what the shell carried, and the player is linked to the
     * new starter shell, wearing one starter kit and no more.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShellLostWithAnUnreadableHomeBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, RESTART_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, RESTART_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, RESTART_SPOT.getX() + 0.5, RESTART_SPOT.getY(), RESTART_SPOT.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            BodyHost shell = BodyHost.spawn(space, player.position().add(AWAY), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            ListTag hold = new ListTag();
            CompoundTag stack = (CompoundTag) new ItemStack(Items.COBBLESTONE, 5).save(player.registryAccess());
            stack.putByte("Slot", (byte) 0);
            hold.add(stack);
            shell.setItems(hold);
            UUID lost = shell.getUUID();
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            player.getInventory().clearContent();
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            helper.assertTrue(HomeBreak.breakHome(source(player), player) == 1, "break-home refused");
            // Vanilla leaves a player invulnerable until the client says it has changed dimension, and a test player never says so.
            player.hasChangedDimension();
            player.hurt(space.damageSources().genericKill(), Float.MAX_VALUE);
            helper.startSequence()
                    .thenWaitUntil(() -> movedOn(helper, player, lost))
                    .thenExecute(RestartTests::crash);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShellLostWithAnUnreadableHomeAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, RESTART_PLAYER);
        LinkState state = Links.state(player);
        helper.assertTrue(state.outboxes().size() == 1, "the player file holds " + state.outboxes().size() + " outboxes");
        UUID lost = state.outboxes().get(0).shell();
        LinkState.Link link = state.link().orElse(null);
        helper.assertTrue(link != null, "the link did not outlive the crash");
        helper.assertTrue(!link.shell().equals(lost), "the link is to the lost shell, not the new one");
        helper.assertTrue(BodySnapshot.load(link.home(), player.registryAccess()).isEmpty(), "the main body in the link can be read: the break was not saved");
        helper.assertTrue(state.known(lost).filter(LinkState.KnownShell::wrecked).isPresent(), "the list does not say the lost shell is a wreck");
        helper.assertTrue(state.known(link.shell()).filter(row -> !row.wrecked() && !row.gone()).isPresent(), "the new shell is not on the list as a shell");
        helper.assertTrue(ItemCensus.of(player).counts().equals(starter(player).counts()),
                "the player wears " + ItemCensus.of(player).counts() + ", not one starter kit " + starter(player).counts());
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntity(lost) instanceof BodyHost, "the wreck is lost"))
                .thenExecute(() -> {
                    BodyHost wreck = (BodyHost) space.getEntity(lost);
                    helper.assertTrue(wreck.role() == HostRole.WRECK, "it came back as a " + wreck.role());
                    int cobblestone = holds(player, wreck).counts().getOrDefault("minecraft:cobblestone", 0);
                    helper.assertTrue(cobblestone == 5, "the wreck holds " + cobblestone + " of 5 cobblestone");
                    wreck.discard();
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    helper.succeed();
                });
    }
}
