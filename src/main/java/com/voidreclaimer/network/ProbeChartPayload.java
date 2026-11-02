package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.probe.ProbeChart;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client, when the Map button is pressed: where the launcher really is, and what a map round it shows, as x, z, kind in a row. */
public record ProbeChartPayload(int x, int y, int z, List<Integer> points) implements CustomPacketPayload {
    public static final Type<ProbeChartPayload> TYPE = new Type<>(VoidReclaimer.id("probe_chart"));
    private static final int FIELDS = 3;
    public static final StreamCodec<ByteBuf, ProbeChartPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ProbeChartPayload::x,
            ByteBufCodecs.VAR_INT, ProbeChartPayload::y,
            ByteBufCodecs.VAR_INT, ProbeChartPayload::z,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), ProbeChartPayload::points,
            ProbeChartPayload::new);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<ProbeChartPayload> clientHandler = payload -> {};

    public static ProbeChartPayload of(Vec3 from, List<ProbeChart.Point> points) {
        List<Integer> flat = new ArrayList<>(points.size() * FIELDS);
        for (ProbeChart.Point point : points) {
            flat.add(point.x());
            flat.add(point.z());
            flat.add(point.kind());
        }
        return new ProbeChartPayload((int) Math.floor(from.x), (int) Math.floor(from.y), (int) Math.floor(from.z), flat);
    }

    /** The points back as they were. */
    public List<ProbeChart.Point> marks() {
        List<ProbeChart.Point> marks = new ArrayList<>(points.size() / FIELDS);
        for (int at = 0; at + FIELDS <= points.size(); at += FIELDS) {
            marks.add(new ProbeChart.Point(points.get(at), points.get(at + 1), points.get(at + 2)));
        }
        return marks;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ProbeChartPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
