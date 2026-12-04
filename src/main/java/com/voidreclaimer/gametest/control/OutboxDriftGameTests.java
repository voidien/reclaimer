package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.BodySnapshot;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Outboxes;
import com.voidreclaimer.registry.ModAttachments;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A wreck rebuilt from an outbox after a crash moves as the older copy it replaces did (known issue L124). The restart pairs
 * ({@code RestartGameTests}) cannot say which way the old copy is read: in the look, just before the restore discards it, or remembered when
 * it removed itself first at its own once-a-second check. These fix the order in one tick, each way.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OutboxDriftGameTests {
    private static final Vec3 AWAY = new Vec3(0.0, 0.0, 4.0);
    private static final Vec3 OLD_DRIFT = new Vec3(0.006, -0.004, 0.0128);
    private static final long EPOCH = 5L;
    /** {@code Wrecks.DRIFT}: how fast a main body's wreck drifts, in blocks a tick. */
    private static final double DRIFT = 0.015;

    private OutboxDriftGameTests() {}

    /** A scrapped or killed shell's wreck stood still: the shell's copy, read in the look, says so. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWreckRebuiltOverAShellStandsStill(GameTestHelper helper) {
        rebuiltOver(helper, new BlockPos(80_700, 80, 12_000), HostRole.SHELL, Vec3.ZERO, true, false, Vec3.ZERO);
    }

    /** The shell removed itself at its own check before the look: what it was is remembered. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWreckRebuiltOverAShellThatWentFirstStandsStill(GameTestHelper helper) {
        rebuiltOver(helper, new BlockPos(80_900, 80, 12_000), HostRole.SHELL, Vec3.ZERO, true, true, Vec3.ZERO);
    }

    /** A main body's wreck salvaged in part drifts on, the same way and speed, as its copy in the chunk did. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWreckRebuiltOverADriftingWreckDriftsOn(GameTestHelper helper) {
        rebuiltOver(helper, new BlockPos(81_100, 80, 12_000), HostRole.WRECK, OLD_DRIFT, true, false, OLD_DRIFT);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWreckRebuiltOverADriftingWreckThatWentFirstDriftsOn(GameTestHelper helper) {
        rebuiltOver(helper, new BlockPos(81_300, 80, 12_000), HostRole.WRECK, OLD_DRIFT, true, true, OLD_DRIFT);
    }

    /** A shell that died while linked left a still wreck; its outbox is not made, and its copy from before the link says still. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShellLostWhileLinkedIsRebuiltAStillWreck(GameTestHelper helper) {
        rebuiltOver(helper, new BlockPos(81_500, 80, 12_000), HostRole.SHELL, Vec3.ZERO, false, false, Vec3.ZERO);
    }

    /** With no older copy to read, the rebuilt wreck drifts, as a main body's wreck that never reached the disk does. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWreckRebuiltWithNoOldCopyDrifts(GameTestHelper helper) {
        rebuiltOver(helper, new BlockPos(81_700, 80, 12_000), null, Vec3.ZERO, true, false, null);
    }

    /**
     * A flown drone body lost while linked left a still wreck under the drone's id, so the old copy a crash leaves is the helper drone from
     * before the link. Loaded at the look, it keeps the level from taking the wreck; it then leaves some other way than its own check (its
     * chunk unloading), and the next look rebuilds the wreck still.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDroneBodyLostWhileLinkedIsRebuiltStillOverItsDrone(GameTestHelper helper) {
        rebuiltOverADrone(helper, new BlockPos(81_900, 80, 12_000), false);
    }

    /** The helper drone removed itself at its own check before the look: a drone never drifts, so the wreck stands still. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDroneBodyLostWhileLinkedIsRebuiltStillAfterItsDroneWent(GameTestHelper helper) {
        rebuiltOverADrone(helper, new BlockPos(82_100, 80, 12_000), true);
    }

    /**
     * An old copy seen going speaks only for the look that follows. Here the look finds the shell itself, so what the old copy was is
     * forgotten: when the shell is later lost with no old copy loaded (an undock the level refused), the rebuilt wreck drifts.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anOldCopyForgottenOnceTheShellIsFound(GameTestHelper helper) {
        BlockPos origin = new BlockPos(82_300, 80, 12_000);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            UUID id = new UUID(origin.getX(), 12_000L);
            Vec3 spot = player.position().add(AWAY);
            BodyHost old = BodyHost.spawnWithId(level, spot, HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID(), id);
            old.setEpoch(EPOCH - 1);
            LinkState.Place at = new LinkState.Place(level.dimension(), spot, 0f, 0f);
            LinkState state = LinkState.NONE.withOutbox(new LinkState.Outbox(id, EPOCH, BodySnapshot.take(player).save(player.registryAccess()), at, false, true))
                    .withKnown(new LinkState.KnownShell(id, EPOCH, at, true, false));
            player.setData(ModAttachments.LINK, state);
            boolean oldWent = old.goIfReplaced();
            BodyHost current = BodyHost.spawnWithId(level, spot, HostRole.WRECK, Bodies.preset(BuiltinBodies.DRONE), player.getUUID(), id);
            current.setEpoch(EPOCH);
            player.setData(ModAttachments.LINK, state);
            Outboxes.lookNow(player);
            boolean currentKept = !current.isRemoved() && level.getEntity(id) == current;
            current.discard();
            Outboxes.lookAgain(id);
            Outboxes.lookNow(player);
            BodyHost back = level.getEntity(id) instanceof BodyHost host ? host : null;
            Vec3 drift = back == null ? Vec3.ZERO : back.driftSpeed();
            if (back != null) {
                back.discard();
            }
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.assertTrue(oldWent, "the old copy did not remove itself");
            helper.assertTrue(currentKept, "the first look did not leave the shell it found");
            helper.assertTrue(back != null, "the second look rebuilt nothing");
            helper.assertTrue(Math.abs(drift.length() - DRIFT) < 1.0e-9,
                    "with no old copy loaded the rebuilt wreck drifts at " + drift + ", not at " + DRIFT + ": an old copy seen before the shell was found still spoke");
            helper.succeed();
        });
    }

    /**
     * What an old copy left while its frame was docked is dropped when the frame leaves the dock (the final review of 2026-12-02): a copy
     * from before the dock that went after a crash, its row saying gone, leaves "still" with no outbox for a look to drop it by; the escape
     * the level then refuses must not read it, so the wreck the next look rebuilds drifts, as an escape the level takes makes it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anOldCopyGoneWhileDockedDoesNotStillTheUndockedWreck(GameTestHelper helper) {
        BlockPos origin = new BlockPos(82_500, 80, 12_000);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            UUID id = new UUID(origin.getX(), 12_000L);
            Vec3 spot = player.position().add(AWAY);
            // While docked: an old copy goes and leaves "still" (the drone's form of it writes the same entry with no outbox to drop it).
            Outboxes.oldDroneGoes(id);
            // The escape: the frame leaves the dock, and the level refuses its restore, so it waits in the outbox as a wreck to rebuild.
            Outboxes.undocking(id);
            LinkState.Place at = new LinkState.Place(level.dimension(), spot, 0f, 0f);
            player.setData(ModAttachments.LINK, LinkState.NONE.withOutbox(new LinkState.Outbox(id, EPOCH, BodySnapshot.take(player).save(player.registryAccess()), at, false, true))
                    .withKnown(new LinkState.KnownShell(id, EPOCH, at, true, false)));
            Outboxes.lookAgain(id);
            Outboxes.lookNow(player);
            BodyHost back = level.getEntity(id) instanceof BodyHost host ? host : null;
            Vec3 drift = back == null ? Vec3.ZERO : back.driftSpeed();
            if (back != null) {
                back.discard();
            }
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.assertTrue(back != null, "the look rebuilt nothing");
            helper.assertTrue(Math.abs(drift.length() - DRIFT) < 1.0e-9,
                    "the undocked frame's rebuilt wreck drifts at " + drift + ", not at " + DRIFT + ": what an old copy left while it was docked still spoke");
            helper.succeed();
        });
    }

    private static void rebuiltOverADrone(GameTestHelper helper, BlockPos origin, boolean goesFirst) {
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            UUID id = new UUID(origin.getX(), 12_000L);
            Vec3 spot = player.position().add(AWAY);
            LinkState.Place at = new LinkState.Place(level.dimension(), spot, 0f, 0f);
            HelperDrone made = HelperDrone.spawn(level, spot, HelperLinks.EMPTY, player.getUUID());
            CompoundTag saved = made.saveWithoutId(new CompoundTag());
            made.discard();
            HelperDrone drone = HelperDrone.restore(level, at, id, EPOCH - 1, saved).orElse(null);
            helper.assertTrue(drone != null && level.getEntity(id) == drone, "the old drone could not be made");
            player.setData(ModAttachments.LINK, LinkState.NONE.withOutbox(new LinkState.Outbox(id, EPOCH,
                    BodySnapshot.take(player).save(player.registryAccess()), at, false, false)).withKnown(new LinkState.KnownShell(id, EPOCH, at, true, false)));
            boolean refused = true;
            boolean went;
            if (goesFirst) {
                went = drone.goIfReplaced();
            } else {
                Outboxes.lookNow(player);
                refused = level.getEntity(id) == drone;
                drone.discard();
                went = true;
            }
            went = went && drone.isRemoved() && level.getEntity(id) == null;
            Outboxes.lookNow(player);
            BodyHost back = level.getEntity(id) instanceof BodyHost host ? host : null;
            String role = back == null ? "nothing" : String.valueOf(back.role());
            Vec3 drift = back == null ? Vec3.ZERO : back.driftSpeed();
            if (back != null) {
                back.discard();
            }
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.assertTrue(refused, "the wreck was rebuilt over the loaded drone");
            helper.assertTrue(went, "the old drone did not leave");
            helper.assertTrue(role.equals(String.valueOf(HostRole.WRECK)), "the look left " + role + ", not a rebuilt wreck");
            helper.assertTrue(drift.lengthSqr() < 1.0e-12, "the drone body's rebuilt wreck drifts at " + drift + ", though its old copy was a helper drone");
            helper.succeed();
        });
    }

    /**
     * An old copy ({@code oldRole}, drifting at {@code oldDrift}; none for null) under an outbox one link number newer, which is {@code made}
     * or a shell the list says is wrecked; the look runs at once, after the copy removed itself if {@code goesFirst}. The rebuilt wreck drifts
     * at {@code expected}, or at a main body's wreck's speed any way for null.
     */
    private static void rebuiltOver(GameTestHelper helper, BlockPos origin, @Nullable HostRole oldRole, Vec3 oldDrift, boolean made, boolean goesFirst,
            @Nullable Vec3 expected) {
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            UUID id = new UUID(origin.getX(), 12_000L);
            Vec3 spot = player.position().add(AWAY);
            BodyHost old = null;
            if (oldRole != null) {
                old = BodyHost.spawnWithId(level, spot, oldRole, Bodies.preset(BuiltinBodies.DRONE), player.getUUID(), id);
                old.setEpoch(EPOCH - 1);
                if (oldDrift.lengthSqr() > 0.0) {
                    // As a chunk's copy of a drifting wreck reads it.
                    CompoundTag tag = old.saveWithoutId(new CompoundTag());
                    ListTag way = new ListTag();
                    way.add(DoubleTag.valueOf(oldDrift.x));
                    way.add(DoubleTag.valueOf(oldDrift.y));
                    way.add(DoubleTag.valueOf(oldDrift.z));
                    tag.put("drift", way);
                    old.load(tag);
                }
                helper.assertTrue(old.role() == oldRole && old.driftSpeed().distanceToSqr(oldDrift) < 1.0e-12,
                        "the old copy is a " + old.role() + " drifting at " + old.driftSpeed());
            }
            CompoundTag body = BodySnapshot.take(player).save(player.registryAccess());
            LinkState.Place at = new LinkState.Place(level.dimension(), spot, 0f, 0f);
            player.setData(ModAttachments.LINK, LinkState.NONE.withOutbox(new LinkState.Outbox(id, EPOCH, body, at, false, made))
                    .withKnown(new LinkState.KnownShell(id, EPOCH, at, true, false)));
            if (goesFirst) {
                helper.assertTrue(old.goIfReplaced() && old.isRemoved(), "the old copy did not remove itself");
                helper.assertTrue(level.getEntity(id) == null, "something with the shell's id is still there");
            }
            Outboxes.lookNow(player);
            BodyHost back = level.getEntity(id) instanceof BodyHost host ? host : null;
            String role = back == null ? "nothing" : String.valueOf(back.role());
            long epoch = back == null ? -1 : back.epoch();
            Vec3 drift = back == null ? Vec3.ZERO : back.driftSpeed();
            boolean oldGone = old == null || old.isRemoved();
            // Tidy first, so a failed check leaves nothing for the next run.
            if (back != null) {
                back.discard();
            }
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.assertTrue(epoch == EPOCH && role.equals(String.valueOf(HostRole.WRECK)),
                    "the look left " + role + " at link number " + epoch + ", not a wreck rebuilt at " + EPOCH);
            helper.assertTrue(oldGone, "the old copy is still in the level");
            if (expected == null) {
                helper.assertTrue(Math.abs(drift.length() - DRIFT) < 1.0e-9, "with no old copy the rebuilt wreck drifts at " + drift + ", not at " + DRIFT);
            } else {
                helper.assertTrue(drift.distanceToSqr(expected) < 1.0e-12, "the rebuilt wreck drifts at " + drift + ", not at " + expected + " as its old copy did");
            }
            helper.succeed();
        });
    }
}
