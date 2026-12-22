package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.core.BackupCoreList;
import com.voidreclaimer.debug.ItemCensus;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.BodySnapshot;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A destroyed shell leaves a wreck, and nothing it held is lost on the way. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LinkWreckGameTests {
    private static final Vec3 AWAY = new Vec3(0.0, 0.0, 4.0);

    private LinkWreckGameTests() {}

    /** A player with an empty inventory beside a shell carrying a kit. */
    private static void beside(GameTestHelper helper, BlockPos origin, BiConsumer<ServerPlayer, BodyHost> test) {
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            LinkGameTests.kitOne(player, Bodies.preset(BuiltinBodies.DRONE));
            BodyHost shell = BodyHost.spawn(player.serverLevel(), player.position().add(AWAY), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            BodySnapshot.take(player).applyTo(shell);
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            player.getInventory().clearContent();
            test.accept(player, shell);
        });
    }

    private static void finish(GameTestHelper helper, ServerPlayer player, BodyHost host) {
        if (!host.isRemoved()) {
            host.discard();
        }
        player.getInventory().clearContent();
        player.setData(ModAttachments.LINK, LinkState.NONE);
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * A shell with a Mech docked in it, and a Drone docked in the Mech (modular body PR 1b): the item census counts the docked bodies'
     * parts, its wreck holds them all, with those of a docked body kept as saved, and the wreck's body, only a look, keeps none docked, or
     * they would be two.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aWreckHoldsTheBodiesDockedInIt(GameTestHelper helper) {
        beside(helper, new BlockPos(81_400, 80, 0), (player, shell) -> {
            ItemCensus alone = ItemCensus.of(BodySnapshot.of(shell), player.registryAccess());
            BodyData mech = Bodies.preset(BuiltinBodies.MECH).withDocked(Bodies.preset(BuiltinBodies.DRONE));
            int inDocked = 0;
            for (BodyData body : mech.bodies()) {
                for (ItemStack stack : body.sections().values()) {
                    inDocked += stack.getCount();
                }
                for (ItemStack stack : body.modules().values()) {
                    inDocked += stack.getCount();
                }
            }
            // And one more docked body kept as saved, as it can't be read (its core socket is not a string), holding two emeralds.
            CompoundTag kept = new CompoundTag();
            kept.putInt("core_socket", 5);
            CompoundTag section = new CompoundTag();
            section.putString("socket", "core");
            section.put("item", new ItemStack(Items.EMERALD, 2).save(player.registryAccess()));
            kept.put("sections", com.voidreclaimer.registry.ModCodecs.listOf(List.of(section)));
            shell.setData(ModAttachments.BODY, shell.getData(ModAttachments.BODY).withDocked(mech)
                    .withUnread(new BodyData.Unread(List.of(), List.of(), List.of(), List.of(kept))));
            ItemCensus carried = ItemCensus.of(BodySnapshot.of(shell), player.registryAccess());
            helper.assertTrue(inDocked > 0 && carried.total() == alone.total() + inDocked + 2,
                    "the census counts " + (carried.total() - alone.total()) + " of the docked bodies' " + inDocked + " parts and 2 emeralds");
            // The emeralds can be read, so the census counts them as emeralds, as the wreck's loot will: no false change across the wreck.
            helper.assertTrue(carried.counts().getOrDefault(ItemCensus.UNREAD + "minecraft:emerald", 0) == 0
                    && carried.counts().getOrDefault("minecraft:emerald", 0) >= 2, "the census counts the readable emeralds as " + carried.counts());
            shell.kill();
            helper.assertTrue(shell.role() == HostRole.WRECK, "the shell is a " + shell.role());
            helper.assertTrue(shell.getData(ModAttachments.BODY).docked() == null && shell.getData(ModAttachments.BODY).unread().docked().isEmpty(),
                    "the wreck's look still holds a docked body");
            // More than an inventory holds, so the loot is counted where it lies.
            int loot = 0;
            ListTag items = shell.items();
            for (int i = 0; i < items.size(); i++) {
                loot += ItemStack.parse(player.registryAccess(), items.getCompound(i)).map(ItemStack::getCount).orElse(0);
            }
            helper.assertTrue(loot == carried.total(), "the wreck holds " + loot + " items of the " + carried.total() + " carried");
            finish(helper, player, shell);
        });
    }

    /**
     * A drone body that goes home (the player wakes, or the drone dies) hands back the bodies docked in it with all they hold (modular
     * body PR 1b): a readable docked body's parts and waiting items go home as items; of a docked body that can't be read, the items that
     * can be read go home as items and the rest as saved.
     */
    @GameTest(template = "empty")
    public static void aDroneBodyHandsBackTheBodiesDockedInIt(GameTestHelper helper) {
        net.minecraft.core.RegistryAccess registries = helper.getLevel().registryAccess();
        BodyData mech = Bodies.preset(BuiltinBodies.MECH).withDocked(Bodies.preset(BuiltinBodies.DRONE));
        int inDocked = 0;
        for (BodyData body : mech.bodies()) {
            for (ItemStack stack : body.sections().values()) {
                inDocked += com.voidreclaimer.link.DroneBodies.own(stack) ? 0 : stack.getCount();
            }
            for (ItemStack stack : body.modules().values()) {
                inDocked += com.voidreclaimer.link.DroneBodies.own(stack) ? 0 : stack.getCount();
            }
        }
        CompoundTag kept = new CompoundTag();
        kept.putInt("core_socket", 5);
        CompoundTag section = new CompoundTag();
        section.putString("socket", "core");
        section.put("item", new ItemStack(Items.EMERALD, 2).save(registries));
        kept.put("sections", com.voidreclaimer.registry.ModCodecs.listOf(List.of(section)));
        CompoundTag gone = com.voidreclaimer.debug.UnreadReadout.unreadableItem(false);
        kept.put("pending", com.voidreclaimer.registry.ModCodecs.listOf(List.of(gone)));
        BodyData drone = BodyData.EMPTY.withDocked(mech).withUnread(new BodyData.Unread(List.of(), List.of(), List.of(), List.of(kept)));
        BodySnapshot snapshot = new BodySnapshot(drone, new com.voidreclaimer.energy.EnergyData(0f, 0f, false),
                com.voidreclaimer.tether.TetherData.NONE, new ListTag(), 0, 20f, new ListTag());
        com.voidreclaimer.link.DroneBodies.Back back = com.voidreclaimer.link.DroneBodies.back(new CompoundTag(), snapshot, 0L, null, registries);
        int home = back.home().stream().mapToInt(ItemStack::getCount).sum();
        int emeralds = back.home().stream().filter(stack -> stack.is(Items.EMERALD)).mapToInt(ItemStack::getCount).sum();
        helper.assertTrue(inDocked > 0 && home == inDocked + 2 && emeralds == 2,
                "home went " + home + " items, " + emeralds + " emeralds, of the docked bodies' " + inDocked + " parts and 2 emeralds");
        helper.assertTrue(back.homeUnread().equals(List.of(gone)), "home went as saved " + back.homeUnread() + ", not the gone mod's item");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDestroyedShellLeavesAWreckWithEverythingInIt(GameTestHelper helper) {
        beside(helper, new BlockPos(81_100, 80, 0), (player, shell) -> {
            ItemCensus carried = ItemCensus.of(BodySnapshot.of(shell), player.registryAccess());
            ItemCensus own = ItemCensus.of(player);
            helper.assertTrue(carried.total() > 0, "the shell carries nothing, so this checks nothing");
            shell.kill();
            helper.assertTrue(shell.role() == HostRole.WRECK, "the shell is a " + shell.role());
            helper.assertFalse(shell.isDeadOrDying(), "a wreck is lying dying");
            helper.assertTrue(Links.link(player, shell) == Links.Result.NOT_A_SHELL, "linked to a wreck");
            helper.runAfterDelay(30, () -> {
                helper.assertFalse(shell.isRemoved(), "the wreck went away by itself");
                shell.interact(player, InteractionHand.MAIN_HAND);
                helper.assertTrue(ItemCensus.of(player).since(own).equals(carried.counts()),
                        "taken " + ItemCensus.of(player).since(own) + ", carried " + carried.counts());
                helper.assertTrue(shell.isRemoved(), "the empty wreck stayed");
                finish(helper, player, shell);
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aWreckKeepsWhatDoesNotFit(GameTestHelper helper) {
        beside(helper, new BlockPos(81_300, 80, 0), (player, shell) -> {
            shell.kill();
            Inventory inventory = player.getInventory();
            for (int slot = 0; slot < inventory.items.size(); slot++) {
                inventory.items.set(slot, new ItemStack(Items.STICK, 64));
            }
            inventory.offhand.set(0, new ItemStack(Items.STICK, 64));
            int before = shell.items().size();
            shell.interact(player, InteractionHand.MAIN_HAND);
            helper.assertFalse(shell.isRemoved(), "a wreck with its contents left went away");
            helper.assertTrue(shell.items().size() == before, "items left the wreck with nowhere to go: " + shell.items().size() + " of " + before);
            finish(helper, player, shell);
        });
    }

    /** Parts and an item from a mod that has gone, kept as saved on the shell's body, go into its wreck's loot and stay there. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aWreckKeepsAGoneModsParts(GameTestHelper helper) {
        beside(helper, new BlockPos(81_600, 80, 0), (player, shell) -> {
            CompoundTag section = new CompoundTag();
            section.putString("socket", "gone_socket");
            section.put("item", goneItem());
            CompoundTag module = new CompoundTag();
            module.put("item", goneItem());
            BodyData.Unread unread = new BodyData.Unread(List.of(section), List.of(module), List.of(goneItem()));
            shell.setData(ModAttachments.BODY, shell.getData(ModAttachments.BODY).withUnread(unread));
            shell.kill();
            helper.assertTrue(shell.role() == HostRole.WRECK, "the shell is a " + shell.role());
            helper.assertTrue(gone(shell) == 3, gone(shell) + " of the 3 gone mod's things are in the wreck's loot");
            helper.assertTrue(shell.getData(ModAttachments.BODY).unread().equals(BodyData.Unread.NONE),
                    "the wreck's look still keeps them too, so they would be two when the mod is back");
            // A known item with a gone mod's component stays too, whole: read leniently, it would be handed over stripped of it.
            ListTag loot = shell.items();
            CompoundTag stick = new CompoundTag();
            stick.putString("id", "minecraft:stick");
            stick.putInt("count", 1);
            CompoundTag components = new CompoundTag();
            components.putInt("gone_mod:affix", 1);
            stick.put("components", components);
            loot.add(stick);
            shell.setItems(loot);
            var said = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            shell.interact(player, InteractionHand.MAIN_HAND);
            helper.assertFalse(shell.isRemoved(), "the wreck went with the gone mod's things in it");
            // There was room for everything, so the line does not say the four would not fit: no emptied slot would free them.
            String line = lastLine(said);
            helper.assertTrue(line.endsWith("; left, as their mod isn't loaded: 4") && !line.contains("fit"), "salvage with room to spare said: " + line);
            helper.assertTrue(gone(shell) == 3 && shell.items().size() == 4 && player.getInventory().countItem(net.minecraft.world.item.Items.STICK) == 0,
                    "salvage left " + shell.items());
            // With no room for two more stacks either, it counts the two kinds apart.
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                player.getInventory().setItem(slot, new ItemStack(net.minecraft.world.item.Items.STONE_SWORD));
            }
            ListTag more = shell.items();
            for (int i = 0; i < 2; i++) {
                more.add(new ItemStack(net.minecraft.world.item.Items.STONE_PICKAXE).save(player.registryAccess()));
            }
            shell.setItems(more);
            shell.interact(player, InteractionHand.MAIN_HAND);
            line = lastLine(said);
            TestPlayers.stopRecording(player);
            helper.assertTrue(line.equals("Salvaged 0 stacks; 2 more will not fit; left, as their mod isn't loaded: 4"), "salvage with no room said: " + line);
            finish(helper, player, shell);
        });
    }

    /** The last action-bar line in {@code said}, in English. */
    private static String lastLine(List<? extends net.minecraft.network.protocol.Packet<?>> said) {
        String last = "";
        for (var packet : said) {
            if (packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket line && line.overlay()) {
                last = line.content().getString();
            }
        }
        return last;
    }

    private static CompoundTag goneItem() {
        CompoundTag item = new CompoundTag();
        item.putString("id", "gone_mod:part");
        item.putInt("count", 1);
        return item;
    }

    private static long gone(BodyHost wreck) {
        ListTag items = wreck.items();
        return java.util.stream.IntStream.range(0, items.size()).filter(i -> items.getCompound(i).getString("id").equals("gone_mod:part")).count();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aWreckCannotBeBrokenByAccident(GameTestHelper helper) {
        beside(helper, new BlockPos(566_000, 80, 0), (player, shell) -> {
            ServerLevel level = player.serverLevel();
            shell.kill();
            // After the moment a hit leaves anything immune to the next.
            helper.runAfterDelay(25, () -> {
                helper.assertFalse(shell.hurt(level.damageSources().generic(), 1_000f), "a wreck took damage");
                helper.assertFalse(shell.hurt(level.damageSources().drown(), 1_000f), "a wreck drowned");
                helper.assertTrue(shell.role() == HostRole.WRECK && !shell.isDeadOrDying(), "the wreck did not last");
                finish(helper, player, shell);
            });
        });
    }

    /** The player is in the shell when it dies, so vanilla's death would drop everything and take a Backup Core's charge. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void dyingInAShellWakesYouAtHomeAndLeavesAWreck(GameTestHelper helper) {
        beside(helper, new BlockPos(81_900, 80, 0), (player, shell) -> {
            ItemCensus carried = ItemCensus.of(BodySnapshot.of(shell), player.registryAccess());
            ItemCensus home = ItemCensus.of(player);
            UUID id = shell.getUUID();
            ServerLevel level = player.serverLevel();
            BackupCoreList cores = player.getData(ModAttachments.BACKUP_CORES);
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            player.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            helper.assertTrue(player.isAlive(), "the player died in the shell");
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertFalse(Links.state(player).linked(), "still in the shell"))
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(level.getEntity(id) instanceof BodyHost wreck && wreck.role() == HostRole.WRECK, "no wreck where the shell was");
                        BodyHost wreck = (BodyHost) level.getEntity(id);
                        helper.assertTrue(ItemCensus.of(player).since(home).isEmpty(), "the main body changed: " + ItemCensus.of(player).since(home));
                        helper.assertTrue(ItemCensus.nearby(player, 16.0).total() == 0, "items fell");
                        helper.assertTrue(player.getData(ModAttachments.DEATH_MARKER).pos().isEmpty(), "a death marker was set");
                        helper.assertTrue(player.getData(ModAttachments.BACKUP_CORES).equals(cores), "the Backup Cores changed");
                        helper.assertTrue(player.getHealth() > 1f, "the main body came home at the shell's health");
                        ItemCensus before = ItemCensus.of(player);
                        wreck.interact(player, InteractionHand.MAIN_HAND);
                        helper.assertTrue(ItemCensus.of(player).since(before).equals(carried.counts()),
                                "salvaged " + ItemCensus.of(player).since(before) + ", the shell held " + carried.counts());
                        finish(helper, player, wreck);
                    });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLivingShellIgnoresARightClick(GameTestHelper helper) {
        beside(helper, new BlockPos(81_700, 80, 0), (player, shell) -> {
            int before = shell.items().size();
            shell.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(shell.items().size() == before && !shell.isRemoved(), "a right-click took a working shell apart");
            finish(helper, player, shell);
        });
    }
}
