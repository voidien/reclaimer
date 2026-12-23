package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.HelmPeripheral;
import com.voidreclaimer.energy.BodyCharge;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.energy.EnergyTicker;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.HullBatteryBlockEntity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** A Helm with power charges its pilot's body, making up what the sun does not give ({@code ship/HelmPower}, {@code energy/BodyCharge}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HelmPowerGameTests {
    private static final float START = 40f;

    private HelmPowerGameTests() {}

    private static float energy(ServerPlayer player) {
        return player.getData(ModAttachments.ENERGY).energy();
    }

    private static boolean says(HelmBlockEntity helm, String key) {
        List<Component> lines = new ArrayList<>();
        helm.addMachineLines(lines);
        return lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents text && text.getKey().equals("goggles.void_reclaimer.helm." + key));
    }

    /** An empty Helm set to charge for free, or to charge no one, does not say it has no power to charge with. The config is put back in the same tick. */
    private static void saysNothingOfPowerItDoesNotNeed(GameTestHelper helper, HelmBlockEntity helm) {
        for (ModConfigSpec.DoubleValue setting : List.of(Config.HELM_CHARGE_FE, Config.HELM_CHARGE)) {
            double was = setting.get();
            try {
                setting.set(0.0);
                helper.assertTrue(!says(helm, "no_power"), "with " + String.join(".", setting.getPath()) + " at 0 an empty Helm says it has no power to charge with");
            } finally {
                setting.set(was);
            }
        }
    }

    /**
     * Aboard a vessel, under its hull, where no sun reaches: a Hull Battery touching the Helm feeds it, and each second the pilot's body
     * gains {@code ship.helmCharge} for {@code ship.helmChargeFePerEnergy} Forge Energy each. Once they get up it stops, and so does the mark
     * on their energy cells. The test player's own tick is left out until then, so nothing else moves its energy.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aPoweredHelmChargesItsPilotUnderAHull(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_626_000, 200, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond(), (level, top) -> {
                level.setBlock(top, ModBlocks.HELM.get().defaultBlockState(), 3);
                level.setBlock(top.east(), ModBlocks.HULL_BATTERY.get().defaultBlockState(), 3);
                for (int up = 0; up < 4; up++) {
                    level.setBlock(top.offset(-3, up, 0), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
                for (BlockPos roof : BlockPos.betweenClosed(top.offset(-3, 4, -3), top.offset(3, 4, 3))) {
                    level.setBlock(roof, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
            });
            PlotTicks.whenAboardTicks(helper, deck::ship, 2, () -> {
                BlockPos at = BlockPos.containing(deck.top().add(0, 0.5, 0));
                HelmBlockEntity helm = (HelmBlockEntity) space.getBlockEntity(at);
                HullBatteryBlockEntity battery = (HullBatteryBlockEntity) space.getBlockEntity(at.east());
                ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
                pilot.setData(ModAttachments.ENERGY, new EnergyData(START, 100f, false));
                helper.assertTrue(helm.seat(pilot), "the pilot could not sit at the Helm");
                helper.assertTrue(says(helm, "no_power"), "a Helm with no power does not say so");
                saysNothingOfPowerItDoesNotNeed(helper, helm);
                int[] given = {0};
                float[] left = {0f};
                helper.startSequence()
                        .thenIdle(45)
                        .thenExecute(() -> {
                            helper.assertTrue(energy(pilot) == START, "a Helm with no power moved its pilot's energy to " + energy(pilot));
                            battery.energy().receiveEnergy(10_000, false);
                            given[0] = battery.energy().getEnergyStored() + helm.power().getEnergyStored();
                        })
                        .thenWaitUntil(() -> helper.assertTrue(energy(pilot) > START + 7f, "its pilot's energy is " + energy(pilot) + ", the Helm holds "
                                + helm.power().getEnergyStored() + " FE, sun " + EnergyTicker.bodySun(pilot)))
                        .thenExecute(() -> {
                            float gained = energy(pilot) - START;
                            int spent = given[0] - battery.energy().getEnergyStored() - helm.power().getEnergyStored();
                            helper.assertTrue(Math.abs(gained - 9f) < 1e-3f, "three looks gave " + gained + ", wanted 9");
                            helper.assertTrue(spent == 90, "the vessel paid " + spent + " FE for " + gained + ", wanted 90");
                            helper.assertTrue(new HelmPeripheral().getPilotCharge(helm) == 3.0, "a computer reads " + new HelmPeripheral().getPilotCharge(helm));
                            helper.assertTrue(says(helm, "charging") && !says(helm, "no_power"), "the goggles do not say it charges its pilot");
                            helper.assertTrue(pilot.getData(ModAttachments.BODY_CHARGE).charging(), "the pilot's cells carry no mark");
                            pilot.stopRiding();
                            left[0] = energy(pilot);
                        })
                        .thenIdle(45)
                        .thenExecute(() -> {
                            helper.assertTrue(energy(pilot) == left[0], "the Helm went on charging a body that got up: " + energy(pilot) + " from " + left[0]);
                            helper.assertTrue(helm.power().charge() == 0f && !says(helm, "charging"), "an empty Helm says it charges");
                            pilot.doTick();
                            helper.assertTrue(!pilot.getData(ModAttachments.BODY_CHARGE).charging(), "the mark outlived the charge");
                            TestPlayers.remove(pilot);
                            deck.remove(space);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * In the open, off a ship: the Helm makes up what the sun does not give, to its rate, and pays for no more; a creative player is not
     * charged; and what the Helm holds is saved with it, and nothing can be drawn out of it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHelmMakesUpWhatTheSunDoesNotGive(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_626_400, 200, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(pos, ModBlocks.HELM.get().defaultBlockState(), 3);
            HelmBlockEntity helm = (HelmBlockEntity) space.getBlockEntity(pos);
            ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
            pilot.setData(ModAttachments.ENERGY, new EnergyData(START, 100f, false));
            helm.power().receiveEnergy(500, false);
            helper.assertTrue(helm.seat(pilot), "the pilot could not sit at the Helm");
            float sun = EnergyTicker.bodySun(pilot) * Config.ENERGY_SUN_CHARGE.get().floatValue() * com.voidreclaimer.body.Bodies.stats(pilot).solarRate();
            helper.assertTrue(sun > 0.1f && sun < 2.9f, "the open sun gives " + sun + " a second, so this test shows nothing");
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(helm.power().charge() > 0f, "the Helm gave nothing in a sun of " + sun))
                    .thenExecute(() -> {
                        float gave = helm.power().charge();
                        helper.assertTrue(Math.abs(gave + sun - 3f) < 1e-3f, "the Helm gave " + gave + " on a sun of " + sun + ", together not 3");
                        int paid = 500 - helm.power().getEnergyStored();
                        helper.assertTrue(paid == (int) Math.ceil(gave * 10 - 1e-3), "it paid " + paid + " FE for " + gave);
                        helper.assertTrue(helm.power().extractEnergy(100, false) == 0, "energy was drawn out of a Helm");
                        BlockEntity again = BlockEntity.loadStatic(pos, space.getBlockState(pos), helm.saveWithFullMetadata(space.registryAccess()), space.registryAccess());
                        helper.assertTrue(again instanceof HelmBlockEntity copy && copy.power().getEnergyStored() == helm.power().getEnergyStored(),
                                "a saved Helm lost its power");
                        pilot.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.CREATIVE);
                        BodyCharge.Given none = BodyCharge.give(pilot, pos, 3.0, 10.0, 500);
                        helper.assertTrue(none.fe() == 0 && none.energy() == 0f, "a creative player was charged");
                        TestPlayers.remove(pilot);
                        space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenSucceed();
        });
    }
}
