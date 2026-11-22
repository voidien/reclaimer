package com.voidreclaimer.link;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.registry.DescribedItem;
import com.voidreclaimer.registry.ModDataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A Remote Shell, folded up. Use sets it down ahead of the player, owned by them, wearing the basic body of the chassis in its
 * {@code shell_body} component (a datapack's chassis declares it in its {@code basic_body}). It then lies inert until it is linked to from an Uplink Seat.
 */
public class RemoteShellItem extends DescribedItem {
    public RemoteShellItem(Properties properties) {
        super(properties);
    }

    /**
     * The body {@code stack} unfolds into: the basic body its chassis declares in its data, or for a built-in chassis without one, the
     * built-in basic body. Null for a chassis that is unknown or declares none: a datapack's chassis takes its layout from its core
     * section, which only its data can name. It unfolded as a Drone before, silently.
     */
    @javax.annotation.Nullable
    public static com.voidreclaimer.body.BodyData bodyOf(ItemStack stack, net.minecraft.core.RegistryAccess access) {
        ResourceLocation id = stack.getOrDefault(ModDataComponents.SHELL_BODY.get(), BuiltinBodies.DRONE.location());
        ResourceKey<com.voidreclaimer.api.body.Chassis> key = ResourceKey.create(com.voidreclaimer.api.VoidReclaimerRegistries.CHASSIS, id);
        com.voidreclaimer.api.body.Chassis chassis = access.registry(com.voidreclaimer.api.VoidReclaimerRegistries.CHASSIS)
                .map(registry -> registry.get(key)).orElse(null);
        com.voidreclaimer.body.BodyData declared = chassis == null ? null : Bodies.basic(chassis);
        if (declared != null) {
            return declared;
        }
        return BuiltinBodies.CHASSIS.containsKey(key) ? Bodies.preset(key) : null;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            com.voidreclaimer.body.BodyData body = bodyOf(stack, level.registryAccess());
            if (body == null) {
                server.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.void_reclaimer.shell.unknown_chassis",
                        String.valueOf(stack.get(ModDataComponents.SHELL_BODY.get()))).withStyle(net.minecraft.ChatFormatting.GRAY), true);
                return InteractionResultHolder.fail(stack);
            }
            BodyHost.shellAhead(server, body);
            stack.consume(1, player);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
