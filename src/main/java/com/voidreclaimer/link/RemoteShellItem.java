package com.voidreclaimer.link;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.registry.ModDataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A Remote Shell, folded up. Use sets it down ahead of the player, owned by them, wearing the basic body of the chassis in its
 * {@code shell_body} component. It then lies inert until it is linked to from an Uplink Seat.
 */
public class RemoteShellItem extends Item {
    public RemoteShellItem(Properties properties) {
        super(properties);
    }

    /**
     * The body {@code stack} unfolds into, or null for a chassis with no basic body of its own: a datapack's chassis takes its layout from
     * its core section, which a shell does not carry. It unfolded as a Drone before, silently.
     */
    @javax.annotation.Nullable
    public static com.voidreclaimer.body.BodyData bodyOf(ItemStack stack) {
        ResourceLocation chassis = stack.getOrDefault(ModDataComponents.SHELL_BODY.get(), BuiltinBodies.DRONE.location());
        ResourceKey<com.voidreclaimer.api.body.Chassis> key = ResourceKey.create(BuiltinBodies.DRONE.registryKey(), chassis);
        return BuiltinBodies.CHASSIS.containsKey(key) ? Bodies.preset(key) : null;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            com.voidreclaimer.body.BodyData body = bodyOf(stack);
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
