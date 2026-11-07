package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.OnlineSystems;
import com.voidreclaimer.body.OnlineSystems.Entry;
import com.voidreclaimer.body.OnlineSystems.Kind;
import com.voidreclaimer.body.SystemsLog;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The log of systems that came online, first time ever, for the Codex's Journal (docs/design/ui.md, "Systems online"; {@code body/SystemsLog}).
 * The test runs the server's look by hand, as test players don't tick.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SystemsLogGameTests {
    private static final ResourceLocation GONE = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "no_such_sensor");

    private SystemsLogGameTests() {}

    /**
     * The first look logs the frame and its sensors; a sensor fitted later goes at the end, once; a new frame size goes in too, and what
     * left the body stays logged. The log survives a rejoin through the player file, an id no item has any more included.
     */
    @GameTest(template = "empty")
    public static void eachSystemIsLoggedTheFirstTimeItComesOnline(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 404_000.5, 80, 0.5);
        Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE));
        player.setData(ModAttachments.ONLINE_SYSTEMS, OnlineSystems.EMPTY);
        SystemsLog.check(player);
        ResourceLocation drone = BuiltinBodies.DRONE_SIZE.location();
        helper.assertTrue(SystemsLog.data(player).online().equals(List.of(new Entry(Kind.FRAME, drone))),
                "the first look logs the frame alone: " + SystemsLog.data(player));

        fitSensor(helper, player, ModItems.DUST_SENSOR.get());
        SystemsLog.check(player);
        OnlineSystems fitted = SystemsLog.data(player);
        ResourceLocation scanner = BuiltInRegistries.ITEM.getKey(ModItems.DUST_SENSOR.get());
        helper.assertTrue(fitted.online().equals(List.of(new Entry(Kind.FRAME, drone), new Entry(Kind.SENSOR, scanner))),
                "a sensor fitted is logged after the frame: " + fitted);
        SystemsLog.check(player);
        helper.assertTrue(SystemsLog.data(player) == fitted, "a second look logged again: " + SystemsLog.data(player));

        Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
        SystemsLog.check(player);
        ResourceLocation mech = BuiltinBodies.MECH_SIZE.location();
        helper.assertTrue(SystemsLog.data(player).has(Kind.FRAME, mech), "a new frame size is not logged: " + SystemsLog.data(player));
        helper.assertTrue(SystemsLog.data(player).has(Kind.SENSOR, scanner), "a sensor no longer fitted left the log");

        List<Entry> withGone = new ArrayList<>(SystemsLog.data(player).online());
        withGone.add(new Entry(Kind.SENSOR, GONE));
        OnlineSystems saved = new OnlineSystems(withGone);
        player.setData(ModAttachments.ONLINE_SYSTEMS, saved);
        ServerPlayer back = TestPlayers.rejoin(helper, player);
        helper.assertTrue(SystemsLog.data(back).equals(saved), "the log did not come back from the player file: " + SystemsLog.data(back));
        SystemsLog.check(back);
        helper.assertTrue(SystemsLog.data(back).equals(saved), "the look after a rejoin changed the log: " + SystemsLog.data(back));
        helper.succeed();
    }

    /** Fits {@code sensor} on the first sensor mount that takes it, as {@code /void_reclaimer body fit} does. */
    private static void fitSensor(GameTestHelper helper, ServerPlayer player, Item sensor) {
        BodyView view = Bodies.view(player);
        ItemStack stack = new ItemStack(sensor);
        for (BodyData.Mount mount : view.mounts()) {
            if (mount.kind() == ModuleKind.SENSOR && BodyRules.canInstallModule(view, mount, stack) == BodyRules.Check.OK) {
                Bodies.store(player, view.data().withModule(mount, stack));
                return;
            }
        }
        helper.fail("no sensor mount takes " + sensor);
    }
}
