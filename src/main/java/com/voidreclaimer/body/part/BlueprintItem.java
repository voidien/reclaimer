package com.voidreclaimer.body.part;

import com.voidreclaimer.body.Blueprint;
import com.voidreclaimer.body.Blueprints;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * A saved body design. Use an empty one (or sneak-use) to save the current body; use a saved one to build it from the
 * inventory. The Body tab offers the same, plus queueing the missing parts in the Replicator.
 */
public class BlueprintItem extends Item {
    public BlueprintItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            Blueprint blueprint = stack.get(ModDataComponents.BLUEPRINT.get());
            // A flying body's thrust-down key counts as the sneak, which its client clears in flight (known issue L22).
            if (blueprint == null || com.voidreclaimer.flight.FlightSneakUse.sneaking(player)) {
                Blueprints.save(serverPlayer, stack);
            } else {
                Blueprints.apply(serverPlayer, blueprint);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(ModDataComponents.BLUEPRINT.get());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Blueprint blueprint = stack.get(ModDataComponents.BLUEPRINT.get());
        if (blueprint == null) {
            tooltip.add(Component.translatable("item.void_reclaimer.body_blueprint.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        // A core whose mod has gone is named by its saved id.
        Component core = blueprint.core().map(Item::getDescription).orElseGet(() -> {
            net.minecraft.resources.ResourceLocation id = blueprint.sections().get(blueprint.coreSocket());
            return id == null ? net.minecraft.world.item.Items.AIR.getDescription() : Component.literal(id.toString());
        });
        tooltip.add(Component.translatable("item.void_reclaimer.body_blueprint.saved", core,
                count("sections", blueprint.sections().size()), count("modules", blueprint.modules().size())).withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.translatable("item.void_reclaimer.body_blueprint.usage").withStyle(ChatFormatting.GRAY));
    }

    /** "1 section" or "3 sections" (and modules), for the saved line. */
    private static Component count(String what, int count) {
        String key = "item.void_reclaimer.body_blueprint." + what;
        return count == 1 ? Component.translatable(key + "_one") : Component.translatable(key, count);
    }
}
