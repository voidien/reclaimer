package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.Prograde;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * The prograde marker in the centre slot while piloting: where on the screen the ship is going, from the velocity the Helm sends. While
 * that is behind the camera it shows where the ship comes from instead (retrograde), a ring crossed through. Off the screen it waits at
 * the edge in its direction, dim. Nothing under {@link Prograde#SHOWN_FROM}, where the way is too small to point anywhere. Drawn by
 * {@link MarkLayer}, where it points: not moved off other marks ({@link MarkSource#apart}).
 */
public final class ProgradeLayer implements MarkSource {
    public static final ResourceLocation ID = VoidReclaimer.id("prograde");
    static final int COLOR = Kit.CYAN;
    static final int COLOR_DIM = Kit.DIM;

    private static final MarkLayer LAYER = new MarkLayer(new ProgradeLayer());

    ProgradeLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        LAYER.render(graphics, deltaTracker);
    }

    /** While the player pilots a ship from a Helm that sends its way, fast enough to point anywhere, with the debug screen shut. */
    @Override
    public boolean shown(Minecraft mc, Player player) {
        return mc.player != null && shown(mc.getDebugOverlay().showDebugScreen(), ClientPilotController.readout());
    }

    /** Whether the mark shows: no debug screen over it, on a ship at a Helm, going at least {@link Prograde#SHOWN_FROM}. */
    static boolean shown(boolean debugScreen, HelmBlockEntity.Readout readout) {
        return !debugScreen && readout.onShip() && readout.speed() >= Prograde.SHOWN_FROM;
    }

    /** The one mark, where the ship is going this tick; none when not at a Helm on a ship this client has. */
    @Override
    public List<Mark> marks(Minecraft mc, Player player, Vec3 eyes, Font font) {
        Vector3d way = mc.player == null ? null : way(mc, mc.player, ClientPilotController.readout(), 1.0f);
        return way == null ? List.of() : List.of(mark(eyes, way, true));
    }

    /** The mark as the ship's pose is drawn this frame, prograde or retrograde by where the camera looks. */
    @Override
    public Mark frame(Mark mark, Vec3 eyes, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        Vector3d way = mc.player == null ? null : way(mc, mc.player, ClientPilotController.readout(), deltaTracker.getGameTimeDeltaPartialTick(true));
        if (way == null) {
            return mark;
        }
        return mark(eyes, way, Prograde.ahead(way, mc.gameRenderer.getMainCamera().getLookVector()));
    }

    @Override
    public boolean apart() {
        return false;
    }

    /**
     * The mark seen from {@code eyes} for a ship going {@code way}: the prograde mark that way while it is {@code ahead} of the camera,
     * else the retrograde mark the opposite way; cyan, dim at the screen's edge, no label.
     */
    static Mark mark(Vec3 eyes, Vector3d way, boolean ahead) {
        double sign = ahead ? 1 : -1;
        // A block off the eyes that way: the base projects the direction only.
        Vec3 toward = new Vec3(way.x * sign, way.y * sign, way.z * sign).normalize();
        return new Mark(eyes.add(toward), ahead ? MarkerShape.PROGRADE : MarkerShape.RETROGRADE, COLOR, null, 0, Mark.NO_OUTLINE, COLOR_DIM);
    }

    /**
     * The ship's velocity in the world while {@code player} sits at a Helm, its pose drawn at {@code partial}; null when not at a Helm on
     * a ship this client has.
     */
    @Nullable
    static Vector3d way(Minecraft mc, LocalPlayer player, HelmBlockEntity.Readout readout, float partial) {
        HelmSeat seat = ClientPilotController.seat(player);
        if (seat == null || mc.level == null || !(Ships.shipAt(mc.level, seat.helmPos()) instanceof ClientSubLevel ship)) {
            return null;
        }
        BlockState helm = mc.level.getBlockState(seat.helmPos());
        if (!helm.hasProperty(HelmBlock.FACING)) {
            return null;
        }
        return Prograde.world(ship.renderPose(partial).orientation(), helm.getValue(HelmBlock.FACING), readout.velocity());
    }
}
