package com.voidreclaimer.gametest.control;

import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.debug.ItemCensus;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.BodySnapshot;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A sneaking click on your own parked body asks first, and a second one on it in time scraps it ({@link com.voidreclaimer.link.ScrapAsk}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ScrapTwiceGameTests {
    private static final String KEY = "message.void_reclaimer.shell.";

    private ScrapTwiceGameTests() {}

    /** A player who sneaks, and two parked bodies of theirs, the first carrying seven diamonds. */
    private static void parked(GameTestHelper helper, BlockPos at, BiConsumer<ServerPlayer, List<BodyHost>> test) {
        TestAreas.inEntityTickingArea(helper, at, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            player.setShiftKeyDown(true);
            BodyHost first = park(player, 2.0);
            BodyHost second = park(player, -2.0);
            ListTag cargo = new ListTag();
            cargo.add(new ItemStack(Items.DIAMOND, 7).save(player.registryAccess()));
            first.setItems(cargo);
            test.accept(player, List.of(first, second));
        });
    }

    private static BodyHost park(ServerPlayer player, double away) {
        return BodyHost.spawn(player.serverLevel(), player.position().add(away, 0.0, 0.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
    }

    private static HostRole click(ServerPlayer player, BodyHost body) {
        body.interact(player, InteractionHand.MAIN_HAND);
        return body.role();
    }

    private static void finish(GameTestHelper helper, ServerPlayer player, List<BodyHost> bodies) {
        bodies.forEach(BodyHost::discard);
        player.setShiftKeyDown(false);
        player.setData(ModAttachments.LINK, LinkState.NONE);
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * One click changes nothing and asks; the next scraps the body, and its parts and cargo are in the wreck, as the question says. The
     * wreck then takes one click to salvage, sneaking or not.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSneakClickAsksAndTheSecondScraps(GameTestHelper helper) {
        parked(helper, new BlockPos(1_720_000, 80, 0), (player, bodies) -> {
            BodyHost body = bodies.get(0);
            ItemCensus had = ItemCensus.of(BodySnapshot.of(body), player.registryAccess());
            ItemCensus before = ItemCensus.of(player);
            var said = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
            HostRole once = click(player, body);
            ItemCensus kept = ItemCensus.of(BodySnapshot.of(body), player.registryAccess());
            HostRole twice = click(player, body);
            List<String> lines = said.stream().filter(ClientboundSystemChatPacket.class::isInstance).map(ClientboundSystemChatPacket.class::cast)
                    .filter(ClientboundSystemChatPacket::overlay).map(line -> line.content().getContents() instanceof TranslatableContents words ? words.getKey() : line.content().getString()).toList();
            TestPlayers.stopRecording(player);
            helper.assertTrue(once == HostRole.SHELL && kept.counts().equals(had.counts()), "after one click it is a " + once + " with " + kept.counts() + ", not a shell with " + had.counts());
            helper.assertTrue(twice == HostRole.WRECK, "after two clicks it is a " + twice);
            helper.assertTrue(lines.equals(List.of(KEY + "scrap_confirm", KEY + "scrapped")), "the player was told " + lines);
            click(player, body);
            var taken = ItemCensus.of(player).since(before);
            helper.assertTrue(body.isRemoved() && taken.equals(had.counts()), "one click on the wreck gave " + taken + " of " + had.counts() + ", the wreck gone: " + body.isRemoved());
            finish(helper, player, bodies);
        });
    }

    /** A click on another body is a first click again, on that one, and so is a return to the first. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void clicksOnTwoBodiesScrapNeither(GameTestHelper helper) {
        parked(helper, new BlockPos(1_720_000, 80, 1_000), (player, bodies) -> {
            click(player, bodies.get(0));
            click(player, bodies.get(1));
            click(player, bodies.get(0));
            List<HostRole> roles = bodies.stream().map(BodyHost::role).toList();
            helper.assertTrue(roles.equals(List.of(HostRole.SHELL, HostRole.SHELL)), "clicks on one, the other and the first again left " + roles);
            finish(helper, player, bodies);
        });
    }

    /** Past three seconds the second click only asks again, and the one after it scraps. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLateSecondClickScrapsNothing(GameTestHelper helper) {
        parked(helper, new BlockPos(1_720_000, 80, 2_000), (player, bodies) -> {
            BodyHost body = bodies.get(0);
            click(player, body);
            helper.runAfterDelay(61, () -> {
                HostRole late = click(player, body);
                HostRole after = click(player, body);
                helper.assertTrue(late == HostRole.SHELL, "a click after 61 ticks scrapped the body");
                helper.assertTrue(after == HostRole.WRECK, "the late click did not ask again: it is a " + after);
                finish(helper, player, bodies);
            });
        });
    }

    /**
     * A Deployer acts as its owner. Its click never sneaks, and it neither scraps the owner's parked body nor climbs into it, however often it
     * comes. A machine whose player does sneak has nobody to ask, so its first click scraps, as it did before there was a question.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMachinesClickIsNotAsked(GameTestHelper helper) {
        parked(helper, new BlockPos(1_720_000, 80, 3_000), (player, bodies) -> {
            BodyHost body = bodies.get(0);
            DeployerFakePlayer machine = new DeployerFakePlayer(player.serverLevel(), player.getUUID());
            click(machine, body);
            HostRole plain = click(machine, body);
            boolean gone = body.isRemoved();
            machine.setShiftKeyDown(true);
            HostRole sneaking = click(machine, body);
            helper.assertTrue(plain == HostRole.SHELL && !gone, "a Deployer's plain clicks left a " + plain + ", gone: " + gone);
            helper.assertTrue(sneaking == HostRole.WRECK, "a machine's sneaking click left a " + sneaking);
            finish(helper, player, bodies);
        });
    }
}
