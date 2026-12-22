package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.compat.cc.ChargingPadPeripheral;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.ChargingPadBlockEntity;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** A Charging Pad charges a body standing on it, in use or parked, as well as Helper Drones ({@code energy/BodyCharge}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PadBodyGameTests {
    private static final float START = 40f;

    private PadBodyGameTests() {}

    private static float energy(LivingEntity body) {
        return body.getData(ModAttachments.ENERGY).energy();
    }

    private static boolean says(ChargingPadBlockEntity pad, String key) {
        return pad.goggleLines().stream()
                .anyMatch(line -> line.getContents() instanceof TranslatableContents text && text.getKey().equals("goggles.void_reclaimer.charging_pad." + key));
    }

    /**
     * In a sealed box: each second the body on the pad gains {@code helper.padBodyCharge} for {@code helper.padBodyFePerEnergy} Forge Energy
     * each, and one a block and a half off the pad gains nothing. With no power the pad says so. The test players do not tick, so nothing
     * else moves their energy.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPadChargesTheBodyOnItAndNotOneBesideIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_642_000, 200, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3)).forEach(at -> space.setBlock(at, Blocks.STONE.defaultBlockState(), 3));
            BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 2, 2)).forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
            space.setBlock(pos, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            ChargingPadBlockEntity pad = (ChargingPadBlockEntity) space.getBlockEntity(pos);
            ServerPlayer on = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            ServerPlayer beside = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 2.0, pos.getY(), pos.getZ() + 0.5);
            on.setData(ModAttachments.ENERGY, new EnergyData(START, 100f, false));
            beside.setData(ModAttachments.ENERGY, new EnergyData(START, 100f, false));
            helper.startSequence()
                    .thenIdle(25)
                    .thenExecute(() -> {
                        helper.assertTrue(energy(on) == START, "a pad with no power moved the body's energy to " + energy(on));
                        helper.assertTrue(says(pad, "body_short") && !says(pad, "body"), "a pad with no power does not say so");
                        pad.energy().receiveEnergy(5_000, false);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(energy(on) > START + 13f, "the body on the pad has " + energy(on) + ", the pad "
                            + pad.storedEnergy() + " FE"))
                    .thenExecute(() -> {
                        float gained = energy(on) - START;
                        int spent = 5_000 - pad.storedEnergy();
                        helper.assertTrue(Math.abs(gained - 18f) < 1e-3f, "three looks gave " + gained + ", wanted 18");
                        helper.assertTrue(spent == 180, "the pad paid " + spent + " FE for " + gained + ", wanted 180");
                        helper.assertTrue(energy(beside) == START, "a body beside the pad was charged to " + energy(beside));
                        helper.assertTrue(new ChargingPadPeripheral().getBodiesCharging(pad) == 1, "a computer reads "
                                + new ChargingPadPeripheral().getBodiesCharging(pad) + " bodies");
                        helper.assertTrue(says(pad, "body") && !says(pad, "body_short"), "the goggles do not say it charges the body");
                        helper.assertTrue(on.getData(ModAttachments.BODY_CHARGE).charging(), "the body's energy cells carry no mark");
                        TestPlayers.remove(on);
                        TestPlayers.remove(beside);
                    })
                    .thenIdle(25)
                    .thenExecute(() -> helper.assertTrue(pad.bodiesCharging() == 0 && !says(pad, "body"), "an empty pad says it charges a body"))
                    .thenSucceed();
        });
    }

    /**
     * Aboard a vessel that hangs upside down, a parked body against the pad's plate is charged, and comes out of low power as one in use
     * does. A wreck in the same place is not a body to charge.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aPadAboardATurnedVesselChargesAParkedBody(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_642_400, 200, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(pos).inflate(16)).forEach(BodyHost::discard);
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond().rotateZ(Math.PI),
                    (level, top) -> level.setBlock(top, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3));
            PlotTicks.whenAboardTicks(helper, deck::ship, 2, () -> {
                ChargingPadBlockEntity pad = (ChargingPadBlockEntity) space.getBlockEntity(BlockPos.containing(deck.top().add(0, 0.25, 0)));
                Vec3 over = deck.world(deck.local(0, 0.75, 0));
                helper.assertTrue(over.y < pos.getY(), "the deck does not hang upside down, so this test shows nothing");
                ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 200, pos.getY(), pos.getZ());
                BodyHost shell = BodyHost.spawn(space, over, HostRole.SHELL, Bodies.starter(), owner.getUUID());
                shell.setPos(over.subtract(0, shell.getBbHeight(), 0));
                BodyHost wreck = BodyHost.spawn(space, shell.position(), HostRole.WRECK, Bodies.starter(), null);
                shell.setData(ModAttachments.ENERGY, new EnergyData(0f, 100f, true));
                wreck.setData(ModAttachments.ENERGY, new EnergyData(0f, 100f, true));
                pad.energy().receiveEnergy(1_000, false);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(energy(shell) > 0f, "the parked body was not charged, the pad holds " + pad.storedEnergy()))
                        .thenExecute(() -> {
                            EnergyData now = shell.getData(ModAttachments.ENERGY);
                            helper.assertTrue(now.energy() == 6f && pad.storedEnergy() == 940, "one look gave " + now.energy() + " and left " + pad.storedEnergy() + " FE");
                            helper.assertTrue(!now.lowPower(), "a body at 6 of 100 is still in low power");
                            helper.assertTrue(!wreck.isRemoved() && energy(wreck) == 0f, "a wreck was charged to " + energy(wreck));
                            shell.discard();
                            wreck.discard();
                            TestPlayers.remove(owner);
                            deck.remove(space);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * A Mech shell just set down, which nobody has linked into, has room for what its own core holds, not for the capacity every body starts
     * with: a pad with no power says it can't charge it, and one with power does.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPadChargesABigShellNobodyHasLinkedInto(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_671_000, 200, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(pos).inflate(16)).forEach(BodyHost::discard);
            BlockPos.betweenClosed(pos.offset(-3, -1, -3), pos.offset(3, 6, 3)).forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
            space.setBlock(pos, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            ChargingPadBlockEntity pad = (ChargingPadBlockEntity) space.getBlockEntity(pos);
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 200, pos.getY(), pos.getZ());
            BodyHost shell = BodyHost.shellAt(space, new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5), Bodies.preset(BuiltinBodies.MECH),
                    owner.getUUID(), java.util.UUID.randomUUID());
            float holds = Bodies.stats(shell).energyCapacity();
            float start = energy(shell);
            helper.assertTrue(holds > start + 6f, "a Mech holds " + holds + " and starts with " + start + ", so this test shows nothing");
            helper.startSequence()
                    .thenIdle(25)
                    .thenExecute(() -> {
                        helper.assertTrue(energy(shell) == start, "a pad with no power moved the shell's energy to " + energy(shell));
                        helper.assertTrue(says(pad, "body_short"), "a pad with no power does not say so for a shell with " + start + " of " + holds);
                        pad.energy().receiveEnergy(1_000, false);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(energy(shell) > start, "the new shell was not charged, the pad holds " + pad.storedEnergy()))
                    .thenExecute(() -> {
                        EnergyData now = shell.getData(ModAttachments.ENERGY);
                        helper.assertTrue(now.energy() == start + 6f && now.capacity() == holds, "one look left " + now + ", wanted " + (start + 6f) + " of " + holds);
                        helper.assertTrue(pad.storedEnergy() == 940 && pad.bodiesCharging() == 1, "the pad holds " + pad.storedEnergy() + " FE and charges "
                                + pad.bodiesCharging() + " bodies");
                        shell.discard();
                        TestPlayers.remove(owner);
                    })
                    .thenSucceed();
        });
    }

    /**
     * A Mech shell astride two pads: the one that charged it first is down to a trickle of 20 Forge Energy a second (2 energy), and the
     * full one beside it takes the body over and is then the only one to charge it.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFullPadTakesABodyOverFromOneDownToATrickle(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_723_000, 200, 0);
        // The pad fed a trickle, or null. Asked for here, not in the area's step: onEachTick from inside a step can crash the server.
        ChargingPadBlockEntity[] fed = {null};
        helper.onEachTick(() -> {
            if (fed[0] != null) {
                fed[0].energy().receiveEnergy(1, false);
            }
        });
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(pos).inflate(16)).forEach(BodyHost::discard);
            BlockPos.betweenClosed(pos.offset(-3, -1, -3), pos.offset(4, 6, 3)).forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
            space.setBlock(pos, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            space.setBlock(pos.east(), ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            ChargingPadBlockEntity trickle = (ChargingPadBlockEntity) space.getBlockEntity(pos);
            ChargingPadBlockEntity full = (ChargingPadBlockEntity) space.getBlockEntity(pos.east());
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 200, pos.getY(), pos.getZ());
            BodyHost shell = BodyHost.shellAt(space, new Vec3(pos.getX() + 1.0, pos.getY() + 0.5, pos.getZ() + 0.5), Bodies.preset(BuiltinBodies.MECH),
                    owner.getUUID(), java.util.UUID.randomUUID());
            float start = energy(shell);
            fed[0] = trickle;
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(energy(shell) > start && trickle.bodiesCharging() == 1, "the first pad did not charge the shell"))
                    .thenIdle(25)
                    .thenExecute(() -> {
                        helper.assertTrue(trickle.bodiesCharging() == 1 && full.bodiesCharging() == 0, "the trickle did not keep the shell while nothing else could charge it");
                        full.energy().receiveEnergy(5_000, false);
                    })
                    .thenIdle(45)
                    .thenExecute(() -> {
                        fed[0] = null;
                        helper.assertTrue(full.bodiesCharging() == 1, "the full pad gives the shell nothing while an empty one trickles, it holds " + full.storedEnergy());
                        helper.assertTrue(trickle.bodiesCharging() == 0, "both pads charge the shell");
                        shell.discard();
                        TestPlayers.remove(owner);
                    })
                    .thenSucceed();
        });
    }
}
