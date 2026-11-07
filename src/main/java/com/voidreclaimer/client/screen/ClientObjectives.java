package com.voidreclaimer.client.screen;

import com.voidreclaimer.network.ObjectivesPayload;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

/** The player's next objectives, as the server last sent them ({@link ObjectivesPayload}), for the Codex Journal's panel and the pinned one on the HUD. */
public final class ClientObjectives {
    private static volatile List<ObjectivesPayload.Entry> current = List.of();
    /** The connection they came on: another world's objectives never show in this one. */
    @Nullable
    private static volatile ClientPacketListener connection;

    private ClientObjectives() {}

    /** Installed as {@link ObjectivesPayload#clientHandler}. */
    public static void set(ObjectivesPayload payload) {
        current = payload.objectives();
        connection = Minecraft.getInstance().getConnection();
    }

    public static List<ObjectivesPayload.Entry> current() {
        return Minecraft.getInstance().getConnection() == connection ? current : List.of();
    }
}
