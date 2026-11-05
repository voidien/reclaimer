package com.voidreclaimer.client.hold;

import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.HeldStatePayload;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Quaternionf;

/**
 * The client's side of bodies held in a ship's frame: it takes the server's word on each ({@link HeldStatePayload}), places them by its
 * copy of the ship's pose each tick, and draws each one where and as the ship is drawn, standing along the frame's up.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class HeldClient {
    /** The entities this frame's render turned, so only they are put back. */
    private static final Set<Integer> TURNED = ConcurrentHashMap.newKeySet();

    private HeldClient() {}

    /** Installed as {@link HeldStatePayload#clientHandler} by the client entrypoint. */
    public static void onState(HeldStatePayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            Holds.applySync(mc.level, payload);
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && !mc.isPaused()) {
            Holds.placeOnClient(mc.level);
        }
    }

    /** Draws a held body at its place on the ship as the ship is drawn, turned so its up is the frame's. */
    @SubscribeEvent
    static void beforeRender(RenderLivingEvent.Pre<?, ?> event) {
        var entity = event.getEntity();
        Hold hold = Holds.of(entity);
        if (hold == null || !(Holds.ship(entity.level(), hold.ship) instanceof ClientSubLevel ship)) {
            return;
        }
        float partial = event.getPartialTick();
        var drawn = ship.renderPose(partial);
        Quaternionf turn = new Quaternionf(Holds.drawnTurn(entity, drawn));
        Vec3 there = drawn.transformPosition(hold.feet);
        Vec3 here = entity.getPosition(partial);
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(there.x - here.x, there.y - here.y, there.z - here.z);
        pose.mulPose(turn);
        TURNED.add(entity.getId());
    }

    @SubscribeEvent
    static void afterRender(RenderLivingEvent.Post<?, ?> event) {
        if (TURNED.remove(event.getEntity().getId())) {
            event.getPoseStack().popPose();
        }
    }
}
