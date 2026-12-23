package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.CarveBrush;
import com.voidreclaimer.hull.CarvePatterns;
import com.voidreclaimer.hull.PlateCarverItem;
import com.voidreclaimer.registry.ModDataComponents;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server, from the carver's wheel: stamp the pattern at {@code index} of the Plate Carver in the player's hand from now on, or
 * {@code forget} it. {@code of} is how many the player saw: with another number there now, a second click before the first was answered,
 * the index is another pattern's, and nothing happens.
 */
public record CarvePatternPayload(int index, int of, boolean forget) implements CustomPacketPayload {
    public static final Type<CarvePatternPayload> TYPE = new Type<>(VoidReclaimer.id("carve_pattern"));
    public static final StreamCodec<ByteBuf, CarvePatternPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CarvePatternPayload::index, ByteBufCodecs.VAR_INT, CarvePatternPayload::of, ByteBufCodecs.BOOL, CarvePatternPayload::forget,
            CarvePatternPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the server thread. */
    static void handle(CarvePatternPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            take(player, payload);
        }
    }

    /** Picks or forgets that pattern of the carver {@code player} holds, if they hold one that has it. Public for tests. */
    public static void take(ServerPlayer player, CarvePatternPayload payload) {
        ItemStack carver = PlateCarverItem.held(player);
        CarvePatterns has = PlateCarverItem.patterns(carver);
        if (carver.isEmpty() || player.isSpectator() || payload.of() != has.size() || payload.index() < 0 || payload.index() >= has.size()) {
            return;
        }
        if (payload.forget()) {
            PlateCarverItem.remember(carver, has.without(payload.index()));
        } else {
            PlateCarverItem.remember(carver, has.pick(payload.index()));
            carver.set(ModDataComponents.CARVE_BRUSH.get(), CarveBrush.STAMP);
        }
    }
}
