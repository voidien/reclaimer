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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The log of systems that came online, first time ever, for the Codex's Journal (docs/design/ui.md, "Systems online"; {@code body/SystemsLog}).
 * The first look is the tick's own; the later ones are run by hand, as test players don't tick unless told to.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SystemsLogGameTests {
    private static final ResourceLocation GONE = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "no_such_sensor");

    private SystemsLogGameTests() {}

    /**
     * The first look logs the frame and its sensors; a sensor fitted later goes at the end, once; a new frame size goes in too, and what
     * left the body stays logged, and a Titan's half logs the titan. Each new entry fires its event. The log survives a rejoin through the
     * player file, an id no item has any more included, and a death.
     */
    @GameTest(template = "empty")
    public static void eachSystemIsLoggedTheFirstTimeItComesOnline(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 404_000.5, 80, 0.5);
        Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE));
        player.setData(ModAttachments.ONLINE_SYSTEMS, OnlineSystems.EMPTY);
        TestEventListeners.ONLINE.remove(player.getUUID());
        // The first look is the server's own, on the tick it comes due, as the player list ticks a player.
        player.tickCount += 19 - player.tickCount % 20;
        player.doTick();
        helper.assertTrue(SystemsLog.data(player).online().isEmpty(), "a look came before it was due: " + SystemsLog.data(player));
        player.tickCount++;
        player.doTick();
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

        // A half of a Titan is logged by its size class, the titan, never by the half's own chassis.
        Bodies.store(player, Bodies.preset(BuiltinBodies.TITAN_DRIVE));
        SystemsLog.check(player);
        helper.assertTrue(SystemsLog.data(player).has(Kind.FRAME, BuiltinBodies.TITAN_SIZE.location()),
                "the Titan's drive half did not log the titan: " + SystemsLog.data(player));
        helper.assertTrue(!SystemsLog.data(player).has(Kind.FRAME, BuiltinBodies.TITAN_DRIVE.location()),
                "the Titan's drive half logged its chassis: " + SystemsLog.data(player));
        // Each new entry fired its event once, in the log's order.
        List<String> fired = SystemsLog.data(player).online().stream().map(e -> e.kind().getSerializedName() + " " + e.id()).toList();
        helper.assertTrue(fired.equals(TestEventListeners.ONLINE.get(player.getUUID())),
                "the events were " + TestEventListeners.ONLINE.get(player.getUUID()) + ", the log " + fired);

        List<Entry> withGone = new ArrayList<>(SystemsLog.data(player).online());
        withGone.add(new Entry(Kind.SENSOR, GONE));
        OnlineSystems saved = new OnlineSystems(withGone);
        player.setData(ModAttachments.ONLINE_SYSTEMS, saved);
        ServerPlayer back = TestPlayers.rejoin(helper, player);
        helper.assertTrue(SystemsLog.data(back).equals(saved), "the log did not come back from the player file: " + SystemsLog.data(back));
        SystemsLog.check(back);
        helper.assertTrue(SystemsLog.data(back).equals(saved), "the look after a rejoin changed the log: " + SystemsLog.data(back));
        ServerPlayer reborn = back.server.getPlayerList().respawn(back, false, Entity.RemovalReason.KILLED);
        helper.assertTrue(SystemsLog.data(reborn).equals(saved), "the log did not live through a death: " + SystemsLog.data(reborn));
        TestPlayers.remove(reborn);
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
