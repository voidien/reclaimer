package com.voidreclaimer.railgun;

import com.voidreclaimer.registry.ModDataComponents;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A Cargo Relay, a Launch Complex payload for one Railgun-Catcher link between two worlds: used on a Cargo Railgun it notes the railgun,
 * used on a Railgun Catcher it notes the Catcher ({@link CargoRelayLink}). Once both are noted, in two worlds, a Launch Complex takes it
 * ({@link #launchable}) and puts it into orbit ({@link CargoRelays#launch}). It is never part of the Dyson swarm.
 */
public class CargoRelayItem extends Item {
    private static final String MESSAGE = "message.void_reclaimer.cargo_relay.";
    private static final String TOOLTIP = "tooltip.void_reclaimer.cargo_relay.";

    public CargoRelayItem(Properties properties) {
        super(properties);
    }

    /** The link of a relay a Launch Complex can put into orbit, or null: any item with a link of two worlds is one, whatever its kind. */
    @Nullable
    public static CargoRelayLink launchable(ItemStack stack) {
        CargoRelayLink link = stack.get(ModDataComponents.CARGO_RELAY_LINK.get());
        return link != null && link.ready() ? link : null;
    }

    /** First, or the block's own right-click would open its slots. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        BlockEntity end = context.getLevel().getBlockEntity(context.getClickedPos());
        if (!(end instanceof CargoRailgunBlockEntity) && !(end instanceof RailgunCatcherBlockEntity)) {
            return InteractionResult.PASS;
        }
        if (context.getLevel() instanceof ServerLevel level && context.getPlayer() != null) {
            context.getPlayer().displayClientMessage(note(level, stack, end), true);
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
    }

    /** Notes {@code end}, a Cargo Railgun or a Railgun Catcher, on {@code relay}, and says what is left to do. */
    public static Component note(ServerLevel level, ItemStack relay, BlockEntity end) {
        GlobalPos at = GlobalPos.of(level.dimension(), end.getBlockPos());
        CargoRelayLink before = relay.getOrDefault(ModDataComponents.CARGO_RELAY_LINK.get(), CargoRelayLink.NONE);
        boolean railgun = end instanceof CargoRailgunBlockEntity;
        CargoRelayLink link = railgun ? before.withRailgun(at) : before.withCatcher(at);
        relay.set(ModDataComponents.CARGO_RELAY_LINK.get(), link);
        if (link.ready()) {
            return Component.translatable(MESSAGE + "ready").withStyle(ChatFormatting.AQUA);
        }
        if (link.oneWorld()) {
            return Component.translatable(MESSAGE + "one_world").withStyle(ChatFormatting.RED);
        }
        return Component.translatable(MESSAGE + (railgun ? "railgun" : "catcher")).withStyle(ChatFormatting.AQUA);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CargoRelayLink link = stack.getOrDefault(ModDataComponents.CARGO_RELAY_LINK.get(), CargoRelayLink.NONE);
        tooltip.add(end("railgun", link.railgun()));
        tooltip.add(end("catcher", link.catcher()));
        String state = link.ready() ? "ready" : link.oneWorld() ? "one_world" : "unlinked";
        tooltip.add(Component.translatable(TOOLTIP + state).withStyle(link.oneWorld() ? ChatFormatting.RED : ChatFormatting.GRAY));
    }

    /** "Railgun: 10, 64, -3 in Ruined Earth", or "Railgun: none yet". */
    private static Component end(String which, Optional<GlobalPos> at) {
        if (at.isEmpty()) {
            return Component.translatable(TOOLTIP + which + ".none").withStyle(ChatFormatting.GRAY);
        }
        var pos = at.get().pos();
        return Component.translatable(TOOLTIP + which, pos.getX(), pos.getY(), pos.getZ(), worldName(at.get().dimension().location())).withStyle(ChatFormatting.GRAY);
    }

    /** The world's own name where a language names it, as the shell picker says it; one no pack names stays as its id. */
    private static Component worldName(ResourceLocation id) {
        return Component.translatableWithFallback("dimension." + id.getNamespace() + "." + id.getPath(), id.toString());
    }
}
