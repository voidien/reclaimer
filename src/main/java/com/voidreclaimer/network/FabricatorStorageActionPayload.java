package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.fabricator.StorageLinks;
import io.netty.buffer.ByteBuf;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: what a player does in the Fabricator screen's Storage tab (the owner's answers of 2026-11-14: every item with its
 * count, take one or a stack by click, put in by shift-click). It acts only for a player whose open menu is that Fabricator's, in reach,
 * and for taking and putting only while the tab is open ({@link Action#OPEN}); the server does the moving and checks every number.
 *
 * @param stack  for a take, the kind of item wanted (matched against the storage by item and data: a made-up one matches nothing)
 * @param amount for a take, how many: at least one, at most a stack
 */
public record FabricatorStorageActionPayload(BlockPos pos, Action action, ItemStack stack, int amount) implements CustomPacketPayload {
    public static final Type<FabricatorStorageActionPayload> TYPE = new Type<>(VoidReclaimer.id("fabricator_storage_action"));

    public enum Action {
        /** The tab opened: the server sends what the storage holds, and again whenever it changes. */
        OPEN,
        /** The tab closed: it sends nothing more. */
        CLOSE,
        /** Take up to {@code amount} of {@code stack} into the cursor, which must be empty or hold the same item with room. */
        TAKE,
        /** Take up to {@code amount} of {@code stack} straight into the inventory; what does not fit goes back into the storage. */
        TAKE_QUICK,
        /** Put the cursor's stack into the storage, as far as it has room. */
        PUT;

        private static final IntFunction<Action> BY_ID = ByIdMap.continuous(Enum::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
        static final StreamCodec<ByteBuf, Action> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Enum::ordinal);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, FabricatorStorageActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, FabricatorStorageActionPayload::pos,
            Action.STREAM_CODEC, FabricatorStorageActionPayload::action,
            ItemStack.OPTIONAL_STREAM_CODEC, FabricatorStorageActionPayload::stack,
            ByteBufCodecs.VAR_INT, FabricatorStorageActionPayload::amount,
            FabricatorStorageActionPayload::new);

    public static FabricatorStorageActionPayload open(BlockPos pos) {
        return new FabricatorStorageActionPayload(pos, Action.OPEN, ItemStack.EMPTY, 0);
    }

    public static FabricatorStorageActionPayload close(BlockPos pos) {
        return new FabricatorStorageActionPayload(pos, Action.CLOSE, ItemStack.EMPTY, 0);
    }

    public static FabricatorStorageActionPayload take(BlockPos pos, ItemStack kind, int amount, boolean toInventory) {
        return new FabricatorStorageActionPayload(pos, toInventory ? Action.TAKE_QUICK : Action.TAKE, kind.copyWithCount(1), amount);
    }

    public static FabricatorStorageActionPayload put(BlockPos pos) {
        return new FabricatorStorageActionPayload(pos, Action.PUT, ItemStack.EMPTY, 0);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(FabricatorStorageActionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            payload.apply(player);
        }
    }

    /** Does it, for a player who really has that Fabricator's screen open. Returns whether anything changed. */
    public boolean apply(ServerPlayer player) {
        if (player.isSpectator() || !(player.containerMenu instanceof FabricatorMenu menu) || !menu.pos().equals(pos) || !menu.stillValid(player)
                || !(menu.block() instanceof FabricatorBlockEntity fabricator) || fabricator.getLevel() == null) {
            return false;
        }
        // From afar the storage is shown, but nothing is taken out of it or put in: the body is not there to hold it.
        if (menu.far() != null && action != Action.OPEN && action != Action.CLOSE) {
            return false;
        }
        var level = fabricator.getLevel();
        return switch (action) {
            case OPEN -> {
                menu.setViewing(true);
                yield true;
            }
            case CLOSE -> {
                menu.setViewing(false);
                yield true;
            }
            case TAKE, TAKE_QUICK -> {
                if (!menu.viewing() || stack.isEmpty()) {
                    yield false;
                }
                int want = Mth.clamp(amount, 1, stack.getMaxStackSize());
                ItemStack carried = menu.getCarried();
                if (action == Action.TAKE && !carried.isEmpty()) {
                    // Onto a stack of the same item, as far as it has room; never onto another.
                    if (!ItemStack.isSameItemSameComponents(carried, stack) || carried.getCount() >= carried.getMaxStackSize()) {
                        yield false;
                    }
                    want = Math.min(want, carried.getMaxStackSize() - carried.getCount());
                }
                ItemStack taken = StorageLinks.take(level, pos, stack, want);
                if (taken.isEmpty()) {
                    yield false;
                }
                if (action == Action.TAKE) {
                    if (carried.isEmpty()) {
                        menu.setCarried(taken);
                    } else {
                        carried.grow(taken.getCount());
                    }
                } else {
                    player.getInventory().add(taken);
                    if (!taken.isEmpty()) {
                        ItemStack left = StorageLinks.putBack(level, pos, taken);
                        if (!left.isEmpty()) {
                            player.getInventory().placeItemBackInInventory(left);
                        }
                    }
                }
                menu.refreshView();
                menu.broadcastChanges();
                yield true;
            }
            case PUT -> {
                ItemStack carried = menu.getCarried();
                if (!menu.viewing() || carried.isEmpty()) {
                    yield false;
                }
                int had = carried.getCount();
                StorageLinks.put(level, pos, carried, menu::setCarried);
                boolean moved = menu.getCarried().getCount() != had;
                menu.refreshView();
                menu.broadcastChanges();
                yield moved;
            }
        };
    }
}
