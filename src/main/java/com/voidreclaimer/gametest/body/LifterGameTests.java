package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.body.lifter.LiftCheck;
import com.voidreclaimer.body.lifter.LifterLoad;
import com.voidreclaimer.body.lifter.Lifters;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.Climbs;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkDataEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Lifter: what it lifts comes back as it was, and a chest of diamonds is in one place after everything a body can go through. The crash
 * between its writes is in {@link LifterRestartGameTests}, the vessel in {@code ships/LifterShipGameTests}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LifterGameTests {
    private LifterGameTests() {}

    private static BlockPos spot(int number) {
        return new BlockPos(1_740_008 + 240 * number, 80, 8);
    }

    /** A sneaking click lifts a chest with all it holds, its name and its facing; a click sets it down the same. In between: half the push, no tools. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aChestIsLiftedWholeAndSetDownTheSame(GameTestHelper helper) {
        LifterRig.at(helper, spot(0), rig -> {
            CompoundTag name = rig.saved(rig.home);
            name.putString("CustomName", "\"Spares\"");
            rig.level.getBlockEntity(rig.home).loadWithComponents(name, rig.level.registryAccess());
            CompoundTag before = rig.saved(rig.home);
            BlockState state = rig.level.getBlockState(rig.home);
            TestPlayers.installModule(rig.player, com.voidreclaimer.api.body.ModuleKind.TOOL, 0, new ItemStack(ModItems.MECHANICAL_DRILL.get()));
            FlightStats free = Bodies.stats(rig.player).flight();
            helper.assertTrue(Modules.activeType(rig.player) != null, "the Diver has no tool to lose");
            rig.lift();
            FlightStats laden = Bodies.stats(rig.player).flight();
            helper.assertTrue(rig.carried() == LifterRig.DIAMONDS && rig.loose() == 0, "the pack holds " + rig.carried() + " diamonds, and " + rig.loose() + " items lie about");
            helper.assertTrue(Math.abs(laden.thrust() - free.thrust() * 0.5) < 1.0E-6 && laden.brakeForce() == free.brakeForce() && laden.maxSpeed() == free.maxSpeed()
                    && laden.mass() == free.mass(), "carrying, it handles as " + laden + ", before as " + free);
            helper.assertTrue(Modules.activeType(rig.player) == null, "its tool works while it carries");
            rig.click(rig.home.east(3), false);
            BlockPos down = rig.home.east(3).south();
            BlockPos beside = List.of(down, rig.home.east(2), rig.home.east(3).above()).stream().filter(pos -> rig.stored(pos) > 0).findFirst().orElse(null);
            helper.assertTrue(beside != null && rig.load() == null, "it was not set down on the stone; the pack has " + rig.load());
            helper.assertTrue(rig.saved(beside).equals(before) && rig.level.getBlockState(beside) == state, "it came back as " + rig.level.getBlockState(beside) + " "
                    + rig.saved(beside) + ", and was " + state + " " + before);
            helper.assertTrue(rig.loose() == 0 && Bodies.stats(rig.player).flight().equals(free) && Modules.activeType(rig.player) != null, "the body is not as before");
            rig.done();
        });
    }

    /** With nothing aimed at, a click sets the block down in the free air ahead. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aChestIsSetDownInTheAirAhead(GameTestHelper helper) {
        LifterRig.at(helper, spot(1), rig -> {
            rig.lift();
            rig.click(rig.home.above(12), false);
            List<BlockPos> chests = new ArrayList<>();
            int standing = rig.standing(8, chests);
            helper.assertTrue(standing == LifterRig.DIAMONDS && chests.size() == 1 && rig.load() == null, standing + " diamonds stand in " + chests);
            rig.done();
        });
    }

    /** Every block of the list comes back as it was: the same state, and all it saved. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void everyListedBlockComesBackTheSame(GameTestHelper helper) {
        LifterRig.at(helper, spot(2), rig -> {
            List<String> wrong = new ArrayList<>();
            int tried = 0;
            for (Holder<Block> holder : BuiltInRegistries.BLOCK.getTagOrEmpty(ModBlocks.LIFTER_CAN_CARRY)) {
                BlockState state = holder.value().defaultBlockState();
                if (state.is(ModBlocks.LIFTER_NEVER_CARRIES)) {
                    continue;
                }
                rig.level.removeBlockEntity(rig.home);
                rig.level.setBlock(rig.home, Blocks.AIR.defaultBlockState(), 2);
                rig.level.setBlock(rig.home, state, 3);
                fill(rig, rig.home);
                CompoundTag before = rig.saved(rig.home);
                LiftCheck lifted = Lifters.lift(rig.player, rig.home);
                boolean gone = rig.level.getBlockState(rig.home).isAir() && rig.load() != null;
                rig.click(rig.home.east(3), false);
                BlockPos down = BlockPos.betweenClosedStream(rig.home.offset(1, -1, -1), rig.home.offset(4, 1, 1)).map(BlockPos::immutable)
                        .filter(pos -> rig.level.getBlockState(pos).is(holder)).findFirst().orElse(null);
                CompoundTag after = down == null ? null : rig.saved(down);
                if (!gone || down == null || rig.level.getBlockState(down) != state || !before.equals(after)) {
                    wrong.add(holder.getRegisteredName() + " (" + lifted + "): " + before + " came back as " + after);
                }
                if (down != null) {
                    rig.level.removeBlockEntity(down);
                    rig.level.setBlock(down, Blocks.AIR.defaultBlockState(), 3);
                }
                rig.wear();
                tried++;
            }
            helper.assertTrue(wrong.isEmpty() && tried >= 12 && rig.loose() == 0, "of " + tried + " blocks, " + wrong.size() + " are not the same: " + wrong);
            rig.done();
        });
    }

    /** Puts as many diamonds in each slot of the block at {@code pos} as the slot's number says, where it takes any; a Fabricator has a job half made and energy too. */
    private static void fill(LifterRig rig, BlockPos pos) {
        if (rig.level.getBlockEntity(pos) instanceof com.voidreclaimer.fabricator.FabricatorBlockEntity fabricator) {
            CompoundTag busy = rig.saved(pos);
            busy.putInt("energy", 400);
            busy.put("jobs", tag("{jobs:[{recipe:\"minecraft:stick\",results:[{id:\"minecraft:stick\",count:4}],paid:[{id:\"minecraft:oak_planks\",count:2}],progress:5,total:200}]}").get("jobs"));
            fabricator.loadWithComponents(busy, rig.level.registryAccess());
            rig.helper.assertTrue(fabricator.jobs().size() == 1 && rig.saved(pos).getInt("energy") == 400, "the Fabricator took no job or energy: " + rig.saved(pos));
        }
        var slots = rig.level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, pos, null);
        for (int slot = 0; slots != null && slot < slots.getSlots(); slot++) {
            slots.insertItem(slot, new ItemStack(Items.DIAMOND, 1 + slot % 64), false);
        }
    }

    private static CompoundTag tag(String text) {
        try {
            return net.minecraft.nbt.TagParser.parseTag(text);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalArgumentException(text, e);
        }
    }

    /**
     * A vault that would join another is not set down beside it, by hand or by a death, nor is one lifted that another counts as its own:
     * the two share out what they hold, and a move writes only one of them.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aVaultNeverJoinsAnotherOnTheMove(GameTestHelper helper) {
        LifterRig.at(helper, spot(14), rig -> {
            BlockState vault = BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("create:item_vault")).defaultBlockState();
            BlockPos other = rig.home.east(3);
            rig.level.removeBlockEntity(rig.home);
            rig.level.setBlock(rig.home, vault, 3);
            fill(rig, rig.home);
            rig.level.setBlock(other, vault, 3);
            LiftCheck lifted = Lifters.lift(rig.player, rig.home);
            LifterLoad load = rig.load();
            helper.assertTrue(lifted == LiftCheck.OK && load != null, "lifting a vault alone said " + lifted);
            rig.click(other, false);
            helper.assertTrue(load.equals(rig.load()), "it was set down against the other vault");
            Lifters.putDownAtDeath(rig.player);
            BlockPos down = BlockPos.betweenClosedStream(rig.home.offset(-8, -8, -8), rig.home.offset(8, 8, 10)).map(BlockPos::immutable)
                    .filter(pos -> !pos.equals(other) && rig.level.getBlockState(pos).is(vault.getBlock())).findFirst().orElse(null);
            helper.assertTrue(rig.load() == null && down != null && down.distManhattan(other) > 1, "at a death it was set down at " + down + ", the other vault is at " + other);
            // The other side: a third one over it, which Create does not join by itself, counts it as its head; alone it would be lifted.
            rig.wear();
            BlockPos third = down.above();
            rig.level.setBlock(third, vault, 3);
            ((com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer) rig.level.getBlockEntity(third)).setController(down);
            LiftCheck shared = Lifters.lift(rig.player, down);
            for (BlockPos pos : List.of(third, down, other)) {
                rig.level.removeBlockEntity(pos);
                rig.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
            helper.assertTrue(shared == LiftCheck.JOINED && rig.load() == null, "lifting a vault another counts as its own said " + shared);
            rig.done();
        });
    }

    private static void refused(LifterRig rig, LiftCheck why, String what) {
        BlockState before = rig.level.getBlockState(rig.home);
        CompoundTag saved = rig.saved(rig.home);
        LiftCheck said = Lifters.lift(rig.player, rig.home);
        rig.helper.assertTrue(said == why && rig.load() == null && rig.level.getBlockState(rig.home) == before && rig.saved(rig.home).equals(saved),
                what + ": it says " + said + ", and the world has " + rig.level.getBlockState(rig.home));
    }

    /** What it refuses stays exactly as it was: someone else's, a locked chest and one whose other half is or may not be changed, what must stay in its place, and what is not listed. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void whatItRefusesStaysAsItWas(GameTestHelper helper) {
        LifterRig.at(helper, spot(3), rig -> {
            CompoundTag locked = rig.saved(rig.home);
            locked.putString("Lock", "key");
            rig.level.getBlockEntity(rig.home).loadWithComponents(locked, rig.level.registryAccess());
            refused(rig, LiftCheck.LOCKED, "a locked chest");
            rig.build();
            BlockPos other = rig.pair();
            CompoundTag shut = rig.saved(other);
            shut.putString("Lock", "key");
            rig.level.getBlockEntity(other).loadWithComponents(shut, rig.level.registryAccess());
            refused(rig, LiftCheck.LOCKED, "half a double chest whose other half is locked");
            rig.build();
            rig.pair();
            // The world's border runs between the two halves, and the other is not the player's to change.
            var border = rig.level.getWorldBorder();
            double x = border.getCenterX();
            double z = border.getCenterZ();
            double wide = border.getSize();
            border.setCenter(rig.home.getX(), rig.home.getZ() + 100);
            border.setSize(200);
            try {
                refused(rig, LiftCheck.NOT_ALLOWED, "half a double chest whose other half may not be changed");
            } finally {
                border.setCenter(x, z);
                border.setSize(wide);
            }
            rig.build();
            rig.level.removeBlockEntity(rig.home);
            rig.level.setBlock(rig.home, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            CompoundTag owned = rig.saved(rig.home);
            owned.putUUID("owner", new UUID(4, 2));
            rig.level.getBlockEntity(rig.home).loadWithComponents(owned, rig.level.registryAccess());
            helper.assertTrue(((com.voidreclaimer.api.control.OwnedBlock) rig.level.getBlockEntity(rig.home)).owner().isPresent(), "the Fabricator took no owner: " + owned);
            refused(rig, LiftCheck.OWNED, "another player's Fabricator");
            rig.level.removeBlockEntity(rig.home);
            rig.level.setBlock(rig.home, Blocks.DROPPER.defaultBlockState(), 3);
            refused(rig, LiftCheck.NEVER_MOVED, "a block of both tags");
            rig.level.removeBlockEntity(rig.home);
            rig.level.setBlock(rig.home, ModBlocks.HELM.get().defaultBlockState(), 2);
            refused(rig, LiftCheck.NEVER_MOVED, "a Helm");
            rig.level.removeBlockEntity(rig.home);
            rig.level.setBlock(rig.home, Blocks.HOPPER.defaultBlockState(), 3);
            refused(rig, LiftCheck.NOT_CARRIED, "a hopper, in no list");
            rig.level.removeBlockEntity(rig.home);
            rig.level.setBlock(rig.home, Blocks.STONE.defaultBlockState(), 3);
            refused(rig, LiftCheck.NOT_CARRIED, "stone");
            rig.done();
        });
    }

    /**
     * Either half of a double chest comes off with what it held, and the other stays, a single chest with what it held. Who had both open is out.
     * Set down beside it again, they stay two.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void halfADoubleChestComesOff(GameTestHelper helper) {
        LifterRig.at(helper, spot(15), rig -> {
            BlockPos other = rig.pair();
            ServerPlayer guest = TestPlayers.survivalInDeepSpace(helper, rig.home.getX() + 0.5, rig.home.getY(), rig.home.getZ() - 2.5);
            guest.getInventory().clearContent();
            guest.openMenu(rig.level.getBlockState(rig.home).getMenuProvider(rig.level, rig.home));
            int slots = guest.containerMenu.slots.size();
            guest.containerMenu.clicked(5, 0, net.minecraft.world.inventory.ClickType.PICKUP, guest);
            int cursor = guest.containerMenu.getCarried().getCount();
            guest.containerMenu.clicked(5, 0, net.minecraft.world.inventory.ClickType.PICKUP, guest);
            CompoundTag saved = rig.saved(rig.home);
            // Out before it is written, not only once the block is gone: what each of the two has is settled by then.
            List<Boolean> openAsWritten = new ArrayList<>();
            Consumer<ChunkDataEvent.Save> written = event -> {
                if (event.getLevel() == rig.level && event.getChunk().getPos().equals(new ChunkPos(rig.home))) {
                    openAsWritten.add(guest.containerMenu != guest.inventoryMenu);
                }
            };
            NeoForge.EVENT_BUS.addListener(ChunkDataEvent.Save.class, written);
            try {
                rig.lift();
            } finally {
                NeoForge.EVENT_BUS.unregister(written);
            }
            boolean closed = guest.containerMenu == guest.inventoryMenu;
            TestPlayers.remove(guest);
            helper.assertTrue(!openAsWritten.isEmpty() && !openAsWritten.contains(true), "the double chest's screen as the chunk was written, open or not: " + openAsWritten);
            helper.assertTrue(slots == 54 + 36 && cursor == LifterRig.EMERALDS && closed, "the double chest's screen: " + slots + " slots, " + cursor + " on the cursor, closed " + closed);
            helper.assertTrue(rig.carried() == LifterRig.DIAMONDS && rig.leftSingle(other) && rig.loose() == 0, "the pack has " + rig.carried() + ", the other half is "
                    + rig.level.getBlockState(other) + " with " + rig.saved(other) + ", loose " + rig.loose());
            rig.click(other, false);
            BlockState back = rig.level.getBlockState(rig.home);
            helper.assertTrue(rig.load() == null && back.is(Blocks.CHEST) && back.getValue(ChestBlock.TYPE) == ChestType.SINGLE && back.getValue(ChestBlock.FACING) == Direction.WEST
                    && rig.saved(rig.home).equals(saved) && rig.leftSingle(other) && rig.whole().getContainerSize() == 27, "set down beside the other: " + back + ", " + rig.saved(rig.home));
            rig.build();
            rig.pair();
            // From the other side: from where the player stood, the left half is in the way.
            rig.player.setPos(other.getX() + 0.5, other.getY(), other.getZ() - 2.5);
            rig.click(other, true);
            helper.assertTrue(rig.load() != null && rig.level.getBlockState(other).isAir() && rig.stored(rig.home) == LifterRig.DIAMONDS
                    && rig.whole().getContainerSize() == 27 && rig.loose() == 0, "the right half: the pack has " + rig.load() + ", the left is " + rig.level.getBlockState(rig.home));
            rig.done();
        });
    }

    /** An addon hears of each move with the pack as it is then, and can refuse one. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anAddonHearsOfAMoveAndCanRefuseIt(GameTestHelper helper) {
        LifterRig.at(helper, spot(4), rig -> {
            rig.player.addTag(TestEventListeners.REFUSE_LIFT);
            rig.click(rig.home, true);
            helper.assertTrue(rig.load() == null && rig.stored(rig.home) == LifterRig.DIAMONDS, "a refused lift moved it");
            rig.player.removeTag(TestEventListeners.REFUSE_LIFT);
            rig.lift();
            rig.player.addTag(TestEventListeners.REFUSE_SET_DOWN);
            rig.click(rig.home.east(3), false);
            helper.assertTrue(rig.carried() == LifterRig.DIAMONDS && rig.standing(8, new ArrayList<>()) == 0, "a refused set-down moved it");
            rig.player.removeTag(TestEventListeners.REFUSE_SET_DOWN);
            rig.click(rig.home.east(3), false);
            List<String> heard = TestEventListeners.LIFTER_EVENTS.remove(rig.player.getUUID());
            helper.assertTrue(List.of("lift chest free", "lift chest free", "lifted chest held", "set_down chest held", "set_down chest held", "placed chest free").equals(heard),
                    "heard " + heard);
            rig.done();
        });
    }

    /** The screen a player has open on the chest closes as it is lifted, and what is on their cursor stays theirs. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anOpenChestClosesAsItIsLifted(GameTestHelper helper) {
        LifterRig.at(helper, spot(5), rig -> {
            ServerPlayer other = TestPlayers.survivalInDeepSpace(helper, rig.home.getX() + 0.5, rig.home.getY(), rig.home.getZ() - 2.5);
            other.getInventory().clearContent();
            other.openMenu((MenuProvider) rig.level.getBlockEntity(rig.home));
            other.containerMenu.clicked(26, 0, net.minecraft.world.inventory.ClickType.PICKUP, other);
            int cursor = other.containerMenu.getCarried().getCount();
            rig.lift();
            boolean closed = other.containerMenu == other.inventoryMenu;
            int has = other.getInventory().countItem(Items.DIAMOND);
            TestPlayers.remove(other);
            helper.assertTrue(cursor == LifterRig.DIAMONDS - 64 && closed && has == cursor && rig.carried() == 64, "the cursor had " + cursor + ", closed " + closed + ", now the other has "
                    + has + " and the pack " + rig.carried());
            rig.done();
        });
    }

    // ---- the body -----------------------------------------------------------------------------------------

    /** The death of a body that carries a chest: it stands near, whole, and the wreck's pack is empty. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDeathSetsTheChestDown(GameTestHelper helper) {
        LifterRig.at(helper, spot(6), rig -> {
            rig.lift();
            BodyHost wreck = die(rig);
            LifterLoad left = Lifters.load(Bodies.data(wreck).section(LifterRig.BACK));
            boolean pack = Bodies.data(wreck).section(LifterRig.BACK).is(ModItems.LIFTER_PACK.get());
            List<BlockPos> chests = new ArrayList<>();
            int standing = rig.standing(12, chests);
            wreck.discard();
            helper.assertTrue(standing == LifterRig.DIAMONDS && chests.size() == 1 && pack && left == null && !Lifters.carrying(rig.player) && rig.loose() == 0,
                    standing + " diamonds stand in " + chests + "; the wreck's pack " + pack + " holds " + left);
            helper.assertTrue(chests.getFirst().distToCenterSqr(rig.home.getX() + 0.5, rig.home.getY() + 1.0, rig.home.getZ() + 3.5) < 9.0, "it was set down at " + chests);
            rig.done();
        });
    }

    /** With no free cell round it, the chest stays in the pack inside the wreck. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDeathWithNoRoomLeavesTheChestInTheWreck(GameTestHelper helper) {
        LifterRig.at(helper, spot(7), rig -> {
            rig.lift();
            BlockPos.betweenClosed(rig.home.offset(-8, -8, -5), rig.home.offset(8, 9, 12)).forEach(pos -> rig.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2));
            BodyHost wreck = die(rig);
            int held = LifterRig.diamonds(Lifters.load(Bodies.data(wreck).section(LifterRig.BACK)));
            int standing = rig.standing(12, new ArrayList<>());
            wreck.discard();
            BlockPos.betweenClosed(rig.home.offset(-8, -8, -5), rig.home.offset(8, 9, 12)).forEach(pos -> rig.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2));
            helper.assertTrue(held == LifterRig.DIAMONDS && standing == 0 && rig.loose() == 0, "the wreck holds " + held + ", " + standing + " stand");
            rig.done();
        });
    }

    private static BodyHost die(LifterRig rig) {
        TestPlayers.endSpawnProtection(rig.player);
        rig.player.hurt(rig.level.damageSources().generic(), Float.MAX_VALUE);
        UUID id = TestEventListeners.WRECKS.remove(rig.player.getUUID());
        rig.helper.assertTrue(id != null && rig.level.getEntity(id) instanceof BodyHost, "no wreck");
        return (BodyHost) rig.level.getEntity(id);
    }

    /** A body climbed out of keeps the chest in its pack, and gives it back whole when it is climbed into again. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBodyClimbedOutOfKeepsTheChest(GameTestHelper helper) {
        LifterRig.at(helper, spot(8), rig -> {
            rig.lift();
            BodyHost drone = BodyHost.spawn(rig.level, rig.player.position().add(1.5, 0, 0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), rig.player.getUUID());
            drone.setOldPosAndRot();
            var climbed = Climbs.climb(rig.player, drone);
            BodyHost left = rig.level.getEntitiesOfClass(BodyHost.class, rig.player.getBoundingBox().inflate(8), host -> !host.isRemoved()
                    && Bodies.data(host).section(LifterRig.BACK).is(ModItems.LIFTER_PACK.get())).stream().findFirst().orElse(null);
            int kept = left == null ? -1 : LifterRig.diamonds(Lifters.load(Bodies.data(left).section(LifterRig.BACK)));
            boolean carrying = Lifters.carrying(rig.player);
            if (left != null) {
                left.setOldPosAndRot();
            }
            var back = left == null ? null : Climbs.climb(rig.player, left);
            int again = rig.carried();
            rig.level.getEntitiesOfClass(BodyHost.class, rig.player.getBoundingBox().inflate(16)).forEach(BodyHost::discard);
            helper.assertTrue(kept == LifterRig.DIAMONDS && !carrying && again == LifterRig.DIAMONDS && rig.standing(8, new ArrayList<>()) == 0,
                    "climbed " + climbed + ": the body left holds " + kept + ", the player carries " + carrying + "; back " + back + " with " + again);
            rig.done();
        });
    }

    /** The pack stays on while it carries: it is neither taken off nor swapped. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPackThatCarriesStaysOn(GameTestHelper helper) {
        LifterRig.at(helper, spot(9), rig -> {
            rig.lift();
            rig.player.getInventory().items.set(4, new ItemStack(ModItems.RUNNER_PACK.get()));
            BodyRules.Check off = Bodies.removeSection(rig.player, LifterRig.BACK);
            BodyRules.Check swapped = Bodies.installSection(rig.player, LifterRig.BACK, 4);
            helper.assertTrue(off == BodyRules.Check.CARRYING && swapped == BodyRules.Check.CARRYING && rig.carried() == LifterRig.DIAMONDS, "off " + off + ", swapped " + swapped);
            rig.click(rig.home.east(3), false);
            helper.assertTrue(Bodies.removeSection(rig.player, LifterRig.BACK) == BodyRules.Check.OK, "an empty one does not come off");
            rig.done();
        });
    }

    /** A pack that came off a wreck with its chest: no fire ends it, and it sets the chest down where it is used. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPackInTheHandSetsItsChestDown(GameTestHelper helper) {
        LifterRig.at(helper, spot(10), rig -> {
            rig.lift();
            ItemStack pack = Bodies.data(rig.player).section(LifterRig.BACK);
            Bodies.store(rig.player, Bodies.preset(BuiltinBodies.DIVER));
            rig.player.getInventory().items.set(0, pack);
            rig.player.getInventory().selected = 0;
            helper.assertTrue(!pack.canBeHurtBy(rig.level.damageSources().lava()) && new ItemStack(ModItems.LIFTER_PACK.get()).canBeHurtBy(rig.level.damageSources().lava()),
                    "lava ends a pack that holds a chest, or none at all");
            BlockPos stone = rig.home.east(3);
            pack.useOn(new UseOnContext(rig.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(stone), Direction.UP, stone, false)));
            helper.assertTrue(rig.stored(stone.above()) == LifterRig.DIAMONDS && Lifters.load(rig.player.getInventory().items.get(0)) == null, "it was not set down: "
                    + rig.level.getBlockState(stone.above()));
            rig.done();
        });
    }

    /**
     * A creative client moves a pack from slot to slot by saying what each slot has, from a copy that was never sent the chest's contents. The
     * chest keeps them: moved in two steps, said again where it is, swapped so that the new slot is said first, and thrown out.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPackMovedInTheCreativeInventoryKeepsItsChest(GameTestHelper helper) {
        LifterRig.at(helper, spot(16), rig -> {
            rig.lift();
            ItemStack pack = Bodies.data(rig.player).section(LifterRig.BACK);
            Bodies.store(rig.player, Bodies.preset(BuiltinBodies.DIVER));
            rig.player.setGameMode(GameType.CREATIVE);
            rig.player.inventoryMenu.getSlot(36).set(pack);
            ItemStack seen = sent(rig.player, pack);
            helper.assertTrue(LifterRig.diamonds(Lifters.load(seen)) == 0, "a client is sent what the chest holds");
            say(rig.player, 36, ItemStack.EMPTY);
            say(rig.player, 37, seen);
            helper.assertTrue(inSlot(rig, 36) == 0 && inSlot(rig, 37) == LifterRig.DIAMONDS, "moved in two steps it has " + inSlot(rig, 37));
            say(rig.player, 37, seen);
            helper.assertTrue(inSlot(rig, 37) == LifterRig.DIAMONDS, "said again it has " + inSlot(rig, 37));
            say(rig.player, 38, seen);
            say(rig.player, 37, new ItemStack(Items.STONE));
            helper.assertTrue(inSlot(rig, 38) == LifterRig.DIAMONDS, "swapped it has " + inSlot(rig, 38));
            say(rig.player, 38, ItemStack.EMPTY);
            say(rig.player, -1, seen);
            int thrown = rig.level.getEntitiesOfClass(ItemEntity.class, new AABB(rig.home).inflate(24)).stream()
                    .mapToInt(item -> LifterRig.diamonds(Lifters.load(item.getItem()))).sum();
            helper.assertTrue(thrown == LifterRig.DIAMONDS, "thrown out it has " + thrown);
            rig.done();
        });
    }

    private static int inSlot(LifterRig rig, int slot) {
        return LifterRig.diamonds(Lifters.load(rig.player.inventoryMenu.getSlot(slot).getItem()));
    }

    /** {@code stack} as a client has it: written for the network and read back. */
    private static ItemStack sent(ServerPlayer player, ItemStack stack) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.registryAccess());
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, stack);
        return ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
    }

    private static void say(ServerPlayer player, int slot, ItemStack stack) {
        player.connection.handleSetCreativeModeSlot(new ServerboundSetCreativeModeSlotPacket(slot, stack.copy()));
    }

    // ---- what a crash leaves ------------------------------------------------------------------------------

    /**
     * A load that names the cell its block may stand in, as a crash between two writes leaves it, is settled as the player comes back: a block
     * with its id stands there, so the load is dropped; none does, so it is kept. A chest that only looks the same is not it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMoveCutInTwoIsSettledAtLogin(GameTestHelper helper) {
        LifterRig.at(helper, spot(11), rig -> {
            rig.lift();
            LifterLoad load = rig.load();
            rig.click(rig.home.east(3), false);
            BlockPos down = BlockPos.betweenClosedStream(rig.home.offset(1, -1, -1), rig.home.offset(4, 1, 1)).map(BlockPos::immutable).filter(pos -> rig.stored(pos) > 0).findFirst().orElseThrow();
            // The player's file still says it is carried, and names the cell where it stands by now.
            int[] standsThere = settled(rig, load, down);
            helper.assertTrue(standsThere[0] == 0 && standsThere[1] == LifterRig.DIAMONDS, "the block stands, and the pack kept " + standsThere[0] + ", the chest " + standsThere[1]);
            // The same, but another chest stands there.
            LifterRig next = LifterRig.of(helper, TestPlayers.survivalInDeepSpace(helper, rig.home.getX() + 0.5, rig.home.getY(), rig.home.getZ() + 3.5), rig.home).build();
            next.lift();
            LifterLoad kept = next.load();
            next.level.setBlock(down, Blocks.CHEST.defaultBlockState(), 3);
            int[] another = settled(next, kept, down);
            helper.assertTrue(another[0] == LifterRig.DIAMONDS && another[1] == 0, "another chest stands, and the pack kept " + another[0]);
            next.level.removeBlockEntity(down);
            rig.helper.succeed();
        });
    }

    /** Logs the rig's player out with {@code load} in the pack and {@code at} as its cell, and in again: what the pack holds then, and the cell. */
    private static int[] settled(LifterRig rig, LifterLoad load, BlockPos at) {
        CompoundTag saved = load.saved().copy();
        saved.put("at", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, GlobalPos.of(rig.level.dimension(), at)).getOrThrow());
        ItemStack pack = new ItemStack(ModItems.LIFTER_PACK.get());
        pack.set(ModDataComponents.LIFTER_LOAD.get(), new LifterLoad(saved));
        Bodies.store(rig.player, Bodies.data(rig.player).withSection(LifterRig.BACK, pack));
        ServerPlayer back = TestPlayers.rejoin(rig.helper, rig.player);
        LifterLoad now = Lifters.load(Bodies.data(back).section(LifterRig.BACK));
        rig.helper.assertTrue(now == null || !now.saved().contains("at"), "still in doubt: " + now);
        TestPlayers.remove(back);
        return new int[] {LifterRig.diamonds(now), rig.stored(at)};
    }

    /**
     * {@code debug lifter} names what is carried and, for a move cut in two, the cell and whether the very block stands there. It is asked
     * before the player ticks, so the move is still in doubt, and leaves it so.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theLifterReadoutTellsWhatIsCarriedAndWhatStandsThere(GameTestHelper helper) {
        LifterRig.at(helper, spot(15), rig -> {
            says(rig, "socket pack: carries nothing");
            rig.lift();
            LifterLoad load = rig.load();
            says(rig, "socket pack: carries Chest", "facing=west", "in it: 2,", "no move is in doubt");
            rig.click(rig.home.east(3), false);
            BlockPos down = BlockPos.betweenClosedStream(rig.home.offset(1, -1, -1), rig.home.offset(4, 1, 1)).map(BlockPos::immutable).filter(pos -> rig.stored(pos) > 0).findFirst().orElseThrow();
            inDoubt(rig, load, down);
            says(rig, "may stand at " + down.toShortString() + " in void_reclaimer:deep_space", "there now: Chest, the very block");
            inDoubt(rig, load, rig.home.east(3));
            says(rig, "there now: Stone, not this block");
            BlockPos far = rig.home.east(3000);
            inDoubt(rig, load, far);
            says(rig, "its chunk is not loaded");
            helper.assertTrue(!rig.level.isLoaded(far), "the readout loaded a chunk");
            // One in the inventory is told of too, and a body with none says so.
            ItemStack pack = Bodies.data(rig.player).section(LifterRig.BACK).copy();
            Bodies.store(rig.player, Bodies.preset(BuiltinBodies.DIVER));
            says(rig, "No Lifter on the body or in the inventory");
            rig.player.getInventory().setItem(5, pack);
            says(rig, "In inventory slot 5: carries Chest");
            rig.player.getInventory().clearContent();
            rig.done();
        });
    }

    /** Puts {@code load} back in the pack with {@code at} as the cell its block may stand in, as a crash leaves it. */
    private static void inDoubt(LifterRig rig, LifterLoad load, BlockPos at) {
        CompoundTag saved = load.saved().copy();
        saved.put("at", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, GlobalPos.of(rig.level.dimension(), at)).getOrThrow());
        ItemStack pack = new ItemStack(ModItems.LIFTER_PACK.get());
        pack.set(ModDataComponents.LIFTER_LOAD.get(), new LifterLoad(saved));
        Bodies.store(rig.player, Bodies.data(rig.player).withSection(LifterRig.BACK, pack));
    }

    /** Runs the command as the player: it says every one of {@code parts}, and changes neither the body nor the inventory. */
    private static void says(LifterRig rig, String... parts) {
        LifterLoad before = rig.load();
        String said = String.join("\n", TestCommands.run(rig.player.createCommandSourceStack().withPermission(2), "void_reclaimer debug lifter"));
        for (String part : parts) {
            rig.helper.assertTrue(said.contains(part), "'" + part + "' is not in: " + said);
        }
        rig.helper.assertTrue(java.util.Objects.equals(before, rig.load()), "the readout changed the pack: " + before + " to " + rig.load());
    }

    /** A log-out and a log-in with a chest on the back change nothing. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLogOutKeepsTheChest(GameTestHelper helper) {
        LifterRig.at(helper, spot(12), rig -> {
            rig.lift();
            LifterLoad before = rig.load();
            ServerPlayer back = TestPlayers.rejoin(helper, rig.player);
            LifterLoad after = Lifters.load(Bodies.data(back).section(LifterRig.BACK));
            TestPlayers.remove(back);
            helper.assertTrue(before.equals(after) && rig.standing(8, new ArrayList<>()) == 0, "it held " + before + " and now " + after);
            helper.succeed();
        });
    }

    /** A block this world can't read stays in the pack as it was saved: its block gone, a stack in it from a mod that is gone, or no data at all. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBlockThatCantBeReadStaysInThePack(GameTestHelper helper) {
        LifterRig.at(helper, spot(13), rig -> {
            rig.lift();
            CompoundTag good = rig.load().saved();
            CompoundTag noBlock = good.copy();
            noBlock.getCompound("state").putString("Name", "gone:crate");
            CompoundTag noItem = good.copy();
            noItem.getCompound("block").getList("Items", Tag.TAG_COMPOUND).getCompound(0).putString("id", "gone:gem");
            CompoundTag noData = good.copy();
            noData.remove("block");
            for (CompoundTag saved : List.of(noBlock, noItem, noData)) {
                ItemStack pack = new ItemStack(ModItems.LIFTER_PACK.get());
                pack.set(ModDataComponents.LIFTER_LOAD.get(), new LifterLoad(saved));
                Bodies.store(rig.player, Bodies.data(rig.player).withSection(LifterRig.BACK, pack));
                rig.click(rig.home.east(3), false);
                helper.assertTrue(rig.load() != null && saved.equals(rig.load().saved()) && rig.standing(8, new ArrayList<>()) == 0 && rig.loose() == 0,
                        "it held " + saved + " and now " + rig.load());
            }
            rig.done();
        });
    }
}
