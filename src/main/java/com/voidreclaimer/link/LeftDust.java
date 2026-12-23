package com.voidreclaimer.link;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Dust that waits in a body because the reserve had no room for it: a player who climbs into a body with less storage leaves the rest in
 * the one they climb out of ({@link Climbs}), so nothing is lost and no reserve is over its limit (the owner's answer, 2026-12-22). It goes
 * wherever that body goes ({@link BodySnapshot#leftDust}): a link into it, a crash, a scrap or a loss keeps it there. It comes back as the
 * body's items do: all there is room for at once when the body is climbed into again, or when its wreck is salvaged (the rest stays in the
 * wreck); and when it is docked into or joined up it waits in the body the player wears, which hands it to the reserve as room opens.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class LeftDust {
    /** How often a worn body hands over what the reserve has room for. */
    private static final int EVERY_TICKS = 20;

    private LeftDust() {}

    /** A reserve and what still waits beside it. */
    public record Poured(DustData reserve, DustData left) {}

    /** The dust that waits in {@code body}: a shell, a wreck or a player's worn body. */
    public static DustData in(LivingEntity body) {
        DustData left = body.getExistingDataOrNull(ModAttachments.LEFT_DUST);
        return left == null ? DustData.EMPTY : left;
    }

    /** Makes {@code dust} all that waits in {@code body}. */
    public static void set(LivingEntity body, DustData dust) {
        if (dust.amounts().isEmpty()) {
            body.removeData(ModAttachments.LEFT_DUST);
        } else {
            body.setData(ModAttachments.LEFT_DUST, dust);
        }
    }

    /** {@code waiting} poured into {@code reserve}, each kind up to {@code capacity}. A kind already over it stays as it is. Pure. */
    public static Poured pour(DustData reserve, DustData waiting, float capacity) {
        DustData filled = reserve;
        DustData left = waiting;
        for (var entry : waiting.amounts().entrySet()) {
            ResourceLocation kind = entry.getKey();
            float moved = Math.min(entry.getValue(), Math.max(0f, capacity - reserve.get(kind)));
            if (moved > 0f) {
                filled = filled.with(kind, reserve.get(kind) + moved);
                left = left.with(kind, entry.getValue() - moved);
            }
        }
        return new Poured(filled, left);
    }

    /** Pours what waits in {@code body} into {@code player}'s reserve, as far as there is room, and says how much went. */
    static float pour(ServerPlayer player, LivingEntity body) {
        DustData waiting = in(body);
        if (waiting.amounts().isEmpty()) {
            return 0f;
        }
        Poured poured = pour(player.getData(ModAttachments.DUST), waiting, DustData.capacity(player));
        float moved = waiting.total() - poured.left().total();
        if (moved > 0f) {
            player.setData(ModAttachments.DUST, poured.reserve());
            set(body, poured.left());
        }
        return moved;
    }

    /** What waits in the main body, after a dock or a join, goes to the reserve as room opens. A linked shell's stays the shell's. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % EVERY_TICKS == 0
                && player.hasData(ModAttachments.LEFT_DUST) && !Links.state(player).linked()) {
            pour(player, player);
        }
    }
}
