package com.voidreclaimer.client.input;

import com.voidreclaimer.network.ControlsKeyPayload;
import com.voidreclaimer.network.CrewControlsPayload;
import com.voidreclaimer.ship.CrewStationBlock;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.HelmSeat;
import javax.annotation.Nullable;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Who has the controls of the vessel the player sits in, as the server last said ({@link CrewControlsPayload}). Until it says something of
 * the player's own chair, one at a Helm flies and one at a Crew Station does not: at a Helm with no crew it never says anything.
 */
public final class ClientControls {
    @Nullable
    private static volatile CrewControlsPayload view;

    static {
        com.voidreclaimer.client.ClientResets.register("vessel controls", () -> view == null ? 0 : 1, () -> view = null);
    }

    private ClientControls() {}

    /** Installed as {@link CrewControlsPayload#clientHandler}. */
    public static void onView(CrewControlsPayload payload) {
        CrewControlsPayload before = view;
        view = payload;
        if (before == null || before.flies() != payload.flies()) {
            // The server let every key go as the controls changed hands: whatever is held is sent anew.
            ClientPilotController.sendAnew();
        }
    }

    /** What the server said of the chair {@code player} sits in, or null. */
    @Nullable
    public static CrewControlsPayload view(LocalPlayer player) {
        CrewControlsPayload now = view;
        HelmSeat seat = ClientPilotController.seat(player);
        return now != null && seat != null && now.chair().equals(seat.helmPos()) ? now : null;
    }

    /** Whether {@code player} sits at a Crew Station, or lies in a Bunk. */
    private static boolean atStation(LocalPlayer player, HelmSeat seat) {
        return player.level().getBlockState(seat.helmPos()).getBlock() instanceof CrewStationBlock || seat.inBunk();
    }

    /** Whether {@code player} flies the vessel they sit in: their keys and mouse are its. */
    public static boolean flies(LocalPlayer player) {
        HelmSeat seat = ClientPilotController.seat(player);
        if (seat == null) {
            return false;
        }
        CrewControlsPayload now = view(player);
        return now != null ? now.flies() : !atStation(player, seat);
    }

    /** Whether {@code player} sits at a Crew Station with no Helm to work with: a seat and nothing more. */
    public static boolean onlySits(LocalPlayer player) {
        HelmSeat seat = ClientPilotController.seat(player);
        CrewControlsPayload now = view(player);
        return seat != null && (now != null ? now.helm().isEmpty() : atStation(player, seat));
    }

    /** The way the vessel's nose points, in its own frame: its Helm's facing, whichever chair {@code player} sits in. Null in no chair, or with no Helm. */
    @Nullable
    public static Direction nose(LocalPlayer player) {
        HelmSeat seat = ClientPilotController.seat(player);
        if (seat == null) {
            return null;
        }
        CrewControlsPayload now = view(player);
        BlockPos helm = now != null ? now.helm().orElse(null) : seat.helmPos();
        BlockState state = helm == null ? null : player.level().getBlockState(helm);
        return state != null && state.getBlock() instanceof HelmBlock ? state.getValue(HelmBlock.FACING) : null;
    }

    /** The controls key's presses since the last tick, for one {@code seated} in a vessel's chair with no screen open; dropped for anyone else. */
    static void keys(boolean seated) {
        while (ModKeyMappings.CONTROLS.consumeClick()) {
            if (seated) {
                PacketDistributor.sendToServer(ControlsKeyPayload.INSTANCE);
            }
        }
    }

    /** The player is in no chair: what was said of the last one is over. */
    static void leftTheChair() {
        view = null;
    }
}
