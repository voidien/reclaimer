package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.registry.KeepsUnread;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.SavedStacks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * saves-1 (the 12-03 audit): a salvaged block loses nothing it keeps. An Uplink Seat and a Relay let go of their ion shields, the fitted one
 * and those they kept as saved, only through their loot ({@code IonShields.withUpgrade}), which the Salvage Tool never rolled, so a pack that
 * tagged either salvageable had them deleted. The GameTest pack tags both {@code #void_reclaimer:salvageable} (only a test player with the
 * Salvage Tool active and an empty hand takes anything apart, so no other test meets it). Taken apart, each drops every shield it kept that can be
 * read and no item of its own; one that keeps a shield no mod can read is not taken apart but breaks as any block, its item carrying that shield
 * whole, and gives no dust.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SalvageKeptGameTests {
    private SalvageKeptGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSalvagedUplinkSeatLetsGoOfEveryShieldItKeeps(GameTestHelper helper) {
        salvaged(helper, new BlockPos(473_600, 80, 0), ModBlocks.UPLINK_SEAT.get().defaultBlockState(), ModItems.UPLINK_SEAT.get());
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSalvagedRelayLetsGoOfEveryShieldItKeeps(GameTestHelper helper) {
        salvaged(helper, new BlockPos(474_600, 80, 0), ModBlocks.RELAY.get().defaultBlockState(), ModItems.RELAY.get());
    }

    private static void salvaged(GameTestHelper helper, BlockPos pos, BlockState state, net.minecraft.world.item.Item own) {
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            helper.assertTrue(state.is(ModBlocks.SALVAGEABLE), "the GameTest pack does not tag " + state + " salvageable");
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2.0, pos.getZ() + 0.5);
            List<java.util.UUID> relays = new java.util.ArrayList<>();
            try {
                player.getInventory().clearContent();
                TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.SALVAGE_TOOL.get()));
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                dropped(level, pos).forEach(Entity::discard);

                // Every shield it keeps can be read: taken apart, the fitted one and the kept one both drop, and no item of its own.
                level.setBlock(pos, state, 3);
                noteRelay(level, pos, relays);
                ListTag readable = new ListTag();
                readable.add(new ItemStack(Items.EMERALD).save(registries));
                level.getBlockEntity(pos).loadCustomOnly(shields(new ItemStack(Items.DIAMOND).save(registries), readable), registries);
                helper.assertTrue(level.getBlockEntity(pos).saveCustomOnly(registries).getList("kept_ion_shields", 10).size() == 1,
                        "the test's block kept " + level.getBlockEntity(pos).saveCustomOnly(registries));
                helper.assertTrue(!KeepsUnread.keepsAny(level.getBlockEntity(pos)), "a block keeping only shields it can read is never salvaged");
                player.gameMode.destroyBlock(pos);
                List<ItemEntity> taken = dropped(level, pos);
                helper.assertTrue(level.getBlockState(pos).isAir() && count(taken, own) == 0,
                        "it was not taken apart: " + level.getBlockState(pos) + ", dropped " + names(taken));
                helper.assertTrue(count(taken, Items.DIAMOND) == 1 && count(taken, Items.EMERALD) == 1,
                        "taken apart, it lost what it kept: dropped " + names(taken));
                taken.forEach(Entity::discard);

                // It keeps a shield no mod can read: broken as any block, its own item carrying that shield whole; the fitted one drops.
                level.setBlock(pos, state, 3);
                noteRelay(level, pos, relays);
                ListTag gone = new ListTag();
                gone.add(KeptItemsGameTests.goneComponent("minecraft:iron_ingot"));
                level.getBlockEntity(pos).loadCustomOnly(shields(new ItemStack(Items.DIAMOND).save(registries), gone), registries);
                helper.assertTrue(KeepsUnread.keepsAny(level.getBlockEntity(pos)), "the block keeps no shield it can't read");
                DustData before = player.getData(ModAttachments.DUST);
                helper.assertTrue(player.gameMode.destroyBlock(pos) && level.getBlockState(pos).isAir(), "the player did not break it");
                List<ItemEntity> broken = dropped(level, pos);
                List<ItemStack> whole = broken.stream().map(ItemEntity::getItem).filter(stack -> stack.is(own)).toList();
                helper.assertTrue(whole.size() == 1 && SavedStacks.carriedUnread(whole.get(0)) == 1,
                        "its item does not carry the shield it can't read: " + whole + ", dropped " + names(broken));
                helper.assertTrue(count(broken, Items.DIAMOND) == 1 && count(broken, Items.IRON_INGOT) == 0,
                        "broken, it dropped " + names(broken));
                helper.assertTrue(player.getData(ModAttachments.DUST).equals(before), "breaking a block that keeps what it can't read gave dust");
                broken.forEach(Entity::discard);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
                // A Relay's row outlives the test's area (the gametest skill): take it off the list.
                relays.forEach(id -> level.setData(ModAttachments.RELAYS, com.voidreclaimer.link.Relays.of(level).without(id)));
            }
        });
    }

    private static void noteRelay(ServerLevel level, BlockPos pos, List<java.util.UUID> relays) {
        if (level.getBlockEntity(pos) instanceof com.voidreclaimer.link.RelayBlockEntity relay) {
            relays.add(relay.id());
        }
    }

    /** Saved data with {@code fitted} as its ion shield and {@code kept} as the shields it keeps as saved. */
    private static CompoundTag shields(net.minecraft.nbt.Tag fitted, ListTag kept) {
        CompoundTag tag = new CompoundTag();
        tag.put("ion_shield", fitted);
        tag.put("kept_ion_shields", kept);
        return tag;
    }

    private static List<ItemEntity> dropped(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3.0));
    }

    private static int count(List<ItemEntity> dropped, net.minecraft.world.item.Item item) {
        return dropped.stream().filter(entity -> entity.getItem().is(item)).mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    private static List<String> names(List<ItemEntity> dropped) {
        return dropped.stream().map(entity -> entity.getItem().toString()).toList();
    }
}
