package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.debug.HomeBreak;
import com.voidreclaimer.debug.ItemCensus;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.BodySnapshot;
import com.voidreclaimer.link.HomeReadout;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModDamageTypes;
import com.voidreclaimer.tether.TetherData;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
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
        NaniteGameTests.inEntityTickingArea(helper, origin, 1, () -> {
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
        for (UUID id : ids) {
            Entity entity = level.getEntity(id);
            if (entity != null) {
                entity.discard();
            }
        }
        LinkState state = Links.state(player);
        state.link().map(LinkState.Link::shell).map(level::getEntity).ifPresent(Entity::discard);
        level.getEntitiesOfClass(BodyHost.class, new AABB(player.blockPosition()).inflate(16.0)).forEach(Entity::discard);
        player.getInventory().clearContent();
        player.setData(ModAttachments.LINK, LinkState.NONE);
        TestPlayers.remove(player);
        helper.succeed();
    }

    /** What a new starter shell holds: the starter Drone of the player's issue and nothing else. */
    private static ItemCensus starter(ServerPlayer player) {
        BodySnapshot fresh = new BodySnapshot(Bodies.starter(IssuedParts.current(player)), EnergyData.createDefault(), TetherData.NONE, new ListTag(), 0, 1f,
                new ListTag());
        return ItemCensus.of(fresh, player.registryAccess());
    }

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
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShellLostWithAnUnreadableMainBodyLeavesAWreckAndANewStarterShell(GameTestHelper helper) {
        linked(helper, new BlockPos(731_000, 80, 0), (player, level, lost) -> {
            ItemCensus carried = ItemCensus.of(player);
            int issue = IssuedParts.current(player);
            helper.assertTrue(HomeBreak.breakHome(source(player), player) == 1, "break-home refused");
            CompoundTag broken = Links.state(player).link().orElseThrow().home();
            ItemCensus home = ItemCensus.inLink(player);
            Vec3 where = player.position();
            player.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            helper.assertTrue(player.isAlive(), "the player died in the shell");
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).link().filter(link -> !link.shell().equals(lost)).isPresent(),
                            "still in the lost shell, at " + player.getHealth() + " health"))
                    .thenExecute(() -> {
                        UUID fresh = inANewStarterShell(helper, player, lost, broken, issue);
                        helper.assertTrue(level.getEntity(lost) instanceof BodyHost wreck && wreck.role() == HostRole.WRECK, "no wreck where the shell was lost");
                        BodyHost wreck = (BodyHost) level.getEntity(lost);
                        helper.assertTrue(Links.state(player).known(lost).filter(LinkState.KnownShell::wrecked).isPresent(), "the list does not say wreck");
                        helper.assertTrue(player.position().distanceTo(wreck.position()) < 0.5 && player.position().distanceTo(where) < 0.5,
                                "the new shell is not beside the wreck: " + player.position() + ", the wreck at " + wreck.position());
                        helper.assertTrue(ItemCensus.inLink(player).counts().equals(home.counts()), "the main body in the link changed");
                        helper.assertTrue(ItemCensus.nearby(player, 16.0).total() == 0, "items fell");
                        helper.assertTrue(player.getData(ModAttachments.DEATH_MARKER).pos().isEmpty(), "a death marker was set");
                        ItemCensus holds = ItemCensus.of(new BodySnapshot(BodyData.EMPTY, EnergyData.createDefault(), TetherData.NONE, wreck.items(), 0, 1f,
                                new ListTag()), player.registryAccess());
                        helper.assertTrue(holds.counts().equals(carried.counts()), "the wreck holds " + holds.counts() + ", the shell held " + carried.counts());

                        // A hit is a hit again: no death to cancel, so the health drops and stays.
                        float full = player.getHealth();
                        // The cancelled death's own hit leaves the usual moment of invulnerability, and a new test player its spawn's,
                        // so the hit is one that passes both, as the lethal one did.
                        player.hasChangedDimension();
                        player.invulnerableTime = 0;
                        player.hurt(level.damageSources().genericKill(), 1f);
                        helper.assertTrue(player.getHealth() < full && player.getHealth() > 1f, "a hit left " + player.getHealth() + " health of " + full);

                        helper.assertTrue(Links.wake(player) == Links.Result.HOME_UNREADABLE, "woke into a main body nobody can read");
                        helper.assertTrue(HomeBreak.mendHome(source(player), player) == 1, "mend-home refused");
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "the mended main body did not wake");
                        helper.assertTrue(!HomeReadout.refresh(player) && !player.getData(ModAttachments.HOME_UNREADABLE), "the HUD still says the main body can't be read");
                        helper.assertTrue(level.getEntity(fresh) instanceof BodyHost left && left.role() == HostRole.SHELL, "the starter shell was not left in the world");
                        finish(helper, player, level, lost, fresh);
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
            player.hurt(level.damageSources().source(ModDamageTypes.BLACK_HOLE), Float.MAX_VALUE);
            helper.assertTrue(player.isAlive(), "the player died in the shell");
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).link().filter(link -> !link.shell().equals(lost)).isPresent(),
                            "still in the lost shell, at " + player.getHealth() + " health"))
                    .thenExecute(() -> {
                        UUID fresh = inANewStarterShell(helper, player, lost, broken, issue);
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
                        helper.assertTrue(events.equals(List.of("hopped from " + shell)), "reported " + events + " for the lost shell");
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
}
