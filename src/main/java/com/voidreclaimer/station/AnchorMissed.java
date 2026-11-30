package com.voidreclaimer.station;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.NoticePayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModCodecs;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * What a Station Anchor's owner missed while away (the owner's answer to {@code n1118g-anchor-offline}): an Anchor whose reserve
 * ran low or ran out, or whose hold was losing to a black hole's pull, with its owner offline writes it here, and the owner is told at
 * their next login, one toast for each Anchor (the first {@link #SHOWN}; the rest in one line), its worst first: ran out, then losing,
 * then low. It is the overworld's and saved with it, because an Anchor in an unloaded chunk cannot be asked at login. An Anchor takes
 * its line back when it is charged again (or holds again, for losing), switched off or broken before the owner returns.
 *
 * @param missed each owner's lines, one for each Anchor
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public record AnchorMissed(Map<UUID, List<Line>> missed) {
    public static final AnchorMissed EMPTY = new AnchorMissed(Map.of());

    /**
     * One Anchor's line: where it is, whose station it holds, whether it ran out (else only low), how full it was last seen, and whether
     * its hold was losing to a black hole's pull.
     */
    public record Line(GlobalPos at, String station, boolean ranOut, int percent, boolean losing) {
        /** {@code losing}: its hold was losing to a black hole's pull (black holes Phase 5); missing from a line saved before, so false. */
        public static final Codec<Line> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                GlobalPos.CODEC.fieldOf("at").forGetter(Line::at),
                Codec.STRING.fieldOf("station").forGetter(Line::station),
                Codec.BOOL.fieldOf("ran_out").forGetter(Line::ranOut),
                Codec.INT.fieldOf("percent").forGetter(Line::percent),
                Codec.BOOL.optionalFieldOf("losing", false).forGetter(Line::losing)).apply(instance, Line::new));

        public Line(GlobalPos at, String station, boolean ranOut, int percent) {
            this(at, station, ranOut, percent, false);
        }

        /** The same line, said of the Anchor at {@code place}. */
        public Line at(GlobalPos place) {
            return new Line(place, station, ranOut, percent, losing);
        }

        /** How much a line says: ran out, then losing to a pull, then low. */
        int rank() {
            return ranOut ? 2 : losing ? 1 : 0;
        }
    }

    /**
     * Read one owner and one line at a time: a ledger is an attachment on the overworld, and one that fails to read comes back empty and
     * is written over (empty) at the next save, so one bad entry must cost that entry alone.
     */
    public static final Codec<AnchorMissed> CODEC = ModCodecs.eachEntryOnItsOwn(
            UUIDUtil.STRING_CODEC, ModCodecs.eachOnItsOwn(Line.CODEC, "a Station Anchor's missed line"), "an owner's Station Anchor lines")
            .xmap(AnchorMissed::new, AnchorMissed::missed);

    /** The most Anchors an owner hears of one by one at login; the others are counted in one more line. */
    public static final int SHOWN = 3;

    public AnchorMissed {
        Map<UUID, List<Line>> copy = new HashMap<>();
        missed.forEach((owner, lines) -> copy.put(owner, List.copyOf(lines)));
        missed = Map.copyOf(copy);
    }

    /**
     * This ledger with {@code line} for {@code owner}, in place of the owner's earlier line for the same Anchor, except that a line never
     * takes the place of one that says more ({@link Line#rank}): the Anchor ran out, or lost to a pull, whatever it did after.
     */
    public AnchorMissed plus(UUID owner, Line line) {
        List<Line> lines = new ArrayList<>(missed.getOrDefault(owner, List.of()));
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).at().equals(line.at())) {
                if (lines.get(i).rank() > line.rank()) {
                    return this;
                }
                lines.set(i, line);
                return with(owner, lines);
            }
        }
        lines.add(line);
        return with(owner, lines);
    }

    /** This ledger without {@code owner}'s line for the Anchor at {@code at}. */
    public AnchorMissed without(UUID owner, GlobalPos at) {
        List<Line> lines = new ArrayList<>(missed.getOrDefault(owner, List.of()));
        return lines.removeIf(line -> line.at().equals(at)) ? with(owner, lines) : this;
    }

    /**
     * This ledger with {@code owner}'s line for the Anchor at {@code from} said of {@code to}, where Sable set it down, in its place in the
     * order; one already at {@code to} is kept or replaced as {@link #plus} would. The same ledger if there is no line at {@code from}.
     */
    public AnchorMissed moved(UUID owner, GlobalPos from, GlobalPos to) {
        List<Line> lines = new ArrayList<>(of(owner));
        int index = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).at().equals(from)) {
                index = i;
            }
        }
        if (index < 0 || from.equals(to)) {
            return this;
        }
        Line line = lines.get(index).at(to);
        if (lines.stream().anyMatch(other -> other.at().equals(to))) {
            return without(owner, from).plus(owner, line);
        }
        lines.set(index, line);
        return with(owner, lines);
    }

    /** This ledger without anything for {@code owner}. */
    public AnchorMissed without(UUID owner) {
        if (!missed.containsKey(owner)) {
            return this;
        }
        Map<UUID, List<Line>> rest = new HashMap<>(missed);
        rest.remove(owner);
        return new AnchorMissed(rest);
    }

    /** The lines for {@code owner}, in the order they were written. */
    public List<Line> of(UUID owner) {
        return missed.getOrDefault(owner, List.of());
    }

    private AnchorMissed with(UUID owner, List<Line> lines) {
        Map<UUID, List<Line>> next = new HashMap<>(missed);
        if (lines.isEmpty()) {
            next.remove(owner);
        } else {
            next.put(owner, lines);
        }
        return new AnchorMissed(next);
    }

    /** What the ledger holds for {@code owner}, for a test or a computer. */
    public static List<Line> of(MinecraftServer server, UUID owner) {
        return server.overworld().getData(ModAttachments.ANCHOR_MISSED).of(owner);
    }

    /** Writes {@code line} down for {@code owner}, who is not here to be told. */
    public static void write(MinecraftServer server, UUID owner, Line line) {
        var ledger = server.overworld();
        AnchorMissed was = ledger.getData(ModAttachments.ANCHOR_MISSED);
        AnchorMissed now = was.plus(owner, line);
        if (now != was) {
            ledger.setData(ModAttachments.ANCHOR_MISSED, now);
        }
    }

    /** Says {@code owner}'s line for the Anchor at {@code from} of {@code to}, where Sable set it down; whether there was one to move. */
    static boolean move(MinecraftServer server, UUID owner, GlobalPos from, GlobalPos to) {
        var ledger = server.overworld();
        AnchorMissed was = ledger.getData(ModAttachments.ANCHOR_MISSED);
        AnchorMissed now = was.moved(owner, from, to);
        if (now == was) {
            return false;
        }
        ledger.setData(ModAttachments.ANCHOR_MISSED, now);
        return true;
    }

    /** Takes {@code owner}'s line for the Anchor at {@code at} back, if there is one. */
    static void erase(MinecraftServer server, UUID owner, GlobalPos at) {
        var ledger = server.overworld();
        AnchorMissed was = ledger.getData(ModAttachments.ANCHOR_MISSED);
        AnchorMissed now = was.without(owner, at);
        if (now != was) {
            ledger.setData(ModAttachments.ANCHOR_MISSED, now);
        }
    }

    /** The toast for one Anchor's line: its station's name, and what happened to it. */
    static NoticePayload notice(Line line) {
        Component body = line.ranOut()
                ? Component.translatable("toast.void_reclaimer.station_anchor.empty_away")
                : line.losing() ? Component.translatable("toast.void_reclaimer.station_anchor.losing_away")
                : Component.translatable("toast.void_reclaimer.station_anchor.low_away", line.percent());
        return new NoticePayload(Component.literal(line.station()), body, true);
    }

    /** The one toast for the Anchors past {@link #SHOWN}. */
    static NoticePayload more(int count) {
        return new NoticePayload(Component.translatable("toast.void_reclaimer.station_anchor.more_title"),
                Component.translatable("toast.void_reclaimer.station_anchor.more_away", count), true);
    }

    /** The toasts an owner is shown for {@code lines}: the Anchors that ran out first, then those losing to a pull, then the low ones, and a count of the rest. */
    static List<NoticePayload> notices(List<Line> lines) {
        List<Line> order = new ArrayList<>(lines);
        order.sort((a, b) -> Integer.compare(b.rank(), a.rank()));
        List<NoticePayload> told = new ArrayList<>();
        for (int i = 0; i < Math.min(SHOWN, order.size()); i++) {
            told.add(notice(order.get(i)));
        }
        if (order.size() > SHOWN) {
            told.add(more(order.size() - SHOWN));
        }
        return told;
    }

    /** Hands over everything written down for {@code owner} and takes it out of the ledger. */
    public static List<Line> take(MinecraftServer server, UUID owner) {
        var ledger = server.overworld();
        AnchorMissed was = ledger.getData(ModAttachments.ANCHOR_MISSED);
        List<Line> lines = was.of(owner);
        if (!lines.isEmpty()) {
            ledger.setData(ModAttachments.ANCHOR_MISSED, was.without(owner));
        }
        return lines;
    }

    /** Tells {@code player} what {@code lines} hold, as login does: the toasts of {@link #notices}. Returns how many were sent. */
    public static int tell(ServerPlayer player, List<Line> lines) {
        List<NoticePayload> told = notices(lines);
        for (NoticePayload notice : told) {
            PacketDistributor.sendToPlayer(player, notice);
        }
        return told.size();
    }

    /** What was written while the owner was away is told at login, and leaves the ledger. */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.getServer() == null) {
            return;
        }
        tell(player, take(player.getServer(), player.getUUID()));
    }
}
