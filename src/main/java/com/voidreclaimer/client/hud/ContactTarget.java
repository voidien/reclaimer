package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.FrameCost;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Vector3f;

/**
 * The contact the player made their target (docs/design/ui.md, "HUD Link Mk II: navigation"; the owner's answer n1223c-q-lead-target): look
 * at a contact and press {@link ModKeyMappings#CONTACT_TARGET}, press it again looking at nothing to let it go. The target is also the
 * pinned contact: {@link ContactLayer} and {@link RadarDisc} always show it, outlined, and {@link TargetLeadLayer} says where to point to
 * meet it. Kept for this visit only, by the thing's own id; let go once it is out of the contacts for {@link #LOST_TICKS}, or with no Mk II.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ContactTarget {
    /** How far off the crosshair a contact's hull may be to count as looked at, in degrees. */
    static final double CONE = 5.0;
    /** The target is let go after this many ticks without it: a vessel that is only just out of range comes back. */
    static final int LOST_TICKS = 100;

    @Nullable
    private static UUID target;
    private static int gone;

    static {
        ClientResets.register("HUD target contact", () -> target == null ? 0 : 1, () -> set(null));
    }

    private ContactTarget() {}

    /** Whether the contact {@code id} is the target. */
    static boolean is(UUID id) {
        return id.equals(target);
    }

    /** The target among what is seen this tick, or null: none chosen, or it is hidden (out of range, in dust, right beside you). */
    @Nullable
    static ContactLayer.Seen in(List<ContactLayer.Seen> seen) {
        return target == null ? null : find(seen, target);
    }

    private static void set(@Nullable UUID id) {
        target = id;
        gone = 0;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick();
        FrameCost.end(FrameCost.CONTACT_TARGET_TICK, started);
    }

    private static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        while (ModKeyMappings.CONTACT_TARGET.consumeClick()) {
            if (player != null && mc.screen == null && HudGate.drawsAr()) {
                press(mc, player);
            }
        }
        if (target == null || player == null) {
            return;
        }
        if (!HudGate.drawsAr()) {
            set(null);
            return;
        }
        ContactLayer.seen(mc, player, player.getEyePosition());
        gone = goneFor(gone, ContactLayer.knows(target));
        if (gone >= LOST_TICKS) {
            set(null);
            player.displayClientMessage(Component.translatable("message.void_reclaimer.target.lost"), true);
        }
    }

    private static void press(Minecraft mc, LocalPlayer player) {
        Vec3 eyes = player.getEyePosition();
        Vector3f look = mc.gameRenderer.getMainCamera().getLookVector();
        ContactLayer.Seen at = lookedAt(ContactLayer.seen(mc, player, eyes), eyes, new Vec3(look));
        String said = at != null ? "set" : target != null ? "let_go" : "none";
        set(at == null ? null : at.id());
        player.displayClientMessage(at == null ? Component.translatable("message.void_reclaimer.target." + said)
                : Component.translatable("message.void_reclaimer.target.set", ContactLayer.label(at, eyes)), true);
    }

    // ---- pure ------------------------------------------------------------------------------------------------

    /**
     * The contact looked at from {@code eyes} along {@code look} (one block long): of those whose hull is within {@link #CONE} degrees of
     * it, the one whose hull is nearest the crosshair, and of several under it the one whose middle is. Null for none.
     */
    @Nullable
    static ContactLayer.Seen lookedAt(List<ContactLayer.Seen> seen, Vec3 eyes, Vec3 look) {
        ContactLayer.Seen best = null;
        double bestOff = CONE;
        double bestMiddle = Double.MAX_VALUE;
        for (ContactLayer.Seen one : seen) {
            Vec3 way = one.at().subtract(eyes);
            double distance = way.length();
            double middle = Math.toDegrees(Math.acos(Math.clamp(way.dot(look) / Math.max(distance, 1e-6), -1.0, 1.0)));
            double off = Math.max(0.0, middle - Math.toDegrees(Math.atan2(one.across() / 2, distance)));
            if (off < bestOff || off == bestOff && middle < bestMiddle) {
                best = one;
                bestOff = off;
                bestMiddle = middle;
            }
        }
        return best;
    }

    @Nullable
    static ContactLayer.Seen find(List<ContactLayer.Seen> seen, UUID id) {
        for (ContactLayer.Seen one : seen) {
            if (one.id().equals(id)) {
                return one;
            }
        }
        return null;
    }

    /** For how many ticks the target has been out of the contacts, {@code before} until now. */
    static int goneFor(int before, boolean known) {
        return known ? 0 : before + 1;
    }

    /** {@code shown} with the target first: it is always shown, among the nearest or not. */
    static List<ContactLayer.Seen> withTarget(List<ContactLayer.Seen> shown, @Nullable ContactLayer.Seen target) {
        if (target == null) {
            return shown;
        }
        List<ContactLayer.Seen> out = new java.util.ArrayList<>(shown.size() + 1);
        out.add(target);
        for (ContactLayer.Seen one : shown) {
            if (!one.id().equals(target.id())) {
                out.add(one);
            }
        }
        return out;
    }
}
