package com.voidreclaimer.gametest.body;

import com.voidreclaimer.api.body.SystemKind;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.OnlineSystems;
import com.voidreclaimer.body.OnlineSystems.Entry;
import com.voidreclaimer.body.SystemsLog;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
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
     * left the body stays logged, and a body is logged by its size class, not its chassis. Each new entry fires its event. The log survives a rejoin through the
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
        helper.assertTrue(SystemsLog.data(player).untimed().equals(List.of(new Entry(SystemKind.FRAME, drone))),
                "the first look logs the frame alone: " + SystemsLog.data(player));

        fitSensor(helper, player, ModItems.DUST_SENSOR.get());
        SystemsLog.check(player);
        OnlineSystems fitted = SystemsLog.data(player);
        ResourceLocation scanner = BuiltInRegistries.ITEM.getKey(ModItems.DUST_SENSOR.get());
        helper.assertTrue(fitted.untimed().equals(List.of(new Entry(SystemKind.FRAME, drone), new Entry(SystemKind.SENSOR, scanner))),
                "a sensor fitted is logged after the frame: " + fitted);
        // Each entry carries the game time of the look that logged it (i004), and the rejoin below must bring the times back.
        long now = player.serverLevel().getGameTime();
        helper.assertTrue(now > 0 && fitted.online().stream().allMatch(entry -> entry.time() == now),
                "the entries are not timed " + now + ": " + fitted);
        SystemsLog.check(player);
        helper.assertTrue(SystemsLog.data(player) == fitted, "a second look logged again: " + SystemsLog.data(player));

        Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
        SystemsLog.check(player);
        ResourceLocation mech = BuiltinBodies.MECH_SIZE.location();
        helper.assertTrue(SystemsLog.data(player).has(SystemKind.FRAME, mech), "a new frame size is not logged: " + SystemsLog.data(player));
        helper.assertTrue(SystemsLog.data(player).has(SystemKind.SENSOR, scanner), "a sensor no longer fitted left the log");

        // The test pack's tripod is of the size class tiny: it is logged by that, never by its own chassis.
        ResourceLocation tripod = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "tripod");
        com.voidreclaimer.gametest.TestBodies.wear(helper, player, net.minecraft.resources.ResourceKey.create(com.voidreclaimer.api.VoidReclaimerRegistries.CHASSIS, tripod));
        SystemsLog.check(player);
        helper.assertTrue(SystemsLog.data(player).has(SystemKind.FRAME, ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "tiny")),
                "the tripod did not log its size class: " + SystemsLog.data(player));
        helper.assertTrue(!SystemsLog.data(player).has(SystemKind.FRAME, tripod),
                "the tripod logged its chassis: " + SystemsLog.data(player));
        // Each new entry fired its event once, in the log's order.
        List<String> fired = SystemsLog.data(player).online().stream().map(e -> e.kind().getSerializedName() + " " + e.id()).toList();
        helper.assertTrue(fired.equals(TestEventListeners.ONLINE.get(player.getUUID())),
                "the events were " + TestEventListeners.ONLINE.get(player.getUUID()) + ", the log " + fired);

        List<Entry> withGone = new ArrayList<>(SystemsLog.data(player).online());
        withGone.add(new Entry(SystemKind.SENSOR, GONE));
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

    /**
     * {@code /void_reclaimer systems forget} takes one entry out and {@code clear} takes them all; the look after each logs what the body
     * still has again, with its event, as the first time. {@code list} returns how many the log holds.
     */
    @GameTest(template = "empty")
    public static void theSystemsCommandsForgetAndClearTheLog(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 405_000.5, 80, 0.5);
        Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE));
        ResourceLocation drone = BuiltinBodies.DRONE_SIZE.location();
        ResourceLocation mech = BuiltinBodies.MECH_SIZE.location();
        player.setData(ModAttachments.ONLINE_SYSTEMS, new OnlineSystems(List.of(new Entry(SystemKind.FRAME, drone), new Entry(SystemKind.FRAME, mech),
                new Entry(SystemKind.SENSOR, GONE))));
        TestEventListeners.ONLINE.remove(player.getUUID());
        var source = player.createCommandSourceStack().withSuppressedOutput().withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS);
        var commands = player.getServer().getCommands();
        String name = player.getScoreboardName();
        int[] result = new int[1];
        var counting = source.withCallback((success, value) -> result[0] = value);

        commands.performPrefixedCommand(counting, "void_reclaimer systems list " + name);
        helper.assertTrue(result[0] == 3, "list returned " + result[0] + " for a log of 3");

        result[0] = -1;
        commands.performPrefixedCommand(counting, "void_reclaimer systems forget " + name + " " + GONE);
        helper.assertTrue(result[0] == 1, "forgetting a logged id returned " + result[0]);
        helper.assertTrue(SystemsLog.data(player).untimed().equals(List.of(new Entry(SystemKind.FRAME, drone), new Entry(SystemKind.FRAME, mech))),
                "forget left " + SystemsLog.data(player));
        commands.performPrefixedCommand(counting, "void_reclaimer systems forget " + name + " " + GONE);
        helper.assertTrue(result[0] == 0, "forgetting an id the log does not hold returned " + result[0]);

        // The body's own frame, forgotten, is logged again by the next look, at the end, with its event.
        commands.performPrefixedCommand(counting, "void_reclaimer systems forget " + name + " " + drone);
        helper.assertTrue(SystemsLog.data(player).untimed().equals(List.of(new Entry(SystemKind.FRAME, mech))), "forget left " + SystemsLog.data(player));
        SystemsLog.check(player);
        helper.assertTrue(SystemsLog.data(player).untimed().equals(List.of(new Entry(SystemKind.FRAME, mech), new Entry(SystemKind.FRAME, drone))),
                "the look after a forget gave " + SystemsLog.data(player));
        helper.assertTrue(List.of("frame " + drone).equals(TestEventListeners.ONLINE.get(player.getUUID())),
                "the events after a forget were " + TestEventListeners.ONLINE.get(player.getUUID()));

        commands.performPrefixedCommand(counting, "void_reclaimer systems clear " + name);
        helper.assertTrue(result[0] == 2, "clear returned " + result[0] + " for a log of 2");
        helper.assertTrue(SystemsLog.data(player).online().isEmpty(), "clear left " + SystemsLog.data(player));
        SystemsLog.check(player);
        helper.assertTrue(SystemsLog.data(player).untimed().equals(List.of(new Entry(SystemKind.FRAME, drone))),
                "the look after a clear gave " + SystemsLog.data(player));
        TestPlayers.remove(player);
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
