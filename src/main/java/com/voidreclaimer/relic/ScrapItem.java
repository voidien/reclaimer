package com.voidreclaimer.relic;

import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.registry.DescribedItem;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.salvage.Salvage;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Twisted metal from a wreck. Used, a stack of it breaks down into dust, as many as fit whole. */
public class ScrapItem extends Item {
    public ScrapItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        DescribedItem.describe(this, tooltip);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        DustCost value = Salvage.valueOf(stack.getItem());
        if (value == null) {
            return InteractionResultHolder.pass(stack);
        }
        if (player instanceof ServerPlayer server && breakDown(server, stack, value) == 0) {
            sayNoRoom(server, value);
            return InteractionResultHolder.fail(stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** Whether all of {@code value} fits, so none of it goes to waste. */
    private static boolean fits(DustData dust, DustCost value, float capacity) {
        return value.amounts().entrySet().stream().allMatch(entry -> dust.get(entry.getKey()) + entry.getValue() <= capacity);
    }

    /** Says on the action bar which dust has no room for one piece's worth: with one kind of it full, none of the piece is broken down. */
    private static void sayNoRoom(ServerPlayer player, DustCost value) {
        DustData dust = player.getData(ModAttachments.DUST);
        float capacity = DustData.capacity(player);
        value.amounts().entrySet().stream().filter(entry -> dust.get(entry.getKey()) + entry.getValue() > capacity).findFirst()
                .ifPresent(entry -> player.displayClientMessage(Component.translatable("message.void_reclaimer.relic_scrap.no_room",
                        DustKinds.name(player.registryAccess(), entry.getKey())).withStyle(ChatFormatting.GRAY), true));
    }

    /** Breaks down as much of {@code stack} as fits and says how much that was. */
    private static int breakDown(ServerPlayer player, ItemStack stack, DustCost value) {
        DustData before = player.getData(ModAttachments.DUST);
        DustData dust = before;
        float capacity = DustData.capacity(player);
        int used = 0;
        while (used < stack.getCount() && fits(dust, value, capacity)) {
            dust = value.giveTo(dust, capacity);
            used++;
        }
        if (used > 0) {
            player.setData(ModAttachments.DUST, dust);
            stack.shrink(used);
            player.level().playSound(null, player.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.5f, 1.2f);
        }
        return used;
    }
}
