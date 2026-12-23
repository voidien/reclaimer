package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.HudLink;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.relic.ArtifactStat;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.relic.Artifact;
import com.voidreclaimer.relic.ArtifactRolls;
import com.voidreclaimer.relic.ArtifactUse;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The HUD Link (docs/design/ui.md, "HUD Link"): fitted, it rides on the core as a component and the body counts it; swapping the core moves
 * it, either core of a body with two counts, taking it off gives it back, a saved core keeps it, a core broken down hands it back, and its recipe opens
 * at First Dust. The HUD Link Mk II ("HUD Link Mk II and AR"): fitted over a Mk I it swaps and gives the Mk I back, the HUD counts it, it
 * alone draws AR, and its recipe opens at Expansion and takes a Mk I.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HudLinkGameTests {
    private static final BodyData.Mount HULL_CORE = new BodyData.Mount("hull", ModuleKind.CORE, 0);
    private static final BodyData.Mount SECOND_CORE = new BodyData.Mount("hull", ModuleKind.CORE, 1);

    private HudLinkGameTests() {}

    /** The fit and remove commands put one Link on the starter core, where the body counts it, and take it back into the inventory. */
    @GameTest(template = "empty")
    public static void aFittedLinkRidesOnTheCoreAndComesBackWhenRemoved(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_243_000.5, 80, 0.5);
        try {
            helper.assertTrue(HudLinkGameTests.fittedApiIdMatches(), "the api's id is not the registered component's");
            helper.assertFalse(HudLinks.fitted(player), "a new body counts a HUD Link");
            var source = player.createCommandSourceStack().withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS);
            TestCommands.run(source, "void_reclaimer body hudlink @s fit");
            ItemStack core = Bodies.data(player).module(HULL_CORE);
            helper.assertTrue(HudLink.carries(core), "the core does not carry the Link: " + core.getComponentsPatch());
            helper.assertTrue(HudLinks.fitted(player), "the body does not count the fitted Link");
            helper.assertTrue(core.get(ModDataComponents.HUD_LINK.get()).stack().is(ModItems.HUD_LINK.get()), "the core carries " + core.get(ModDataComponents.HUD_LINK.get()));
            helper.assertTrue(links(player) == 1, "after the fit there are " + links(player) + " Links");

            ItemStack two = new ItemStack(ModItems.HUD_LINK.get(), 2);
            helper.assertTrue(HudLinks.fit(player, two) == HudLinks.Fit.ALREADY && two.getCount() == 2, "a second Link was taken: " + two);
            ItemStack sensor = new ItemStack(ModItems.DUST_SENSOR.get());
            helper.assertTrue(HudLinks.fit(player, sensor) == HudLinks.Fit.NOT_A_LINK && sensor.getCount() == 1, "a Dust Sensor went in as a Link");

            List<String> said = TestCommands.run(source, "void_reclaimer body hudlink @s status");
            helper.assertTrue(said.stream().anyMatch(line -> line.contains("hud_link")) && said.getLast().endsWith("yes"), "status said " + said);
            TestCommands.run(source, "void_reclaimer body hudlink @s remove");
            helper.assertFalse(HudLink.carries(Bodies.data(player).module(HULL_CORE)), "the core still carries the Link");
            helper.assertFalse(HudLinks.fitted(player), "the body counts a Link taken off");
            helper.assertTrue(TestPlayers.slotOf(player.getInventory(), ModItems.HUD_LINK.get()) >= 0, "the Link did not come back to the inventory");
            helper.assertTrue(links(player) == 1, "after the removal there are " + links(player) + " Links");

            // Fitted from a stack of two, one goes in and one stays.
            helper.assertTrue(HudLinks.fit(player, two) == HudLinks.Fit.OK && two.getCount() == 1, "fitting from two left " + two);

            // A flown drone body's own core takes none: that body goes home without the player's things.
            BodyData drone = Bodies.starter();
            drone = drone.withSection(drone.coreSocket(), com.voidreclaimer.body.IssuedParts.issue(drone.section(drone.coreSocket()).copy(),
                    com.voidreclaimer.body.IssuedParts.DRONE_BODY));
            Bodies.store(player, drone);
            ItemStack one = new ItemStack(ModItems.HUD_LINK.get());
            helper.assertTrue(HudLinks.fit(player, one) == HudLinks.Fit.DRONE_BODY && one.getCount() == 1, "a drone body's core took a Link");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * A core swapped for another hands its Link on, and the old core leaves without it; a new core that brings its own Link keeps it and the
     * old core keeps its own; a new frame (the Mech torso) keeps the Link on the core that rides into it. Never a Link made or lost.
     */
    @GameTest(template = "empty")
    public static void aCoreSwapMovesTheLinkToTheNewCore(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_244_000.5, 80, 0.5);
        try {
            helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK.get())) == HudLinks.Fit.OK, "the fit was refused");
            player.getInventory().items.set(1, new ItemStack(ModItems.CORE_MK2.get()));
            helper.assertTrue(Bodies.installModule(player, HULL_CORE, 1) == BodyRules.Check.OK, "the core swap was refused");
            ItemStack core = Bodies.data(player).module(HULL_CORE);
            helper.assertTrue(core.is(ModItems.CORE_MK2.get()) && HudLink.carries(core), "the new core does not carry the Link: " + core);
            ItemStack old = player.getInventory().items.get(1);
            helper.assertTrue(old.is(ModItems.CORE_MK1.get()) && !HudLink.carries(old), "the old core came back as " + old + " " + old.getComponentsPatch());
            helper.assertTrue(links(player) == 1, "after the swap there are " + links(player) + " Links");

            // A core of its own with a Link: each keeps its own.
            player.getInventory().items.set(2, carrying(new ItemStack(ModItems.CORE_MK2.get())));
            helper.assertTrue(Bodies.installModule(player, HULL_CORE, 2) == BodyRules.Check.OK, "the second swap was refused");
            helper.assertTrue(HudLink.carries(Bodies.data(player).module(HULL_CORE)), "the core that brought a Link lost it");
            helper.assertTrue(HudLink.carries(player.getInventory().items.get(2)), "the core that left lost its own Link");
            helper.assertTrue(links(player) == 2, "two Links became " + links(player));

            // The Mech step: a new core section, and the core with its Link rides into the new frame.
            player.getInventory().items.set(3, new ItemStack(ModItems.MECH_TORSO.get()));
            helper.assertTrue(Bodies.installSection(player, "hull", 3) == BodyRules.Check.OK, "the Mech torso was refused");
            helper.assertTrue(HudLinks.fitted(player), "the Mech lost the Link");
            helper.assertTrue(links(player) == 2, "after the Mech step there are " + links(player) + " Links");

            // The debug command's swap hands it on too.
            var source = player.createCommandSourceStack().withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS);
            TestCommands.run(source, "void_reclaimer body fit @s void_reclaimer:core_mk3");
            ItemStack fittedByCommand = Bodies.data(player).module(new BodyData.Mount(Bodies.data(player).coreSocket(), ModuleKind.CORE, 0));
            helper.assertTrue(fittedByCommand.is(ModItems.CORE_MK3.get()) && HudLink.carries(fittedByCommand),
                    "the core the command fitted is " + fittedByCommand + " " + fittedByCommand.getComponentsPatch());
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** A body with two cores (a datapack's section can have two mounts) counts a Link on either, and swapping the core that carries it moves it to the new core in the same mount. */
    @GameTest(template = "empty")
    public static void eitherOfTwoCoresCounts(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_245_000.5, 80, 0.5);
        try {
            BodyData two = twoCores();
            helper.assertFalse(HudLink.fitted(two), "a plain body with two cores counts a Link");
            helper.assertTrue(HudLink.fitted(two.withModule(SECOND_CORE, carrying(two.module(SECOND_CORE)))), "a Link on the second core is not counted");
            helper.assertTrue(HudLink.fitted(two.withModule(HULL_CORE, carrying(two.module(HULL_CORE)))), "a Link on the first core is not counted");

            Bodies.store(player, two.withModule(SECOND_CORE, carrying(two.module(SECOND_CORE))));
            helper.assertTrue(HudLinks.fitted(player), "the body does not count its second core's Link");
            helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK.get())) == HudLinks.Fit.ALREADY, "a second Link went into a body with two cores");
            player.getInventory().items.set(0, new ItemStack(ModItems.CORE_MK4.get()));
            helper.assertTrue(Bodies.installModule(player, SECOND_CORE, 0) == BodyRules.Check.OK, "the second core's swap was refused");
            BodyData after = Bodies.data(player);
            helper.assertTrue(HudLink.carries(after.module(SECOND_CORE)), "the second mount's new core does not carry the Link");
            helper.assertFalse(HudLink.carries(after.module(HULL_CORE)), "the Link moved to the first core");
            helper.assertTrue(links(player) == 1, "after the swap there are " + links(player) + " Links");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** A body saved and read again keeps the Link on its core, whole (a Link with its own name keeps it), and the cores still match. */
    @GameTest(template = "empty")
    public static void aSavedCoreKeepsItsLink(GameTestHelper helper) {
        RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());
        ItemStack named = new ItemStack(ModItems.HUD_LINK.get());
        named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Visor"));
        BodyData body = Bodies.starter();
        ItemStack core = body.module(HULL_CORE).copy();
        core.set(ModDataComponents.HUD_LINK.get(), HudLink.of(named));
        body = body.withModule(HULL_CORE, core);
        Tag saved = BodyData.CODEC.encodeStart(ops, body).getOrThrow();
        BodyData loaded = BodyData.CODEC.parse(ops, saved).getOrThrow();
        ItemStack read = loaded.module(HULL_CORE);
        HudLink link = read.get(ModDataComponents.HUD_LINK.get());
        helper.assertTrue(link != null, "the loaded core carries no Link: " + read.getComponentsPatch());
        helper.assertTrue(ItemStack.matches(link.stack(), named), "the Link came back as " + link.stack() + " " + link.stack().getComponentsPatch());
        helper.assertTrue(ItemStack.isSameItemSameComponents(read, core), "the loaded core does not match the saved one");
        helper.assertTrue(HudLink.fitted(loaded), "the loaded body does not count its Link");
        helper.assertTrue(loaded.unread().modules().isEmpty(), "the core was kept unread: " + loaded.unread().modules());
        helper.succeed();
    }

    /** The body as the client is sent it (the attachment's sync) carries the Link on its core, so the client counts it too. */
    @GameTest(template = "empty")
    public static void aSyncedBodyCarriesItsLink(GameTestHelper helper) {
        BodyData body = Bodies.starter();
        ItemStack named = new ItemStack(ModItems.HUD_LINK.get());
        named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Visor"));
        ItemStack core = body.module(HULL_CORE).copy();
        core.set(ModDataComponents.HUD_LINK.get(), HudLink.of(named));
        body = body.withModule(HULL_CORE, core);
        var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            BodyData.STREAM_CODEC.encode(buffer, body);
            BodyData sent = BodyData.STREAM_CODEC.decode(buffer);
            helper.assertTrue(HudLink.fitted(sent), "the body as sent counts no Link: " + sent.module(HULL_CORE).getComponentsPatch());
            helper.assertTrue(ItemStack.isSameItemSameComponents(sent.module(HULL_CORE), body.module(HULL_CORE)), "the core as sent is not the core");
            helper.assertTrue(ItemStack.matches(sent.module(HULL_CORE).get(ModDataComponents.HUD_LINK.get()).stack(), named),
                    "the Link as sent is " + sent.module(HULL_CORE).get(ModDataComponents.HUD_LINK.get()));
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    /**
     * Dying in the starter body leaves its issued core out of the wreck, and the Link it carried goes in on its own; so does a carried issued
     * core's Link. Never lost with the part.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLinkOnTheStarterCoreGoesIntoTheWreck(GameTestHelper helper) {
        net.minecraft.core.BlockPos origin = new net.minecraft.core.BlockPos(226_400, 300, 0);
        com.voidreclaimer.gametest.TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            var space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.starter());
            helper.assertTrue(com.voidreclaimer.body.IssuedParts.issued(Bodies.data(player).module(HULL_CORE)), "the starter core is not issued");
            helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK.get())) == HudLinks.Fit.OK, "the fit was refused");
            player.getInventory().setItem(0, carrying(com.voidreclaimer.body.IssuedParts.issue(new ItemStack(ModItems.CORE_MK1.get()), 0)));
            player.hasChangedDimension();
            player.hurt(space.damageSources().genericKill(), Float.MAX_VALUE);
            java.util.UUID id = com.voidreclaimer.gametest.TestEventListeners.WRECKS.remove(player.getUUID());
            helper.assertTrue(id != null && space.getEntity(id) instanceof com.voidreclaimer.link.BodyHost, "no wreck where the body died");
            var wreck = (com.voidreclaimer.link.BodyHost) space.getEntity(id);
            var registries = player.registryAccess();
            net.minecraft.nbt.ListTag items = wreck.items();
            int links = 0;
            for (int i = 0; i < items.size(); i++) {
                ItemStack stack = ItemStack.parseOptional(registries, items.getCompound(i));
                helper.assertFalse(com.voidreclaimer.body.IssuedParts.issued(stack), "the wreck kept an issued " + stack.getHoverName().getString());
                helper.assertFalse(HudLink.carries(stack), "the wreck holds a part still carrying a Link: " + stack);
                links += stack.is(ModItems.HUD_LINK.get()) ? stack.getCount() : 0;
            }
            helper.assertTrue(links == 2, "the wreck holds " + links + " HUD Links, not the fitted one and the carried core's");
            helper.assertFalse(HudLinks.fitted(player), "the new starter body came with a Link");
            wreck.discard();
            player.setData(com.voidreclaimer.registry.ModAttachments.LINK, com.voidreclaimer.link.LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * The Body tab's socket ({@code BodyActionPayload.fitHudLink}, {@link HudLinks#fitFromInventory}): a Link from an inventory slot goes on
     * the core the socket stands on and one leaves the slot; every refusal (not a Link, already one, no core, a drone body, a spectator, a slot
     * that is empty or out of range) changes nothing and says why.
     */
    @GameTest(template = "empty")
    public static void theSocketFitsALinkFromTheInventoryAndRefusesWithoutAChange(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_247_000.5, 80, 0.5);
        var said = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
        try {
            Bodies.store(player, Bodies.starter());
            player.getInventory().clearContent();
            player.getInventory().setItem(3, new ItemStack(ModItems.HUD_LINK.get(), 2));
            helper.assertTrue(HULL_CORE.equals(HudLinks.socket(Bodies.data(player))), "the socket stands on " + HudLinks.socket(Bodies.data(player)));

            helper.assertTrue(HudLinks.fitFromInventory(player, 3), "the fit from slot 3 was refused: " + keys(said));
            helper.assertTrue(HudLink.carries(Bodies.data(player).module(HULL_CORE)), "the core does not carry the Link");
            helper.assertTrue(player.getInventory().getItem(3).getCount() == 1, "slot 3 holds " + player.getInventory().getItem(3));
            helper.assertTrue(links(player) == 2, "after the fit there are " + links(player) + " Links");

            // Already one: the second stays where it is.
            helper.assertFalse(HudLinks.fitFromInventory(player, 3), "a second Link went in");
            helper.assertTrue(player.getInventory().getItem(3).getCount() == 1 && links(player) == 2, "a refused second Link changed the count");
            helper.assertTrue(keys(said).getLast().equals("message.void_reclaimer.hud_link.already"), "said " + keys(said));

            // Not a Link, an empty slot, a slot out of range.
            HudLinks.removeToInventory(player);
            player.getInventory().setItem(4, new ItemStack(ModItems.DUST_SENSOR.get()));
            helper.assertFalse(HudLinks.fitFromInventory(player, 4), "a Dust Sensor went in as a Link");
            helper.assertTrue(player.getInventory().getItem(4).getCount() == 1, "the Dust Sensor was taken");
            helper.assertTrue(keys(said).getLast().equals("message.void_reclaimer.hud_link.not_a_link"), "said " + keys(said));
            for (int slot : new int[] {5, -1, player.getInventory().items.size()}) {
                helper.assertFalse(HudLinks.fitFromInventory(player, slot), "slot " + slot + " fitted a Link");
            }
            helper.assertFalse(HudLinks.fitted(player), "a refused fit left a Link on the core");
            helper.assertTrue(links(player) == 2, "after the refusals there are " + links(player) + " Links");

            // No core.
            Bodies.store(player, Bodies.starter().withModule(HULL_CORE, ItemStack.EMPTY));
            int at = TestPlayers.slotOf(player.getInventory(), ModItems.HUD_LINK.get());
            helper.assertFalse(HudLinks.fitFromInventory(player, at), "a body with no core took a Link");
            helper.assertTrue(keys(said).getLast().equals("message.void_reclaimer.hud_link.no_core"), "said " + keys(said));

            // A flown drone body's own core.
            BodyData drone = Bodies.starter();
            drone = drone.withSection(drone.coreSocket(), com.voidreclaimer.body.IssuedParts.issue(drone.section(drone.coreSocket()).copy(),
                    com.voidreclaimer.body.IssuedParts.DRONE_BODY));
            Bodies.store(player, drone);
            helper.assertFalse(HudLinks.fitFromInventory(player, at), "a drone body's core took a Link");
            helper.assertTrue(keys(said).getLast().equals("message.void_reclaimer.hud_link.drone_body"), "said " + keys(said));

            // A spectator.
            Bodies.store(player, Bodies.starter());
            player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            helper.assertFalse(HudLinks.fitFromInventory(player, at), "a spectator fitted a Link");
            helper.assertTrue(keys(said).getLast().equals(HudLinks.SPECTATOR), "said " + keys(said));
            helper.assertFalse(HudLinks.fitted(player), "a refused fit left a Link on the core");
            helper.assertTrue(player.getInventory().getItem(at).getCount() == 2 && links(player) == 2, "the refusals changed the Links: " + links(player));
            helper.succeed();
        } finally {
            TestPlayers.stopRecording(player);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            TestPlayers.remove(player);
        }
    }

    /**
     * The socket's [Remove] ({@link HudLinks#removeToInventory}) gives the Link back into the inventory; with no slot free it stays on the core
     * and nothing is dropped or made; a spectator can't take it out.
     */
    @GameTest(template = "empty")
    public static void theSocketsRemoveGivesTheLinkBackAndNeverDupesIt(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_248_000.5, 80, 0.5);
        var said = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
        try {
            Bodies.store(player, Bodies.starter());
            player.getInventory().clearContent();
            helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK.get())) == HudLinks.Fit.OK, "the fit was refused");

            // A full inventory: the Link stays on the core.
            var items = player.getInventory().items;
            for (int i = 0; i < items.size(); i++) {
                items.set(i, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
            }
            helper.assertFalse(HudLinks.removeToInventory(player), "the Link came off into a full inventory");
            helper.assertTrue(HudLinks.fitted(player), "the Link left the core with no slot to go to");
            helper.assertTrue(links(player) == 1, "with a full inventory there are " + links(player) + " Links");
            helper.assertTrue(keys(said).getLast().equals(HudLinks.NO_ROOM), "said " + keys(said));
            var dropped = player.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(8),
                    item -> item.getItem().is(ModItems.HUD_LINK.get()));
            helper.assertTrue(dropped.isEmpty(), "a Link was dropped: " + dropped);

            // A spectator.
            items.set(0, ItemStack.EMPTY);
            player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            helper.assertFalse(HudLinks.removeToInventory(player), "a spectator took the Link out");
            helper.assertTrue(HudLinks.fitted(player) && items.get(0).isEmpty(), "a spectator's removal changed something");
            helper.assertTrue(keys(said).getLast().equals(HudLinks.SPECTATOR), "said " + keys(said));
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);

            // A free slot: it comes back, once.
            helper.assertTrue(HudLinks.removeToInventory(player), "the Link did not come off");
            helper.assertFalse(HudLink.carries(Bodies.data(player).module(HULL_CORE)), "the core still carries the Link");
            helper.assertTrue(items.get(0).is(ModItems.HUD_LINK.get()) && items.get(0).getCount() == 1, "slot 0 holds " + items.get(0));
            helper.assertTrue(links(player) == 1, "after the removal there are " + links(player) + " Links");
            helper.assertFalse(HudLinks.removeToInventory(player), "a second removal gave something back");
            helper.assertTrue(links(player) == 1, "after a second removal there are " + links(player) + " Links");
            helper.succeed();
        } finally {
            TestPlayers.stopRecording(player);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            TestPlayers.remove(player);
        }
    }

    /** The lang keys of the system lines (the action bar's among them) a test player was sent, oldest first. */
    private static List<String> keys(List<net.minecraft.network.protocol.Packet<?>> said) {
        return said.stream().map(packet -> ((net.minecraft.network.protocol.game.ClientboundSystemChatPacket) packet).content().getContents())
                .map(contents -> contents instanceof net.minecraft.network.chat.contents.TranslatableContents key ? key.getKey() : contents.toString())
                .toList();
    }

    /** A core broken down for dust hands back the Link it carried, so only the core is lost. */
    @GameTest(template = "empty")
    public static void aCoreBrokenDownGivesItsLinkBack(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_246_000.5, 80, 0.5);
        try {
            ItemStack core = carrying(new ItemStack(ModItems.CORE_MK2.get()));
            core.set(ModDataComponents.ARTIFACT.get(), new Artifact(ArtifactRolls.WORN, List.of(), List.of(), Map.of(ArtifactStat.DRAIN, 1.5f), false));
            player.inventoryMenu.setCarried(core);
            helper.assertTrue(ArtifactUse.breakDownCarried(player, player.inventoryMenu), "the artifact core was not broken down");
            helper.assertTrue(TestPlayers.slotOf(player.getInventory(), ModItems.HUD_LINK.get()) >= 0, "the Link was lost with the core");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** {@code replicator/hud_link}: one HUD Link, at First Dust, 8/4/0/4 and a circuit or 12/12/0/4 alone, 30 s. */
    @GameTest(template = "empty")
    public static void theRecipeOpensAtFirstDust(GameTestHelper helper) {
        var holder = helper.getLevel().getServer().getRecipeManager().byKey(VoidReclaimer.id("replicator/hud_link")).orElse(null);
        helper.assertTrue(holder != null && holder.value() instanceof ReplicatorRecipe, "no Replicator recipe replicator/hud_link");
        ReplicatorRecipe recipe = (ReplicatorRecipe) holder.value();
        ItemStack result = recipe.assemble(null, helper.getLevel().registryAccess());
        helper.assertTrue(result.is(ModItems.HUD_LINK.get()) && result.getCount() == 1, "it gives " + result);
        helper.assertTrue(HudLink.isLink(result), "what it gives is not in #void_reclaimer:hud_links");
        helper.assertTrue(recipe.milestone().equals(Milestones.FIRST_DUST), "it opens at " + recipe.milestone().location());
        helper.assertTrue(recipe.cost().equals(DustCost.of(8, 4, 0, 4)), "it costs " + recipe.cost());
        helper.assertTrue(recipe.dustOnly().equals(java.util.Optional.of(DustCost.of(12, 12, 0, 4))), "alone in dust it costs " + recipe.dustOnly());
        helper.assertTrue(recipe.ticks() == 600, "it takes " + recipe.ticks() + " ticks");
        helper.assertTrue(recipe.inputs().size() == 1 && recipe.inputs().getFirst().count() == 1
                && recipe.inputs().getFirst().test(new ItemStack(com.voidreclaimer.registry.ModMaterials.CIRCUIT.get())), "it takes " + recipe.inputs());
        helper.succeed();
    }

    /**
     * The Body tab's socket fits a Mk II over a Mk I: the Mk II goes on the same core, the Mk I comes back into the slot the Mk II left, the
     * HUD counts it and it draws AR, where the Mk I did not. Never the other way: a Mk I over a Mk II, or a second Mk II, is refused unchanged.
     */
    @GameTest(template = "empty")
    public static void aMk2FittedOverAMk1SwapsAndGivesTheMk1Back(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_249_000.5, 80, 0.5);
        try {
            Bodies.store(player, Bodies.starter());
            player.getInventory().clearContent();
            helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK.get())) == HudLinks.Fit.OK, "the Mk I fit was refused");
            helper.assertTrue(HudLinks.fitted(player) && !HudLinks.drawsAr(player), "a Mk I: fitted " + HudLinks.fitted(player) + ", AR " + HudLinks.drawsAr(player));

            player.getInventory().setItem(5, new ItemStack(ModItems.HUD_LINK_MK2.get()));
            helper.assertTrue(HudLinks.canFit(Bodies.data(player), player.getInventory().getItem(5)) == HudLinks.Fit.OK, "the socket does not offer the Mk II");
            helper.assertTrue(HudLinks.fitFromInventory(player, 5), "the Mk II fit over the Mk I was refused");
            ItemStack core = Bodies.data(player).module(HULL_CORE);
            helper.assertTrue(core.get(ModDataComponents.HUD_LINK.get()).stack().is(ModItems.HUD_LINK_MK2.get()), "the core carries " + core.get(ModDataComponents.HUD_LINK.get()));
            helper.assertTrue(HudLinks.fitted(player), "the HUD does not count the Mk II");
            helper.assertTrue(HudLinks.drawsAr(player), "the Mk II does not draw AR");
            helper.assertTrue(player.getInventory().getItem(5).is(ModItems.HUD_LINK.get()), "slot 5 holds " + player.getInventory().getItem(5));
            helper.assertTrue(count(player, ModItems.HUD_LINK.get()) == 1 && count(player, ModItems.HUD_LINK_MK2.get()) == 1,
                    "after the swap there are " + count(player, ModItems.HUD_LINK.get()) + " Mk I and " + count(player, ModItems.HUD_LINK_MK2.get()) + " Mk II");

            // No way back down, and no second Mk II.
            helper.assertFalse(HudLinks.fitFromInventory(player, 5), "a Mk I went on over the Mk II");
            ItemStack another = new ItemStack(ModItems.HUD_LINK_MK2.get());
            helper.assertTrue(HudLinks.fit(player, another) == HudLinks.Fit.ALREADY && another.getCount() == 1, "a second Mk II was taken");
            helper.assertTrue(Bodies.data(player).module(HULL_CORE).get(ModDataComponents.HUD_LINK.get()).stack().is(ModItems.HUD_LINK_MK2.get()),
                    "a refused fit changed the core's Link");
            helper.assertTrue(count(player, ModItems.HUD_LINK.get()) == 1, "a refused Mk I left the inventory");

            List<String> said = TestCommands.run(player.createCommandSourceStack().withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS),
                    "void_reclaimer body hudlink @s status");
            helper.assertTrue(said.stream().anyMatch(line -> line.startsWith("AR drawn") && line.endsWith("yes")), "status said " + said);

            // Taken off, it draws no AR.
            helper.assertTrue(HudLinks.removeToInventory(player), "the Mk II did not come off");
            helper.assertFalse(HudLinks.drawsAr(player) || HudLinks.fitted(player), "a body with no Link still counts one");
            helper.assertTrue(count(player, ModItems.HUD_LINK_MK2.get()) == 1, "after the removal there are " + count(player, ModItems.HUD_LINK_MK2.get()) + " Mk II");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * {@code replicator/hud_link_mk2}: one HUD Link Mk II (a Link that draws AR), at Expansion, for a HUD Link Mk I, two circuits and the
     * Vessel Sensor's dust, 60 s, and no dust-alone price (it is made from the Mk I).
     */
    @GameTest(template = "empty")
    public static void theMk2RecipeOpensAtExpansionAndTakesAMk1(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var holder = recipes.byKey(VoidReclaimer.id("replicator/hud_link_mk2")).orElse(null);
        helper.assertTrue(holder != null && holder.value() instanceof ReplicatorRecipe, "no Replicator recipe replicator/hud_link_mk2");
        ReplicatorRecipe recipe = (ReplicatorRecipe) holder.value();
        ItemStack result = recipe.assemble(null, helper.getLevel().registryAccess());
        helper.assertTrue(result.is(ModItems.HUD_LINK_MK2.get()) && result.getCount() == 1, "it gives " + result);
        helper.assertTrue(HudLink.isLink(result) && HudLink.isArLink(result), "what it gives is not a HUD Link that draws AR");
        helper.assertFalse(HudLink.isArLink(new ItemStack(ModItems.HUD_LINK.get())), "the Mk I is in #void_reclaimer:ar_links");
        helper.assertTrue(recipe.milestone().equals(Milestones.EXPANSION), "it opens at " + recipe.milestone().location());
        ReplicatorRecipe sensor = (ReplicatorRecipe) recipes.byKey(VoidReclaimer.id("replicator/vessel_sensor")).orElseThrow().value();
        helper.assertTrue(recipe.cost().equals(sensor.cost()), "it costs " + recipe.cost() + ", the Vessel Sensor " + sensor.cost());
        helper.assertTrue(recipe.dustOnly().isEmpty(), "it has a dust-alone price " + recipe.dustOnly());
        helper.assertTrue(recipe.ticks() == 1200, "it takes " + recipe.ticks() + " ticks");
        ItemStack circuit = new ItemStack(com.voidreclaimer.registry.ModMaterials.CIRCUIT.get());
        ItemStack mk1 = new ItemStack(ModItems.HUD_LINK.get());
        helper.assertTrue(recipe.inputs().size() == 2
                && recipe.inputs().stream().anyMatch(input -> input.count() == 2 && input.ingredient().test(circuit))
                && recipe.inputs().stream().anyMatch(input -> input.count() == 1 && input.ingredient().test(mk1)), "it takes " + recipe.inputs());
        helper.succeed();
    }

    /**
     * A Mk II fitted over a Mk I never drops the Mk I into space: from a slot of two, or from a locked (give-only) slot, with no other slot
     * free, the socket refuses and says so, and the debug fit does the same; nothing changes and nothing is dropped. A lone Mk II in an open
     * slot of a full inventory still swaps, the Mk I taking its slot.
     */
    @GameTest(template = "empty")
    public static void aMk2SwapWithNoRoomForTheMk1IsRefusedAndDropsNothing(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_250_000.5, 80, 0.5);
        var said = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
        try {
            Bodies.store(player, Bodies.starter());
            player.getInventory().clearContent();
            helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK.get())) == HudLinks.Fit.OK, "the Mk I fit was refused");
            var items = player.getInventory().items;
            for (int i = 0; i < items.size(); i++) {
                items.set(i, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
            }
            items.set(3, new ItemStack(ModItems.HUD_LINK_MK2.get(), 2));
            helper.assertFalse(HudLinks.fitFromInventory(player, 3), "a Mk II from a slot of two went on with no room for the Mk I");
            helper.assertTrue(keys(said).getLast().equals(HudLinks.NO_ROOM), "said " + keys(said));
            helper.assertTrue(items.get(3).getCount() == 2 && !HudLinks.drawsAr(player) && HudLinks.fitted(player), "a refused swap changed something");
            ItemStack loose = new ItemStack(ModItems.HUD_LINK_MK2.get());
            helper.assertTrue(HudLinks.fit(player, loose) == HudLinks.Fit.NO_ROOM && loose.getCount() == 1, "the debug fit swapped with no room");

            // A locked slot is not freed for the Mk I.
            int locked = items.size() - 1;
            helper.assertTrue(com.voidreclaimer.body.InventoryLock.isLocked(player, locked), "slot " + locked + " is not locked for the starter body");
            items.set(3, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
            items.set(locked, new ItemStack(ModItems.HUD_LINK_MK2.get()));
            helper.assertFalse(HudLinks.fitFromInventory(player, locked), "a Mk II from a locked slot went on with no room for the Mk I");
            helper.assertTrue(items.get(locked).is(ModItems.HUD_LINK_MK2.get()) && !HudLinks.drawsAr(player), "a refused swap from a locked slot changed something");
            var dropped = player.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(8),
                    item -> item.getItem().is(ModItems.HUD_LINK.get()) || item.getItem().is(ModItems.HUD_LINK_MK2.get()));
            helper.assertTrue(dropped.isEmpty(), "a Link was dropped: " + dropped);

            // A lone Mk II in an open slot: the Mk I takes its place.
            items.set(locked, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
            items.set(3, new ItemStack(ModItems.HUD_LINK_MK2.get()));
            helper.assertTrue(HudLinks.fitFromInventory(player, 3), "a lone Mk II was refused: " + keys(said));
            helper.assertTrue(HudLinks.drawsAr(player) && items.get(3).is(ModItems.HUD_LINK.get()), "slot 3 holds " + items.get(3));
            helper.succeed();
        } finally {
            TestPlayers.stopRecording(player);
            TestPlayers.remove(player);
        }
    }

    /**
     * The swap on a docked body and one with two cores: with a Drone docked in a Mech, the Mk II goes on the Drone's core in place of its Mk I, the Mech
     * frame stays whole and its idle core keeps its own Link; on two cores it goes on whichever core carries the Mk I, the other left alone.
     */
    @GameTest(template = "empty")
    public static void aMk2SwapsOnTheCoreThatRunsADockedBodyOrOnEitherOfTwo(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_261_000.5, 80, 0.5);
        try {
            player.getInventory().clearContent();
            BodyData drone = Bodies.preset(BuiltinBodies.DRONE);
            BodyData mech = Bodies.preset(BuiltinBodies.MECH);
            BodyData.Mount droneCore = coreOf(drone);
            BodyData.Mount mechCore = coreOf(mech);
            helper.assertTrue(droneCore != null && mechCore != null, "a preset has no core: Drone " + droneCore + ", Mech " + mechCore);
            BodyData frame = mech.withModule(mechCore, carrying(mech.module(mechCore)));
            Bodies.store(player, frame.withDocked(drone.withModule(droneCore, carrying(drone.module(droneCore)))));
            helper.assertTrue(HudLinks.fitted(player) && !HudLinks.drawsAr(player), "the docked Mk I: fitted " + HudLinks.fitted(player) + ", AR " + HudLinks.drawsAr(player));

            helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK_MK2.get())) == HudLinks.Fit.OK, "the Mk II fit was refused");
            BodyData after = Bodies.data(player);
            helper.assertTrue(after.docked() != null, "the Mech frame was lost: the body is " + after);
            helper.assertTrue(after.withDocked(null).equals(frame), "the Mech frame changed: its idle core holds " + after.module(mechCore).getComponentsPatch());
            HudLink onDrone = after.docked().module(droneCore).get(ModDataComponents.HUD_LINK.get());
            helper.assertTrue(onDrone != null && onDrone.stack().is(ModItems.HUD_LINK_MK2.get()), "the Drone's core carries " + onDrone);
            helper.assertTrue(HudLinks.drawsAr(player), "the docked Mk II does not draw AR");
            helper.assertTrue(TestPlayers.slotOf(player.getInventory(), ModItems.HUD_LINK.get()) >= 0, "the Drone's Mk I did not come back");

            for (BodyData.Mount carrier : new BodyData.Mount[] {SECOND_CORE, HULL_CORE}) {
                BodyData.Mount other = carrier.equals(SECOND_CORE) ? HULL_CORE : SECOND_CORE;
                BodyData two = twoCores();
                Bodies.store(player, two.withModule(carrier, carrying(two.module(carrier))));
                helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK_MK2.get())) == HudLinks.Fit.OK, "the Mk II fit on two cores was refused");
                HudLink on = Bodies.data(player).module(carrier).get(ModDataComponents.HUD_LINK.get());
                helper.assertTrue(on != null && on.stack().is(ModItems.HUD_LINK_MK2.get()), "core " + carrier.index() + " carries " + on);
                helper.assertFalse(HudLink.carries(Bodies.data(player).module(other)), "core " + other.index() + " took a Link");
            }
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * The extension points {@code #void_reclaimer:hud_links} and {@code #void_reclaimer:ar_links}: the GameTest pack puts an echo shard in
     * both, so it fits over a Mk I as a Mk II does, gives the Mk I back and draws AR; a Mk II then is no upgrade on it.
     */
    @GameTest(template = "empty")
    public static void aPacksArLinkSwapsOverAMk1AndDrawsAr(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_262_000.5, 80, 0.5);
        try {
            Bodies.store(player, Bodies.starter());
            player.getInventory().clearContent();
            ItemStack shard = new ItemStack(net.minecraft.world.item.Items.ECHO_SHARD);
            helper.assertTrue(HudLink.isArLink(shard), "the test pack's echo shard is not a Link that draws AR");
            helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK.get())) == HudLinks.Fit.OK, "the Mk I fit was refused");
            helper.assertTrue(HudLinks.fit(player, shard) == HudLinks.Fit.OK && shard.isEmpty(), "the echo shard did not go on over the Mk I");
            HudLink on = Bodies.data(player).module(HULL_CORE).get(ModDataComponents.HUD_LINK.get());
            helper.assertTrue(on != null && on.stack().is(net.minecraft.world.item.Items.ECHO_SHARD), "the core carries " + on);
            helper.assertTrue(HudLinks.drawsAr(player), "the echo shard does not draw AR");
            helper.assertTrue(TestPlayers.slotOf(player.getInventory(), ModItems.HUD_LINK.get()) >= 0, "the Mk I did not come back");
            helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK_MK2.get())) == HudLinks.Fit.ALREADY, "a Mk II went on over the echo shard");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** The starter Drone with a second core mount on its hull and a Core Mk I in it. */
    private static BodyData twoCores() {
        return com.voidreclaimer.gametest.TestBodies.withSecondCore(Bodies.preset(BuiltinBodies.DRONE), new ItemStack(ModItems.CORE_MK1.get()));
    }

    /** A mount of {@code body}'s own that holds a core, or null. */
    @javax.annotation.Nullable
    private static BodyData.Mount coreOf(BodyData body) {
        return body.modules().entrySet().stream().filter(entry -> entry.getKey().kind() == ModuleKind.CORE && !entry.getValue().isEmpty())
                .map(Map.Entry::getKey).findFirst().orElse(null);
    }

    /** The {@code item}s the player has, loose in the inventory or as the Link a core carries (there or in the body). */
    private static int count(ServerPlayer player, net.minecraft.world.item.Item item) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(item)) {
                count += stack.getCount();
            }
            HudLink link = stack.get(ModDataComponents.HUD_LINK.get());
            if (link != null && link.stack().is(item)) {
                count += stack.getCount();
            }
        }
        for (BodyData body : Bodies.data(player).bodies()) {
            for (ItemStack module : body.fittedModules()) {
                HudLink link = module.get(ModDataComponents.HUD_LINK.get());
                if (link != null && link.stack().is(item)) {
                    count++;
                }
            }
        }
        return count;
    }

    private static boolean fittedApiIdMatches() {
        return HudLink.ID.equals(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(ModDataComponents.HUD_LINK.get()));
    }

    private static ItemStack carrying(ItemStack core) {
        ItemStack copy = core.copy();
        copy.set(ModDataComponents.HUD_LINK.get(), HudLink.of(new ItemStack(ModItems.HUD_LINK.get())));
        return copy;
    }

    /** Every HUD Link the player has: loose in the inventory, and carried on a core there or in the body. */
    private static int links(ServerPlayer player) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.HUD_LINK.get())) {
                count += stack.getCount();
            }
            if (HudLink.carries(stack)) {
                count += stack.getCount();
            }
        }
        for (BodyData body : Bodies.data(player).bodies()) {
            for (ItemStack module : body.fittedModules()) {
                if (HudLink.carries(module)) {
                    count++;
                }
            }
            for (ItemStack waiting : body.pending()) {
                if (HudLink.carries(waiting) || waiting.is(ModItems.HUD_LINK.get())) {
                    count += waiting.getCount();
                }
            }
        }
        return count;
    }
}
