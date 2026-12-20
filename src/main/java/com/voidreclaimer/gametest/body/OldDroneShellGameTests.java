package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.control.LinkOutboxGameTests;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Mech step leaves the old Drone as a shell of its own parts (IDEA-008, row n1207a-drone-after). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OldDroneShellGameTests {
    private static final BodyData.Mount HULL_CORE = new BodyData.Mount("hull", ModuleKind.CORE, 0);

    private OldDroneShellGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theMechStepLeavesTheOldDroneAsAShellToLinkTo(GameTestHelper helper) {
        BlockPos origin = new BlockPos(251_700, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.starter());
            // A Mech torso needs a Mk II core in the Drone first; the issued Mk I comes off into the inventory.
            player.getInventory().items.set(1, new ItemStack(ModItems.CORE_MK2.get()));
            helper.assertTrue(Bodies.installModule(player, HULL_CORE, 1) == BodyRules.Check.OK, "the Mk II core refused");
            BodyData drone = Bodies.data(player);
            player.getInventory().items.set(0, new ItemStack(ModItems.MECH_TORSO.get()));
            long partsHeld = player.getInventory().items.stream().filter(stack -> Parts.module(stack) != null || Parts.section(stack) != null).count();
            List<net.minecraft.network.protocol.Packet<?>> chat = TestPlayers.recordPackets(player,
                    net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            helper.assertTrue(Bodies.installSection(player, "hull", 0) == BodyRules.Check.OK, "the torso swap refused");
            // The Replicator's screen hides the shell as it appears, so a chat line says it is there, naming what it keeps.
            int kept = drone.modules().size() - 1;
            List<net.minecraft.network.chat.contents.TranslatableContents> told = chat.stream()
                    .map(packet -> ((net.minecraft.network.protocol.game.ClientboundSystemChatPacket) packet))
                    .filter(packet -> !packet.overlay())
                    .map(packet -> packet.content().getContents())
                    .filter(net.minecraft.network.chat.contents.TranslatableContents.class::isInstance)
                    .map(net.minecraft.network.chat.contents.TranslatableContents.class::cast)
                    .filter(words -> words.getKey().equals(BodyRules.droneShellLeftKey(kept))).toList();
            helper.assertTrue(told.size() == 1, "the swap said " + told.size() + " times that the old Drone stays with its " + kept + " modules");
            int named = Math.min(kept, BodyRules.MODULES_NAMED);
            helper.assertTrue(told.get(0).getArgs().length == named + (kept > named ? 1 : 0), "the line names " + told.get(0).getArgs().length
                    + " things for " + kept + " modules");
            TestPlayers.stopRecording(player);
            helper.assertTrue(Bodies.stats(player).size().equals(BuiltinBodies.MECH_SIZE), "not a Mech");
            long partsNow = player.getInventory().items.stream().filter(stack -> Parts.module(stack) != null || Parts.section(stack) != null).count();
            helper.assertTrue(partsNow == partsHeld - 1, "the swap handed the old Drone's parts out: " + partsHeld + " part stacks before, " + partsNow + " after");
            List<BodyHost> shells = player.serverLevel().getEntitiesOfClass(BodyHost.class, player.getBoundingBox().inflate(16.0),
                    host -> host.role() == HostRole.SHELL && player.getUUID().equals(host.owner()));
            helper.assertTrue(shells.size() == 1, "the swap left " + shells.size() + " shells");
            BodyHost shell = shells.get(0);
            UUID id = shell.getUUID();
            BodyData left = Bodies.data(shell);
            helper.assertTrue(left.sections().keySet().equals(drone.sections().keySet()), "the shell's sections are " + left.sections().keySet()
                    + ", the Drone's were " + drone.sections().keySet());
            helper.assertTrue(left.section("hull").is(ModItems.DRONE_HULL.get()) && IssuedParts.issued(left.section("hull")), "the shell's hull is "
                    + left.section("hull") + ", not the issued Drone hull");
            helper.assertTrue(left.module(HULL_CORE).isEmpty(), "the Mk II core stayed in the shell, not on the Mech");
            helper.assertTrue(left.modules().size() == drone.modules().size() - 1, "the shell holds " + left.modules().size() + " modules, the Drone had "
                    + drone.modules().size() + " with its core");
            helper.assertTrue(Links.state(player).known(id).isPresent(), "the shell list doesn't know the old Drone");
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link to the old Drone");
            helper.assertTrue(Bodies.stats(player).size().equals(BuiltinBodies.DRONE_SIZE), "linked, but not in a Drone");
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake back in the Mech");
            LinkOutboxGameTests.finish(helper, player, player.serverLevel(), id);
        });
    }
}
