package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.KeepsUnread;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * What the goggles say of a station's heart (a Station Core or Station Anchor): the station's name, whether it is assembled and how
 * big it is against the heart's limit, how much faster the Replicator works near it, and how many stacks it keeps for a missing mod. A heart holds one of these. On the server
 * the lines are worked out as things are; a client only hears them, in the heart's update tag, sent when they change.
 */
public final class StationGoggles {
    /** Ticks between looks at whether the lines changed. */
    static final int CHECK_TICKS = 20;
    /** Ticks a station's block count is kept before it is counted again: counting reads every cell of the station's box. */
    static final int COUNT_TICKS = 200;

    /**
     * What the goggles show. {@code assembled}: the heart is built into a vessel; {@code itsStation}: that vessel is a station
     * ({@link StationAssembly#isStation}), which an Anchor set on the hull of a Helm's vessel is not. {@code blocks} is the vessel's
     * count, 0 while the heart sits in the world. {@code unread}: the stacks it keeps that it can't read ({@link KeepsUnread#count}).
     */
    record State(String name, boolean assembled, boolean itsStation, int blocks, int max, double speed, double range, int unread) {
        static final State NONE = new State("", false, 0, 0, 1.0, 0.0);

        /** A heart that is aboard a vessel is aboard its station, unless said otherwise. */
        State(String name, boolean assembled, int blocks, int max, double speed, double range) {
            this(name, assembled, assembled, blocks, max, speed, range);
        }

        /** A heart that keeps nothing unread. */
        State(String name, boolean assembled, boolean itsStation, int blocks, int max, double speed, double range) {
            this(name, assembled, itsStation, blocks, max, speed, range, 0);
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("name", name);
            tag.putBoolean("assembled", assembled);
            tag.putBoolean("its_station", itsStation);
            tag.putInt("blocks", blocks);
            tag.putInt("max", max);
            tag.putDouble("speed", speed);
            tag.putDouble("range", range);
            tag.putInt("unread", unread);
            return tag;
        }

        static State read(CompoundTag tag) {
            boolean assembled = tag.getBoolean("assembled");
            return new State(tag.getString("name"), assembled, tag.contains("its_station") ? tag.getBoolean("its_station") : assembled,
                    tag.getInt("blocks"), tag.getInt("max"), tag.contains("speed") ? tag.getDouble("speed") : 1.0, tag.getDouble("range"),
                    tag.getInt("unread"));
        }

        void lines(List<Component> lines) {
            if (!name.isBlank()) {
                MachineGoggles.say(lines, ChatFormatting.AQUA, "station.name", name);
            }
            if (assembled && !itsStation) {
                // Aboard a vessel that no heart assembled as a station (an Anchor set on a Helm's hull): the count is the vessel's, the limit is not its.
                MachineGoggles.say(lines, ChatFormatting.GOLD, blocks == 1 ? "station.not_its_station_one" : "station.not_its_station", blocks);
            } else if (assembled) {
                MachineGoggles.say(lines, ChatFormatting.GRAY, "station.assembled", blocks, max);
            } else {
                // Two short lines, not one long one: Jade sizes its box to the longest line, and at GUI 427 wide one line ran off the screen.
                MachineGoggles.say(lines, ChatFormatting.GRAY, "station.not_assembled", max);
                MachineGoggles.say(lines, ChatFormatting.GRAY, "station.preview", Component.keybind("key.sneak"), Component.keybind("key.use"));
            }
            if (speed > 1.0) {
                MachineGoggles.say(lines, ChatFormatting.GRAY, "station.replicator", times(speed), times(range));
            }
            if (unread > 0) {
                // In the Fabricator's words: so a player sees why items seem gone from its chest.
                MachineGoggles.say(lines, ChatFormatting.YELLOW, "fabricator.unread", unread);
            }
        }
    }

    /** A number as the goggles print it: whole numbers bare, others to one decimal. */
    static String times(double value) {
        double tenths = Math.round(value * 10.0) / 10.0;
        return tenths == Math.rint(tenths) ? Long.toString((long) tenths) : Double.toString(tenths);
    }

    /** What the goggles said when the client was last told (server), and what it was told (client). */
    private int shown;
    private State seen = State.NONE;
    /** Each station's block count, kept {@code COUNT_TICKS}: one for all the hearts on a station, so two Anchors never read two sizes. */
    private static final StationCounts<ServerSubLevel> COUNTS = new StationCounts<>(COUNT_TICKS);

    /** The lines for {@code heart}: on the server as it is, on a client as it was told. */
    public void lines(StationHeart heart, List<Component> lines) {
        state(heart).lines(lines);
    }

    /** The station's block count on the server, 0 while the heart sits in the world: counted at most once in {@code COUNT_TICKS}, for all its hearts. */
    int blocks(StationHeart heart) {
        if (!(heart.getLevel() instanceof ServerLevel server)) {
            return seen.blocks();
        }
        ServerSubLevel ship = heart.ship();
        if (ship == null) {
            return 0;
        }
        return COUNTS.get(ship, server.getGameTime(), s -> count(server, s));
    }

    /** The station's block count as the goggles take it, every {@code COUNT_TICKS} at most: its blocks that are not air. */
    public static int count(ServerLevel server, ServerSubLevel ship) {
        return StationAssembly.countOf(server, ship);
    }

    State state(StationHeart heart) {
        if (!(heart.getLevel() instanceof ServerLevel)) {
            return seen;
        }
        ServerSubLevel ship = heart.ship();
        int blocks = blocks(heart);
        return new State(heart.stationName(), ship != null, ship != null && StationAssembly.isStation(ship), blocks, heart.maxBlocks(),
                heart.replicatorSpeed(), Config.STATION_RANGE.get(), KeepsUnread.count(heart));
    }

    /** Once a second on the server: tells the client when what the goggles say has changed. */
    public <T extends BlockEntity & StationHeart> void tick(T heart) {
        if (!(heart.getLevel() instanceof ServerLevel server) || server.getGameTime() % CHECK_TICKS != 0) {
            return;
        }
        int now = MachineGoggles.shown(lines -> lines(heart, lines));
        if (now != shown) {
            shown = now;
            server.sendBlockUpdated(heart.getBlockPos(), heart.getBlockState(), heart.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** The heart's update tag: what the goggles show, and nothing else of the heart (not a Station Core's chest). */
    public CompoundTag updateTag(StationHeart heart) {
        CompoundTag tag = new CompoundTag();
        tag.put("goggles", state(heart).save());
        return tag;
    }

    /** Reads what the client was told, when {@code tag} carries it. */
    public void load(CompoundTag tag) {
        if (tag.contains("goggles")) {
            seen = State.read(tag.getCompound("goggles"));
        }
    }
}
