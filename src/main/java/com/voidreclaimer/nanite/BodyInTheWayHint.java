package com.voidreclaimer.nanite;

import com.voidreclaimer.VoidReclaimer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A block used where the player's own body stands says why it did not go down (replay of 2026-11-24, finding 20, Running page row
 * n1124f-body-in-the-way): the game refuses a block that would overlap an entity, and says nothing. A Mech is 0.72 wide and 2.16 tall
 * and floats, so beside its own Fabricator it is often half inside the block it means to set: an Oak Log used on the Scaffold under the
 * Fabricator did nothing, twice, and went down after the Mech backed off 0.9 of a block.
 *
 * <p>It is a hint and changes no rule. It is worked out from the block's plain state before the game tries the placement, so a block
 * whose placed shape is smaller than its plain one could draw the line and still go down; none of ours does.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BodyInTheWayHint {
    public static final String KEY = "message.void_reclaimer.place.body_in_the_way";

    private BodyInTheWayHint() {}

    @SubscribeEvent
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer) && !player.isSpectator()) {
            Component line = line(player, event.getHand(), event.getItemStack(), event.getHitVec());
            if (line != null) {
                player.displayClientMessage(line, true);
            }
        }
    }

    /**
     * The action bar line for {@code held} used on the face {@code hit}, or null when there is nothing to say: not a block, no room for a
     * block there at all, or a spot the player's own box is clear of.
     */
    @Nullable
    public static Component line(Player player, InteractionHand hand, ItemStack held, BlockHitResult hit) {
        if (!(held.getItem() instanceof BlockItem item)) {
            return null;
        }
        BlockPlaceContext context = new BlockPlaceContext(player, hand, held, hit);
        if (!context.canPlace()) {
            return null;
        }
        BlockPos pos = context.getClickedPos();
        VoxelShape shape = item.getBlock().defaultBlockState().getCollisionShape(player.level(), pos, CollisionContext.of(player));
        if (shape.isEmpty()) {
            return null;
        }
        boolean own = Shapes.joinIsNotEmpty(shape.move(pos.getX(), pos.getY(), pos.getZ()), Shapes.create(player.getBoundingBox()), BooleanOp.AND);
        return own ? Component.translatable(KEY).withStyle(ChatFormatting.GRAY) : null;
    }
}
