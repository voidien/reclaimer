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
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * The prograde marker in the centre slot while piloting: where on the screen the ship is going, from the velocity the Helm sends. While
 * that is behind the camera it shows where the ship comes from instead (retrograde), a ring crossed through. Off the screen it waits at
 * the edge in its direction, dim. Nothing under {@link Prograde#SHOWN_FROM}, where the way is too small to point anywhere.
 */
public final class ProgradeLayer {
    public static final ResourceLocation ID = VoidReclaimer.id("prograde");
    private static final int COLOR = Kit.CYAN;
    private static final int COLOR_DIM = Kit.DIM;
    /** Kept from the screen's edges when pinned there, and further from the bottom, clear of the hotbar and the stacks beside it. */
    private static final int MARGIN = 24;
    private static final int BOTTOM_MARGIN = 72;

    /** A ring with a dot and three fins, as a flight instrument draws it. Eleven pixels square, centred on the mark. */
    static final List<String> PROGRADE = List.of(
            ".....#.....",
            ".....#.....",
            "....###....",
            "...#...#...",
            "..#.....#..",
            "###..#..###",
            "..#.....#..",
            "...#...#...",
            "....###....",
            "...........",
            "...........");
    /** The same ring crossed through, without the fins. */
    static final List<String> RETROGRADE = List.of(
            "...........",
            "...........",
            "....###....",
            "...#...#...",
            "..#.#.#.#..",
            "..#..#..#..",
            "..#.#.#.#..",
            "...#...#...",
            "....###....",
            "...........",
            "...........");
    static final int SIZE = 11;
    static final int HALF = SIZE / 2;

    private ProgradeLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.getDebugOverlay().showDebugScreen() || !(mc.player instanceof LocalPlayer player)) {
            return;
        }
        HelmBlockEntity.Readout readout = ClientPilotController.readout();
        if (!readout.onShip() || readout.speed() < Prograde.SHOWN_FROM) {
            return;
        }
        Vector3d way = way(mc, player, readout, deltaTracker.getGameTimeDeltaPartialTick(true));
        if (way == null) {
            return;
        }
        Camera camera = mc.gameRenderer.getMainCamera();
        boolean ahead = Prograde.ahead(way, camera.getLookVector());
        if (!ahead) {
            way.negate();
        }
        ScreenProjection.Point point = ScreenProjection.project(camera, new Vec3(way.x, way.y, way.z).normalize(), HudFov.current(),
                graphics.guiWidth(), graphics.guiHeight(), MARGIN, BOTTOM_MARGIN);
        point = HudKeepOut.clear(point);
        draw(graphics, point.x(), point.y(), ahead ? PROGRADE : RETROGRADE, point.onScreen() ? COLOR : COLOR_DIM);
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

    /** {@code shape}, {@link #SIZE} px square, centred on ({@code x}, {@code y}), a fill for each run of set pixels in a row; the docking target's too. */
    static void draw(GuiGraphics graphics, int x, int y, List<String> shape, int colour) {
        for (int row = 0; row < SIZE; row++) {
            String pixels = shape.get(row);
            int column = 0;
            while (column < SIZE) {
                if (pixels.charAt(column) != '#') {
                    column++;
                    continue;
                }
                int start = column;
                while (column < SIZE && pixels.charAt(column) == '#') {
                    column++;
                }
                graphics.fill(x + start - HALF, y + row - HALF, x + column - HALF, y + row - HALF + 1, colour);
            }
        }
    }
}
