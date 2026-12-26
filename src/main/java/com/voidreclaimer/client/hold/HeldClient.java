package com.voidreclaimer.client.hold;

import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.HeldStatePayload;
import com.voidreclaimer.space.hold.FrameLook;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.HoldRule;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.ship.BunkPlace;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.util.Set;
import javax.annotation.Nullable;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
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
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.HELD_CLIENT_TICK, started);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && !mc.isPaused()) {
            Holds.placeOnClient(mc.level);
        }
    }

    /**
     * Draws a held body at its place on the ship as the ship is drawn, turned so its up is the frame's. Last, and not for a render
     * another mod cancelled: a cancelled render has no {@code Post} to put the pose back.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void beforeRender(RenderLivingEvent.Pre<?, ?> event) {
        long started = FrameCost.start();
        beforeRenderWork(event);
        FrameCost.end(FrameCost.HELD_BEFORE_LIVING, started);
    }

    private static void beforeRenderWork(RenderLivingEvent.Pre<?, ?> event) {
        if (push(event.getEntity(), event.getPartialTick(), event.getPoseStack())) {
            TURNED.add(event.getEntity().getId());
        }
    }

    /**
     * The frame of {@code hold} as this client draws it at {@code partial}: its ship's pose as drawn, or no turn and no shift for the
     * world's own ({@code Holds.WORLD}), which never moves. Null when its ship isn't here.
     */
    @Nullable
    public static dev.ryanhcode.sable.companion.math.Pose3dc drawnPose(net.minecraft.world.level.Level level, Hold hold, float partial) {
        if (Holds.isWorld(hold.ship)) {
            return Holds.pose(level, hold.ship);
        }
        return Holds.ship(level, hold.ship) instanceof ClientSubLevel ship ? ship.renderPose(partial) : null;
    }

    /**
     * Moves {@code pose} so {@code entity}, if it is held on a ship, is drawn at its place as the ship is drawn, turned so its up is the
     * frame's; true if it pushed, and the caller pops once it has drawn. Our bodies are drawn by {@code BodyRenderer}, which no
     * {@code RenderLivingEvent} surrounds (a player's render is cancelled for it, and a shell's renderer is not a living one), so they
     * call this themselves.
     */
    public static boolean push(net.minecraft.world.entity.Entity entity, float partial, PoseStack pose) {
        Hold hold = Holds.of(entity);
        // A screen posing the body (the inventory, the Body tab) draws it as the screen says, not in the ship's frame.
        var drawn = hold == null || com.voidreclaimer.client.render.body.BodyRenderer.posed() ? null : drawnPose(entity.level(), hold, partial);
        if (drawn == null) {
            return hold == null && pushPilot(entity, partial, pose);
        }
        // A body walking in its frame turns by the whole frame and then by its local look; any other only stands along the frame's up.
        Quaternionf turn = new Quaternionf(hold.big() ? HoldRule.frameTurn(drawn.orientation(), hold.up) : localLook(entity, partial) != null ? HoldRule.frameTurn(drawn.orientation(), Holds.drawnBasis(entity, hold, partial)) : Holds.drawnTurn(entity, drawn, partial));
        Vec3 there = drawn.transformPosition(hold.feet);
        Vec3 here = entity.getPosition(partial);
        pose.pushPose();
        pose.translate(there.x - here.x, there.y - here.y, there.z - here.z);
        pose.mulPose(turn);
        return true;
    }

    /** The ship whose Helm {@code entity} sits at, as this client has it; null for anyone else, and for a body a screen poses. */
    @Nullable
    private static ClientSubLevel piloted(net.minecraft.world.entity.Entity entity) {
        return entity.getVehicle() instanceof HelmSeat seat && !com.voidreclaimer.client.render.body.BodyRenderer.posed()
                && Ships.shipAt(entity.level(), seat.helmPos()) instanceof ClientSubLevel ship ? ship : null;
    }

    /** A pilot is drawn in the chair, turned with the ship as it is drawn (pilot-sits-in-chair): upright in the world, one stood out of the chair of a rolled ship. */
    private static boolean pushPilot(net.minecraft.world.entity.Entity entity, float partial, PoseStack pose) {
        if (lies(entity)) {
            return pushLying(entity, (HelmSeat) entity.getVehicle(), partial, pose);
        }
        ClientSubLevel ship = piloted(entity);
        if (ship == null) {
            return false;
        }
        HelmSeat seat = (HelmSeat) entity.getVehicle();
        var drawn = ship.renderPose(partial);
        Vec3 here = entity.getPosition(partial);
        Vec3 there = drawn.transformPosition(Vec3.atBottomCenterOf(seat.helmPos()).add(0.0, HelmSeat.SEAT_HEIGHT + here.y - seat.getPosition(partial).y, 0.0));
        pose.pushPose();
        pose.translate(there.x - here.x, there.y - here.y, there.z - here.z);
        pose.mulPose(new Quaternionf(drawn.orientation()));
        return true;
    }

    private static boolean lies(net.minecraft.world.entity.Entity entity) {
        return entity.getVehicle() instanceof HelmSeat seat && seat.inBunk() && !com.voidreclaimer.client.render.body.BodyRenderer.posed();
    }

    /** One in a Bunk is drawn on its back with its head on the pillow, aboard a vessel or not ({@link BunkPlace}). */
    private static boolean pushLying(net.minecraft.world.entity.Entity entity, HelmSeat seat, float partial, PoseStack pose) {
        var head = com.voidreclaimer.hull.BunkBlock.headSide(entity.level().getBlockState(seat.helmPos()));
        var drawn = Ships.shipAt(entity.level(), seat.helmPos()) instanceof ClientSubLevel ship ? ship.renderPose(partial) : null;
        Vec3 there = Vec3.atBottomCenterOf(seat.helmPos()).add(BunkPlace.feet(head, entity.getBbHeight(), entity.getBbWidth()));
        Quaternionf turn = BunkPlace.turn(head);
        if (drawn != null) {
            there = drawn.transformPosition(there);
            turn = new Quaternionf(drawn.orientation()).mul(turn);
        }
        Vec3 here = entity.getPosition(partial);
        pose.pushPose();
        pose.translate(there.x - here.x, there.y - here.y, there.z - here.z);
        pose.mulPose(turn);
        return true;
    }

    /**
     * The look a held player walking in its frame is drawn by, in its frame's terms ({@code Hold.look}), or null: not held, flying (its
     * look is the world's), its mouse not yet turned, its ship not here, or posed by a screen. {@link #push} then turns by the whole frame
     * ({@link HoldRule#frameTurn}) and {@code BodyRenderer} turns the body by this, not by the world's yaw. A pilot faces the way the Helm does.
     */
    @Nullable
    public static FrameLook.Angles localLook(net.minecraft.world.entity.Entity entity, float partial) {
        Hold hold = Holds.of(entity);
        if (hold == null && lies(entity)) {
            return new FrameLook.Angles(0f, 0f);
        }
        if (hold == null && piloted(entity) != null) {
            var helm = entity.level().getBlockState(((HelmSeat) entity.getVehicle()).helmPos());
            return helm.hasProperty(HelmBlock.FACING) ? new FrameLook.Angles(helm.getValue(HelmBlock.FACING).toYRot(), 0f) : null;
        }
        // A parked big body stands flat on its face by the yaw it was taken with, whoever's it is and wherever its view turns.
        if (hold != null && hold.big()) {
            return com.voidreclaimer.client.render.body.BodyRenderer.posed() || drawnPose(entity.level(), hold, partial) == null ? null
                    : new FrameLook.Angles(hold.yaw, 0f);
        }
        if (hold == null || hold.look == null || !(entity instanceof Player player) || !Holds.walksInFrame(player)
                || com.voidreclaimer.client.render.body.BodyRenderer.posed() || drawnPose(entity.level(), hold, partial) == null) {
            return null;
        }
        return Holds.drawnLook(entity, hold, partial);
    }

    @SubscribeEvent
    static void afterRender(RenderLivingEvent.Post<?, ?> event) {
        long started = FrameCost.start();
        afterRenderWork(event);
        FrameCost.end(FrameCost.HELD_AFTER_LIVING, started);
    }

    private static void afterRenderWork(RenderLivingEvent.Post<?, ?> event) {
        if (TURNED.remove(event.getEntity().getId())) {
            event.getPoseStack().popPose();
        }
    }
}
