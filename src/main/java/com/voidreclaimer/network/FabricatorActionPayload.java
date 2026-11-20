package com.voidreclaimer.network;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.fabricator.FabricatorRules;
import com.voidreclaimer.fabricator.OutputTo;
import com.voidreclaimer.fabricator.PayFrom;
import com.voidreclaimer.fabricator.StockOrder;
import com.voidreclaimer.fabricator.StorageCrafting;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.function.IntFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ByIdMap;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: a Fabricator screen action. It acts only for a player whose open menu is that Fabricator's and still in reach; the
 * queue itself checks the recipe, the room, the energy and the items ({@link Fabricator#queue}). On a screen opened from afar
 * ({@link com.voidreclaimer.link.FarMenus}) a job is queued as a computer queues one, paid from the storage, the Fabricator's own Forge
 * Energy and the dust blocks touching it, with the opener's own milestones ({@link com.voidreclaimer.fabricator.StorageCrafting}), and a cancel gives back into the storage
 * and the output ({@link FabricatorBlockEntity#cancelIntoOutput}): nothing goes to or from the body.
 *
 * @param recipe for {@link Action#QUEUE}, what to make; for {@link Action#CANCEL}, what the job to cancel makes, so a click on a queue
 *               that has moved on since (a double-click, a job that just finished) cancels nothing rather than the job behind it; for
 *               {@link Action#SAVE_PATTERN} and {@link Action#FORGET_PATTERN}, the recipe whose pattern it is; for
 *               {@link Action#SET_STOCK} and {@link Action#CLEAR_STOCK}, the recipe whose standing order it is; for
 *               {@link Action#QUEUE_TREE}, the item (its registry id) the tree makes
 * @param number for {@link Action#QUEUE}, how many jobs to queue (a shift-click asks for as many as the queue holds); for
 *               {@link Action#CANCEL}, which job, from 0; for {@link Action#PAY} and {@link Action#OUTPUT}, the mode's index; for
 *               {@link Action#QUEUE_TREE}, how many of the item; for {@link Action#SET_STOCK}, how many to keep (1 to
 *               {@link StockOrder#MAX_KEEP})
 */
public record FabricatorActionPayload(BlockPos pos, Action action, Optional<ResourceLocation> recipe, int number) implements CustomPacketPayload {
    public static final Type<FabricatorActionPayload> TYPE = new Type<>(VoidReclaimer.id("fabricator_action"));

    public enum Action {
        QUEUE, CANCEL,
        /** Sets where the Fabricator pays from ({@link PayFrom}, by index). */
        PAY,
        /** Sets where what it makes goes ({@link OutputTo}, by index). */
        OUTPUT,
        /** Saves a pattern for a recipe, so a tree of crafts may be planned from it (a recipe the player could queue). */
        SAVE_PATTERN,
        /** Forgets the pattern saved for a recipe. */
        FORGET_PATTERN,
        /** Queues a whole tree of crafts, planned from the saved patterns, as one job: {@code number} of an item. */
        QUEUE_TREE,
        /** Gives the Fabricator a standing order for a recipe: keep {@code number} of what it makes ({@link StockOrder}); replaces the recipe's order. */
        SET_STOCK,
        /** Takes away the standing order for a recipe. */
        CLEAR_STOCK;

        private static final IntFunction<Action> BY_ID = ByIdMap.continuous(Enum::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
        static final StreamCodec<ByteBuf, Action> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Enum::ordinal);
    }

    public static final StreamCodec<ByteBuf, FabricatorActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, FabricatorActionPayload::pos,
            Action.STREAM_CODEC, FabricatorActionPayload::action,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs::optional), FabricatorActionPayload::recipe,
            ByteBufCodecs.VAR_INT, FabricatorActionPayload::number,
            FabricatorActionPayload::new);

    public static FabricatorActionPayload queue(BlockPos pos, ResourceLocation recipe, int count) {
        return new FabricatorActionPayload(pos, Action.QUEUE, Optional.of(recipe), count);
    }

    public static FabricatorActionPayload cancel(BlockPos pos, int index, ResourceLocation recipe) {
        return new FabricatorActionPayload(pos, Action.CANCEL, Optional.of(recipe), index);
    }

    public static FabricatorActionPayload pay(BlockPos pos, PayFrom mode) {
        return new FabricatorActionPayload(pos, Action.PAY, Optional.empty(), mode.ordinal());
    }

    public static FabricatorActionPayload output(BlockPos pos, OutputTo mode) {
        return new FabricatorActionPayload(pos, Action.OUTPUT, Optional.empty(), mode.ordinal());
    }

    public static FabricatorActionPayload savePattern(BlockPos pos, ResourceLocation recipe) {
        return new FabricatorActionPayload(pos, Action.SAVE_PATTERN, Optional.of(recipe), 0);
    }

    public static FabricatorActionPayload forgetPattern(BlockPos pos, ResourceLocation recipe) {
        return new FabricatorActionPayload(pos, Action.FORGET_PATTERN, Optional.of(recipe), 0);
    }

    /** Asks for {@code count} of {@code item} (an item's registry id, not a recipe's) as one tree of crafts. */
    public static FabricatorActionPayload queueTree(BlockPos pos, ResourceLocation item, int count) {
        return new FabricatorActionPayload(pos, Action.QUEUE_TREE, Optional.of(item), count);
    }

    /** Asks the Fabricator to keep {@code keep} of what {@code recipe} makes ({@link Action#SET_STOCK}). */
    public static FabricatorActionPayload setStock(BlockPos pos, ResourceLocation recipe, int keep) {
        return new FabricatorActionPayload(pos, Action.SET_STOCK, Optional.of(recipe), keep);
    }

    /** Takes away the standing order for {@code recipe} ({@link Action#CLEAR_STOCK}). */
    public static FabricatorActionPayload clearStock(BlockPos pos, ResourceLocation recipe) {
        return new FabricatorActionPayload(pos, Action.CLEAR_STOCK, Optional.of(recipe), 0);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(FabricatorActionPayload payload, IPayloadContext context) {
        // A screen opened from afar is told of the change at once, not at the next look a second on.
        if (context.player() instanceof ServerPlayer player && payload.apply(player) && player.containerMenu instanceof FabricatorMenu menu) {
            menu.refreshFar();
        }
    }

    /** Does it, for a player who really has that Fabricator's screen open. Returns whether anything changed. */
    public boolean apply(ServerPlayer player) {
        if (player.isSpectator() || !(player.containerMenu instanceof FabricatorMenu menu) || !menu.pos().equals(pos) || !menu.stillValid(player)
                || !(menu.block() instanceof FabricatorBlockEntity fabricator) || !(fabricator.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        boolean far = menu.far() != null;
        return switch (action) {
            case QUEUE -> recipe.map(id -> {
                int asked = Math.max(1, Math.min(number, Config.FABRICATOR_QUEUE.get()));
                int queued = 0;
                FabricatorRules.Result last = FabricatorRules.Result.QUEUED;
                while (queued < asked && (last = far ? StorageCrafting.craft(level, fabricator, id, true, player) : Fabricator.queue(player, fabricator, id, false))
                        == FabricatorRules.Result.QUEUED) {
                    queued++;
                }
                var jobs = fabricator.jobs();
                Fabricator.tell(player, last, queued > 0 ? jobs.get(jobs.size() - 1).result() : net.minecraft.world.item.ItemStack.EMPTY, queued, far,
                        fabricator.pay());
                return queued > 0;
            }).orElse(false);
            case CANCEL -> {
                var jobs = fabricator.jobs();
                boolean same = number >= 0 && number < jobs.size() && recipe.map(id -> id.equals(jobs.get(number).recipe())).orElse(false);
                if (!same) {
                    yield false;
                }
                if (!far) {
                    yield Fabricator.cancel(player, fabricator, number);
                }
                net.minecraft.world.item.ItemStack made = jobs.get(number).result();
                boolean cancelled = fabricator.cancelIntoOutput(number);
                player.displayClientMessage((cancelled ? Component.translatable("message.void_reclaimer.fabricator.cancelled", made.getHoverName())
                        : Component.translatable("message.void_reclaimer.fabricator.far_cancel_refused")).withStyle(ChatFormatting.GRAY), true);
                yield cancelled;
            }
            case PAY -> {
                if (number < 0 || number >= PayFrom.values().length) {
                    yield false;
                }
                PayFrom mode = PayFrom.byIndex(number);
                boolean changed = mode != fabricator.pay();
                fabricator.setPay(mode);
                yield changed;
            }
            case OUTPUT -> {
                if (number < 0 || number >= OutputTo.values().length) {
                    yield false;
                }
                OutputTo mode = OutputTo.byIndex(number);
                boolean changed = mode != fabricator.outputTo();
                fabricator.setOutputTo(mode);
                yield changed;
            }
            // Nothing is told to the player: the screen reads the saved list it is sent, and greys its Save button while the list is full.
            case SAVE_PATTERN -> recipe.map(id -> {
                int most = Config.FABRICATOR_PATTERNS.get();
                return most > 0 && !fabricator.hasSavedPattern(id) && Fabricator.mayPattern(player, id) && fabricator.savePattern(id, most);
            }).orElse(false);
            case FORGET_PATTERN -> recipe.map(fabricator::forgetPattern).orElse(false);
            // Tells the player what came of it (queued, or what is short and why); true only when a job was queued.
            case QUEUE_TREE -> recipe.map(item -> {
                if (!far) {
                    return Fabricator.queueTree(player, fabricator, item, Math.max(1, number), true) instanceof Fabricator.TreeOutcome.Queued;
                }
                Fabricator.TreeOutcome outcome = StorageCrafting.queueTree(level, fabricator, item, Math.max(1, number), player);
                Fabricator.tellTree(player, outcome, true, fabricator.pay());
                return outcome instanceof Fabricator.TreeOutcome.Queued;
            }).orElse(false);
            // Nothing is told to the player either: the screen reads the orders it is sent, and greys its Keep button while the list is full.
            // True only when the list changed (the same order given again, or a refusal, changes nothing).
            case SET_STOCK -> recipe.map(id -> Fabricator.setStock(player, fabricator, id, number)).orElse(false);
            case CLEAR_STOCK -> recipe.map(fabricator::clearOrder).orElse(false);
        };
    }
}
