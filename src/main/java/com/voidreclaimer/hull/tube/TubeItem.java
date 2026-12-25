package com.voidreclaimer.hull.tube;

import com.voidreclaimer.VoidReclaimer;
import java.util.Map;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Pieces of station tube in the hand. A click sets down a whole part of it ({@link TubePlan}), one piece a block, from the hand and then the rest of
 * the inventory; or, with too few pieces or something in the way, nothing at all. A part with holes takes only the pieces it lacks.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class TubeItem extends BlockItem {
    private final TubeKind kind;
    private final Function<TubeKind, TubeBlock> blocks;

    /** @param blocks the block of each kind in this item's width; one item sets down both kinds of bend, another straight tube and slanting */
    public TubeItem(TubeKind kind, Function<TubeKind, TubeBlock> blocks, Properties properties) {
        super(blocks.apply(kind), properties);
        this.kind = kind;
        this.blocks = blocks;
    }

    /** The kinds of part {@code kind}'s item sets down. */
    public static java.util.List<TubeKind> sets(TubeKind kind) {
        return switch (kind) {
            case SECTION -> java.util.List.of(TubeKind.SECTION, TubeKind.DIAGONAL);
            case BEND -> java.util.List.of(TubeKind.BEND, TubeKind.LONG_BEND);
            default -> java.util.List.of(kind);
        };
    }

    @Override
    public void registerBlocks(Map<Block, Item> map, Item item) {
        sets(kind).forEach(made -> map.put(blocks.apply(made), item));
    }

    public TubePlan plan(BlockPlaceContext context) {
        BlockPos on = context.replacingClickedOnBlock() ? context.getClickedPos() : context.getClickedPos().relative(context.getClickedFace().getOpposite());
        return TubePlan.of(context.getLevel(), context.getPlayer(), on, context.getClickedFace(), context.getClickLocation(), kind, blocks);
    }

    /** How many pieces {@code player} has to build with; without a player, those in the stack. */
    public int pieces(BlockPlaceContext context) {
        Player player = context.getPlayer();
        return player == null ? context.getItemInHand().getCount() : player.hasInfiniteMaterials() ? Integer.MAX_VALUE : player.getInventory().countItem(this);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        Level level = context.getLevel();
        TubePlan plan = plan(context);
        int need = plan.missing().size();
        Player player = context.getPlayer();
        if (plan.why() != null || need > pieces(context)) {
            if (player instanceof ServerPlayer there) {
                there.displayClientMessage((plan.why() != null ? Component.translatable(plan.why().key())
                        : Component.translatable("message.void_reclaimer.tube_pieces", need, pieces(context))).withStyle(ChatFormatting.RED), true);
            }
            return InteractionResult.FAIL;
        }
        if (need == 0) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            ItemStack used = context.getItemInHand().copy();
            pay(context, plan, plan.build(level));
            BlockPos shown = context.getClickedPos();
            BlockState state = plan.missing().values().iterator().next();
            SoundType sound = state.getSoundType(level, shown, player);
            level.playSound(null, shown, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8f);
            plan.missing().forEach((pos, set) -> {
                level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(player, set));
                if (player instanceof ServerPlayer there) {
                    CriteriaTriggers.PLACED_BLOCK.trigger(there, pos, used);
                }
            });
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Pieces still to be taken from the rest of the inventory for the part just set down at {@code places}, while its placing can be refused. */
    private record Owed(Player player, java.util.Set<BlockPos> places, ItemStack hand, Item item, int count) {
        void take() {
            player.getInventory().clearOrCountMatchingItems(stack -> stack != hand && stack.is(item), count, player.inventoryMenu.getCraftSlots());
        }
    }

    @Nullable
    private static Owed waiting;

    /**
     * A click's blocks can still be refused by a mod's {@code EntityPlaceEvent} once they stand: NeoForge then takes them back and puts the hand's count
     * right, and nothing else. So what the hand did not cover is taken when that event has passed.
     */
    private void pay(BlockPlaceContext context, TubePlan plan, int need) {
        Player player = context.getPlayer();
        if (player != null && player.hasInfiniteMaterials()) {
            return;
        }
        ItemStack hand = context.getItemInHand();
        int from = Math.min(need, hand.getCount());
        if (player != null && need > from) {
            // The hand's stack is told by itself: used up here, it has its count again while the event is posted.
            Owed owed = new Owed(player, java.util.Set.copyOf(plan.missing().keySet()), hand, this, need - from);
            if (context.getLevel().captureBlockSnapshots) {
                waiting = owed;
            } else {
                // Placed by code, past the click that posts the event.
                owed.take();
            }
        }
        hand.shrink(from);
    }

    /** Last of all listeners, and told of a refused place too, so that nothing waits on for a later one (as {@link com.voidreclaimer.hull.PlateSplit}). */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        Owed owed = waiting;
        if (owed == null || event.getEntity() != owed.player() || !owed.places().contains(event.getPos())) {
            return;
        }
        waiting = null;
        if (!event.isCanceled()) {
            owed.take();
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(Component.translatable("tooltip.void_reclaimer.tube_pieces", blocks.apply(kind).part().cells().size()).withStyle(ChatFormatting.GRAY));
    }
}
