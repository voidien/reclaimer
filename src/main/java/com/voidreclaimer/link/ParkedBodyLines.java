package com.voidreclaimer.link;

import com.voidreclaimer.body.Bodies;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * What Jade says under a parked body's name, for its owner: that the use key climbs into it, that the separation key docks the body flown in
 * it where its chassis takes that one, and how much dust waits in it ({@link LeftDust}). A client knows neither whose a shell is nor what
 * dust is in it, so the server sends both. No Jade class here, so a test reads it without Jade.
 */
public final class ParkedBodyLines {
    private static final String OWN = "VoidReclaimerOwnBody";
    private static final String DOCKS = "VoidReclaimerBodyDocks";
    private static final String DUST = "VoidReclaimerLeftDust";

    private ParkedBodyLines() {}

    /** Server: what {@code viewer}'s client needs to know of {@code body}. */
    public static void write(CompoundTag data, Player viewer, BodyHost body) {
        if (body.role() == HostRole.SHELL && viewer.getUUID().equals(body.owner())) {
            data.putBoolean(OWN, true);
            data.putBoolean(DOCKS, Docks.takes(viewer, body));
        }
        float dust = LeftDust.in(body).total();
        if (dust > 0f) {
            data.putFloat(DUST, dust);
        }
    }

    /** Client: the lines for what {@link #write} sent; none for a body that is not the viewer's and holds no dust. */
    public static List<Component> lines(CompoundTag data) {
        List<Component> lines = new ArrayList<>();
        if (data.getBoolean(OWN)) {
            lines.add(Component.translatable("goggles.void_reclaimer.parked_body.climb", Component.keybind("key.use")));
            if (data.getBoolean(DOCKS)) {
                lines.add(Component.translatable("goggles.void_reclaimer.parked_body.dock", Component.keybind("key.void_reclaimer.separate")));
            }
        }
        if (data.contains(DUST)) {
            lines.add(Component.translatable("goggles.void_reclaimer.parked_body.dust", (int) Math.ceil(data.getFloat(DUST))));
        }
        return lines;
    }
}
