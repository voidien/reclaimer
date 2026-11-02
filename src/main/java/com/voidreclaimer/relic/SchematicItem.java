package com.voidreclaimer.relic;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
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

/** Plans from a wreck. Used once, what it teaches joins the Replicator or the Body tab for good. */
public class SchematicItem extends Item {
    public SchematicItem(Properties properties) {
        super(properties);
    }

    @Nullable
    public static ResourceKey<Milestone> taught(ItemStack stack) {
        ResourceLocation id = stack.get(ModDataComponents.SCHEMATIC.get());
        return id == null ? null : ResourceKey.create(VoidReclaimerRegistries.MILESTONE, id);
    }

    public static ItemStack of(Item item, ResourceKey<Milestone> milestone) {
        ItemStack stack = new ItemStack(item);
        stack.set(ModDataComponents.SCHEMATIC.get(), milestone.location());
        return stack;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        ResourceKey<Milestone> milestone = taught(stack);
        if (milestone == null) {
            return InteractionResultHolder.pass(stack);
        }
        if (player instanceof ServerPlayer server) {
            if (Replicator.data(server).isUnlocked(milestone)) {
                server.displayClientMessage(Component.translatable("message.void_reclaimer.schematic.known").withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.fail(stack);
            }
            Replicator.grant(server, milestone);
            stack.shrink(1);
            level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1f);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ResourceKey<Milestone> milestone = taught(stack);
        if (milestone != null && context.registries() != null) {
            tooltip.add(Component.translatable("milestone." + milestone.location().getNamespace() + "." + milestone.location().getPath()).withStyle(ChatFormatting.GRAY));
        }
    }
}
