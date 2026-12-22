package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.RelicScanner;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.relic.RelicsCleared;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Relic Scanner: far past the beacons, by size, and dear to use. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RelicScannerGameTests {
    private static final BlockPos FAR_OUT = new BlockPos(150_000, 64, -150_000);

    private RelicScannerGameTests() {}

    /** A ping marks one wreck of each size, the nearest of that size, and a dark wreck doesn't count. */
    @GameTest(template = "empty")
    public static void aPingMarksTheNearestOfEachSize(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        space.setData(ModAttachments.RELICS_CLEARED, RelicsCleared.NONE);
        RelicField field = Relics.fieldOf(space);
        List<Relics.Entry> designs = Relics.designs(space);
        int range = Config.RELIC_SCAN_RANGE.get();
        List<RelicScanner.Mark> marks = RelicScanner.scan(space, FAR_OUT, range);
        helper.assertTrue(marks.size() == RelicScanner.Size.values().length, "marks of " + marks.size() + " sizes");
        helper.assertTrue(marks.stream().map(RelicScanner.Mark::size).distinct().count() == marks.size(), "two marks of one size: " + marks);
        for (RelicScanner.Mark mark : marks) {
            double marked = Math.hypot(mark.at().getX() - FAR_OUT.getX(), mark.at().getZ() - FAR_OUT.getZ());
            for (RelicField.Spot spot : field.near(FAR_OUT.getX(), FAR_OUT.getZ(), range)) {
                Relics.Entry entry = Relics.designOf(spot, field.distance(spot.at()), designs);
                if (RelicScanner.sizeOf(entry.design().shape().maxLength()).ordinal() == mark.size()) {
                    helper.assertTrue(Math.hypot(spot.at().getX() - FAR_OUT.getX(), spot.at().getZ() - FAR_OUT.getZ()) >= marked, "a nearer wreck at " + spot.at() + " than " + mark);
                }
            }
        }
        BlockPos first = marks.get(0).at();
        space.setData(ModAttachments.RELICS_CLEARED, RelicsCleared.NONE.with(field.regionOf(first.getX()), field.regionOf(first.getZ())));
        helper.assertFalse(RelicScanner.scan(space, FAR_OUT, range).stream().anyMatch(mark -> mark.at().equals(first)), "it marked a dark wreck");
        space.setData(ModAttachments.RELICS_CLEARED, RelicsCleared.NONE);
        helper.succeed();
    }

    /** Each mark of a ping and each beacon carries the signal its wreck's design sends (relic-signal-kinds). */
    @GameTest(template = "empty")
    public static void marksAndBeaconsCarryTheirWrecksSignal(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        space.setData(ModAttachments.RELICS_CLEARED, RelicsCleared.NONE);
        RelicField field = Relics.fieldOf(space);
        List<Relics.Entry> designs = Relics.designs(space);
        List<RelicScanner.Mark> marks = RelicScanner.scan(space, FAR_OUT, Config.RELIC_SCAN_RANGE.get());
        helper.assertFalse(marks.isEmpty(), "a ping marked nothing");
        for (RelicScanner.Mark mark : marks) {
            RelicField.Spot spot = field.in(field.regionOf(mark.at().getX()), field.regionOf(mark.at().getZ()));
            Relics.Entry entry = Relics.designOf(spot, field.distance(spot.at()), designs);
            helper.assertTrue(entry.design().signal().equals(mark.signal()), "the mark at " + mark.at() + " says " + mark.signal() + ", its "
                    + entry.id() + " sends " + entry.design().signal());
            helper.assertTrue(com.voidreclaimer.relic.RelicBeacons.beacons(space, mark.at()).contains(new com.voidreclaimer.relic.RelicBeacons.Beacon(mark.at(), mark.signal())),
                    "the beacon at " + mark.at() + " does not carry " + mark.signal());
        }
        helper.succeed();
    }

    /** A ping takes a big bite of energy and a long wait, and takes nothing it can't have. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPingIsDear(GameTestHelper helper) {
        BlockPos at = new BlockPos(200_800, 300, 8);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            try {
                var full = player.getData(ModAttachments.ENERGY);
                float cost = Config.RELIC_SCAN_ENERGY.get().floatValue();
                player.setData(ModAttachments.ENERGY, new com.voidreclaimer.energy.EnergyData(full.capacity(), full.capacity(), false));
                said(helper, player, null, "with no scanner fitted");
                helper.assertTrue(player.getData(ModAttachments.ENERGY).energy() == full.capacity(), "it pinged with no scanner fitted");

                TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(ModItems.RELIC_SCANNER.get()));
                helper.assertTrue(RelicScanner.has(player), "the scanner did not fit");
                player.setData(ModAttachments.ENERGY, new com.voidreclaimer.energy.EnergyData(cost - 1f, full.capacity(), false));
                said(helper, player, "no_power", "on too little energy");
                helper.assertTrue(player.getData(ModAttachments.ENERGY).energy() == cost - 1f, "it pinged on too little energy");
                helper.assertFalse(player.getCooldowns().isOnCooldown(ModItems.RELIC_SCANNER.get()), "a refused ping started the wait");

                player.setData(ModAttachments.ENERGY, new com.voidreclaimer.energy.EnergyData(full.capacity(), full.capacity(), false));
                said(helper, player, null, "that marks wrecks");
                float after = player.getData(ModAttachments.ENERGY).energy();
                helper.assertTrue(Math.abs(after - (full.capacity() - cost)) < 0.01f, "energy is " + after);
                helper.assertTrue(player.getCooldowns().isOnCooldown(ModItems.RELIC_SCANNER.get()), "no wait after a ping");
                Object[] wait = said(helper, player, "waiting", "right after another");
                helper.assertTrue(wait.length == 1 && wait[0].equals(Config.RELIC_SCAN_COOLDOWN.get()), "the wait is " + List.of(wait));
                helper.assertTrue(player.getData(ModAttachments.ENERGY).energy() == after, "a second ping went through");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** The test level has no wrecks of its own (deep space and Ruined Earth have): the ping is paid for, so it says that it found none. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPingThatFindsNothingSaysSo(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.join(helper);
        try {
            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(ModItems.RELIC_SCANNER.get()));
            var full = player.getData(ModAttachments.ENERGY);
            player.setData(ModAttachments.ENERGY, new com.voidreclaimer.energy.EnergyData(full.capacity(), full.capacity(), false));
            int range = Config.RELIC_SCAN_RANGE.get();
            helper.assertTrue(Relics.fieldOf(player.serverLevel()) == null, "the test level has wrecks of its own");
            List<RelicScanner.Mark> marks = RelicScanner.scan(player.serverLevel(), player.blockPosition(), range);
            helper.assertTrue(marks.isEmpty(), "a wreck in the test level: " + marks);
            Object[] args = said(helper, player, "nothing", "with no wreck about");
            helper.assertTrue(args.length == 1 && args[0].equals(range), "the reach it names is " + List.of(args));
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** Pings, and checks which line the player is told ({@code key}'s end, or null for none); returns what the line names. */
    private static Object[] said(GameTestHelper helper, ServerPlayer player, @javax.annotation.Nullable String key, String when) {
        net.minecraft.network.chat.Component said = RelicScanner.pinged(player);
        if (key == null) {
            helper.assertTrue(said == null, "a ping " + when + " says " + said);
            return new Object[0];
        }
        helper.assertTrue(said != null && said.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents line
                && line.getKey().equals("message.void_reclaimer.relic_scanner." + key), "a ping " + when + " says " + said);
        return ((net.minecraft.network.chat.contents.TranslatableContents) said.getContents()).getArgs();
    }
}
