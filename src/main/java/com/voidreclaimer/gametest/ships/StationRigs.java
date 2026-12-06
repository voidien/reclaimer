package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * A small station for a GameTest in one call (the owner's Build it, n1205d-idea-station-rig-helper): a Station Anchor on a stone deck,
 * named and assembled. The station tests each built one by hand (clear the area, set the Anchor, fill the deck, name it, assemble it,
 * find the moved Anchor, remove the ship), a dozen lines each time. Aeronautics suite only: assembling needs Sable.
 *
 * <p>{@code GameTestSpotsTest} reads a call to {@link #anchorStation} as a {@code clearArea} at its {@code pos}: the cube of 10 blocks
 * each way round it is emptied first, so give the test its own X as for any cleared spot.
 */
public final class StationRigs {
    private StationRigs() {}

    /** The deck's length when a test does not say: three stone blocks south of the Anchor, so the station is four blocks. */
    public static final int DECK = 3;

    /** {@link #anchorStation(MinecraftServer, ServerLevel, BlockPos, String, int, BiConsumer)} with a deck of {@link #DECK} and nothing on it. */
    public static StationAssembly.Result anchorStation(MinecraftServer server, ServerLevel space, BlockPos pos, String name) {
        return anchorStation(server, space, pos, name, DECK, (level, top) -> {});
    }

    /**
     * Empties the cube of 10 blocks each way round {@code pos} ({@code AeronauticsGameTests.clearArea}), sets a Station Anchor facing north
     * at {@code pos} with a stone deck of {@code deck} blocks south of it ({@code z + 1} to {@code z + deck}), hands {@code onDeck} the level
     * and the deck's first block (to set more blocks on it, at {@code y + 1}, which assembly takes along), names the Anchor {@code name} and
     * assembles it. Returns what assembly said: {@code ASSEMBLED} leaves a station of the Anchor, the deck and what {@code onDeck} set,
     * a Sable ship named {@code name}, and the Anchor's place in the world empty. Call it once the chunk at {@code pos} is loaded (force it,
     * then wait a few ticks, as the station tests do). A live ship already named {@code name} fails it: a removal by name would take both.
     */
    public static StationAssembly.Result anchorStation(MinecraftServer server, ServerLevel space, BlockPos pos, String name, int deck,
            BiConsumer<ServerLevel, BlockPos> onDeck) {
        if (deck < 1) {
            throw new IllegalArgumentException("a deck of " + deck + " blocks: at least one");
        }
        for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (!ship.isRemoved() && name.equals(ship.getName())) {
                throw new IllegalStateException("a live ship is already named " + name + ": give each test's station its own name");
            }
        }
        AeronauticsGameTests.clearArea(server, space, pos);
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_anchor[facing=north]");
        command(server, space, pos, "fill " + x + " " + y + " " + (z + 1) + " " + x + " " + y + " " + (z + deck) + " minecraft:stone");
        onDeck.accept(space, pos.south());
        if (!(space.getBlockEntity(pos) instanceof StationAnchorBlockEntity anchor)) {
            throw new IllegalStateException("no Station Anchor at " + pos.toShortString() + " after setting one: " + space.getBlockState(pos));
        }
        anchor.setStationName(name);
        return StationAssembly.assemble(anchor);
    }

    /** The Anchor aboard the station named {@code name} once it moved, or null when there is no such station. */
    public static StationAnchorBlockEntity anchorOf(ServerLevel space, String name) {
        return StationGameTests.heartOf(space, name, StationAnchorBlockEntity.class);
    }

    /** Removes the station named {@code name} (Sable's {@code remove}), as every test must remove the ships it makes. */
    public static void remove(MinecraftServer server, ServerLevel space, BlockPos pos, String name) {
        List<String> out = command(server, space, pos, "sable remove @e[name=" + name + ",limit=1]");
        if (out.stream().anyMatch(line -> line.contains("Invalid"))) {
            throw new IllegalStateException("sable remove " + name + ": " + out);
        }
    }

    private static List<String> command(MinecraftServer server, ServerLevel space, BlockPos pos, String command) {
        return AeronauticsGameTests.command(server, space, pos, command);
    }
}
