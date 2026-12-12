package com.voidreclaimer.control;

import com.voidreclaimer.api.control.ControlSetting;
import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.link.FarMenus;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.FarScreenRow;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.network.ControlRowsPayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * The Control tab's rows for one player, as {@link ControlRowsPayload} sends them: the grid the player is on ({@link Grids#of}), its rows
 * as {@link GridCensus#gather} lists them for that player (after {@code GridGatherEvent} and the cap), then the grids the player's relays
 * reach ({@link RelayGrids}, Grid part 4: a {@link ControlRowsPayload#RELAY_GRID} section each, or a {@link
 * ControlRowsPayload#RELAY_GRID_UNLOADED} header alone for a ship not loaded), then the player's far screens list
 * ({@link FarScreenPlaces#checked}) as the {@link ControlRowsPayload#REMOTE} section. Every row is read the far list's way ({@link
 * FarMenus#row}), with the body's signal read once for the whole answer ({@link Signal#fromBody(ServerPlayer)}), and keeps its kind ({@link
 * GridRow#kind}; a far list row is a {@link GridRow#BLOCK} one). A place both on the grid, as a block row of ours, and on the far list is
 * listed in the grid's section only, and so is one on a far grid; an addon's row of its own kind at a far machine's place leaves that machine in Remote. A spectator gets no section ({@link ControlRowsPayload#EMPTY}). A block row
 * whose chunk is loaded carries its block's own name ({@link BlockNames#name}) and lines of state ({@link BlockReadouts#rowLines}, read
 * for that block, never a nearest scan); a {@code not_loaded} row, a row whose chunk is not loaded and an addon's row of its own kind carry
 * neither. Such a row also carries its block's stable id when its block entity already has one ({@link BlockIdentity#existing}); reading
 * the rows never gives a block one ({@code control-rows-ids}). It also carries its block's settings ({@link Controls#settingsOf}, in row
 * order), the ones shown now, each with its kind (a choice's options, a number's range read now and steps), what it is, its value text and
 * whether it is active ({@code control-setting-rows}); a choice the payload cannot carry (over {@link ControlRowsPayload#MOST_OPTIONS}
 * options, or one over {@link ControlRowsPayload#OPTION_CHARS} characters) is left off, and once an answer holds {@link
 * ControlRowsPayload#MOST_SETTINGS} settings, a row whose settings no longer fit whole carries none, never a part ({@link #whole}; the
 * grid's rows come first). Loads nothing: the census, the far
 * list's rows and the state read loaded chunks only. Server thread only.
 */
public final class ControlRows {
    private ControlRows() {}

    /** {@code player}'s rows now. */
    public static ControlRowsPayload of(ServerPlayer player) {
        return player.isSpectator() ? ControlRowsPayload.EMPTY : of(player, Signal.fromBody(player));
    }

    /** {@code player}'s rows now, read with {@code signal}, the body's signal the whole ask shares ({@link GridDrones#payload} too). */
    public static ControlRowsPayload of(ServerPlayer player, Signal.FromBody signal) {
        if (player.isSpectator()) {
            return ControlRowsPayload.EMPTY;
        }
        Plan plan = plan(player, signal);
        List<ControlRowsPayload.Section> sections = new ArrayList<>();
        int[] settingsLeft = {ControlRowsPayload.MOST_SETTINGS};
        if (plan.own() != null) {
            sections.add(section(player, signal, plan.own().grid().kind(), plan.own().grid().name(), plan.own().rows(), plan.own().cut(),
                    plan.aboard(), settingsLeft));
        }
        Set<GlobalPos> onRelayGrids = new HashSet<>();
        for (RelayGrids.Listed far : plan.relays()) {
            ResourceLocation kind = far.grid().loaded() ? ControlRowsPayload.RELAY_GRID : ControlRowsPayload.RELAY_GRID_UNLOADED;
            sections.add(section(player, signal, kind, Optional.of(far.grid().name()), far.rows(), far.cut(), false, settingsLeft));
            far.rows().stream().filter(row -> row.kind().equals(GridRow.BLOCK)).forEach(row -> onRelayGrids.add(row.place()));
        }
        List<ControlRowsPayload.Row> remote = new ArrayList<>();
        for (FarScreens.Row row : plan.far()) {
            if (!onRelayGrids.contains(row.place())) {
                remote.add(row(player, FarMenus.row(player, signal, row.place(), row.kind()), GridRow.BLOCK, settingsLeft));
            }
        }
        sections.add(new ControlRowsPayload.Section(ControlRowsPayload.REMOTE, Optional.empty(), remote, 0));
        return new ControlRowsPayload(sections);
    }

    /**
     * A grid's section: {@code rows} read the far list's way, each keeping its kind, under a header of {@code kind} and {@code name}; with
     * {@code aboard} (the ship the player is on, {@link Plan#aboard}), each loaded row is in reach whatever the relays say
     * ({@link FarScreenRow#aboard}, row {@code n1211w-idea-cp-reach-aboard}), as a write to it is ({@link ControlReach}).
     */
    private static ControlRowsPayload.Section section(ServerPlayer player, Signal.FromBody signal, ResourceLocation kind, Optional<String> name,
            List<GridRow> rows, int cut, boolean aboard, int[] settingsLeft) {
        List<ControlRowsPayload.Row> sent = new ArrayList<>(rows.size());
        for (GridRow row : rows) {
            FarScreenRow read = FarMenus.row(player, signal, row.place(), Optional.of(row.block()));
            sent.add(row(player, aboard ? read.aboard() : read, row.kind(), settingsLeft));
        }
        return new ControlRowsPayload.Section(kind, name.map(text -> ControlRowsPayload.cap(text, ControlRowsPayload.TITLE_CHARS)), sent, cut);
    }

    /**
     * What an answer lists, before any row is read: the player's own grid as gathered ({@code null} with none), whether that grid is a ship
     * the player is aboard (on it, held in it or on a rock it holds: {@link Grids#of}; a world station beside the body is not), the far screens list's
     * rows not on it, and the far grids the player's relays reach (Grid part 4, {@link RelayGrids}), each less the rows above it, at
     * most what {@link ControlRowsPayload#MOST_ROWS} leaves after the own grid and the far list. A far list row a far grid lists is
     * left out of Remote by {@link #of}, not here, so a far grid's room never hangs on it.
     */
    record Plan(@javax.annotation.Nullable GridCensus.Gathered own, boolean aboard, List<FarScreens.Row> far, List<RelayGrids.Listed> relays) {}

    static Plan plan(ServerPlayer player, Signal.FromBody signal) {
        Set<GlobalPos> onGrid = new HashSet<>();
        Set<GlobalPos> listed = new HashSet<>();
        Grids.GridRef grid = Grids.of(player);
        GridCensus.Gathered own = grid == null ? null : GridCensus.gather(player, grid);
        if (own != null) {
            for (GridRow row : own.rows()) {
                // Only a block row of ours stands for its place: an addon's row of its own kind there leaves a far machine in Remote.
                if (row.kind().equals(GridRow.BLOCK)) {
                    onGrid.add(row.place());
                }
                listed.add(row.place());
            }
        }
        List<FarScreens.Row> far = FarScreenPlaces.checked(player).rows().stream().filter(row -> !onGrid.contains(row.place())).toList();
        UUID ownShip = grid == null || grid.ship() == null ? null : grid.ship().getUniqueId();
        int budget = ControlRowsPayload.MOST_ROWS - (own == null ? 0 : own.rows().size()) - far.size();
        List<RelayGrids.Listed> relays = RelayGrids.listed(RelayGrids.grids(player, RelayGrids.reached(player, signal, ownShip)), listed, budget);
        return new Plan(own, grid != null && grid.ship() != null, far, relays);
    }

    /** The far grids {@code player}'s answer lists now, read with {@code signal}: a write's last gate reads them ({@link RelayGrids#lists}). */
    public static List<RelayGrids.Listed> relayRows(ServerPlayer player, Signal.FromBody signal) {
        return plan(player, signal).relays();
    }

    /**
     * {@code read} as a Control row of {@code kind}: a {@link GridRow#BLOCK} row that is not {@code not_loaded}, in a loaded chunk, with its
     * block's name, lines of state, existing id and settings, cut to the payload's caps; any other row with none of them. Takes the chunk
     * with {@code getChunkNow}, so it loads nothing (control/CLAUDE.md). Its settings take from {@code settingsLeft[0]}, the answer's
     * settings still to send.
     */
    private static ControlRowsPayload.Row row(ServerPlayer player, FarScreenRow read, ResourceLocation kind, int[] settingsLeft) {
        Optional<String> name = Optional.empty();
        List<String> lines = List.of();
        List<ControlRowsPayload.Setting> settings = List.of();
        Optional<UUID> id = Optional.empty();
        ServerLevel level = player.server.getLevel(read.place().dimension());
        BlockPos pos = read.place().pos();
        LevelChunk chunk = level == null || !kind.equals(GridRow.BLOCK) || read.status().equals(FarScreenRow.NOT_LOADED) ? null
                : level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk != null) {
            BlockEntity blockEntity = chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);
            String named = blockEntity == null ? null : BlockNames.name(blockEntity);
            if (named != null && !named.isEmpty()) {
                name = Optional.of(ControlRowsPayload.cap(named, ControlRowsPayload.NAME_CHARS));
            }
            if (blockEntity != null) {
                id = BlockIdentity.existing(blockEntity);
            }
            List<String> state = BlockReadouts.rowLines(level, pos);
            lines = state.stream().limit(ControlRowsPayload.MOST_LINES).map(line -> ControlRowsPayload.cap(line, ControlRowsPayload.LINE_CHARS)).toList();
            if (blockEntity != null) {
                settings = settings(player, blockEntity, settingsLeft);
            }
        }
        return new ControlRowsPayload.Row(read.place(), read.kind(), kind, read.distance(), read.status(), read.strength(), name, lines, id, settings);
    }

    /** {@code blockEntity}'s settings shown now, in row order, at most the row's cap, all or none of them by {@code settingsLeft[0]}. */
    private static List<ControlRowsPayload.Setting> settings(ServerPlayer player, BlockEntity blockEntity, int[] settingsLeft) {
        List<ControlRowsPayload.Setting> settings = new ArrayList<>();
        for (Controls.Entry entry : Controls.settingsOf(blockEntity)) {
            if (settings.size() >= ControlRowsPayload.MOST_ROW_SETTINGS) {
                break;
            }
            ControlRowsPayload.Setting setting = setting(player, entry.id(), entry.setting(), blockEntity);
            if (setting != null) {
                settings.add(setting);
            }
        }
        return whole(settings, settingsLeft);
    }

    /**
     * A row's settings as sent, from {@code shown} (at most {@link ControlRowsPayload#MOST_ROW_SETTINGS}): all of them when they fit in
     * what the answer has left ({@code settingsLeft[0]}, which it takes from), else none, so a row is never cut part-way with nothing on
     * the wire to say so (the review of control-setting-rows). The answer never passes {@link ControlRowsPayload#MOST_SETTINGS}, which
     * its constructor refuses.
     */
    static <S> List<S> whole(List<S> shown, int[] settingsLeft) {
        if (shown.isEmpty() || shown.size() > settingsLeft[0]) {
            return List.of();
        }
        settingsLeft[0] -= shown.size();
        return List.copyOf(shown);
    }

    /** Whether a choice's options fit the payload: at most {@link ControlRowsPayload#MOST_OPTIONS}, none over {@link ControlRowsPayload#OPTION_CHARS}. */
    static boolean carried(List<String> options) {
        return options.size() <= ControlRowsPayload.MOST_OPTIONS && options.stream().allMatch(option -> option.length() <= ControlRowsPayload.OPTION_CHARS);
    }

    /** {@code setting} of {@code blockEntity} as a row sends it, or null when it is not shown now or is a choice the payload cannot carry. */
    private static <T extends BlockEntity> ControlRowsPayload.Setting setting(ServerPlayer player, ResourceLocation id, ControlSetting<T> setting,
            BlockEntity blockEntity) {
        T target = setting.target().cast(blockEntity);
        if (!setting.shown(target)) {
            return null;
        }
        ControlRowsPayload.Kind kind = switch (setting) {
            case ControlSetting.Toggle<T> toggle -> new ControlRowsPayload.Kind.Toggle(toggle.read(target));
            case ControlSetting.Choice<T> choice -> {
                if (!carried(choice.options())) {
                    yield null;
                }
                String now = choice.read(target);
                yield new ControlRowsPayload.Kind.Choice(choice.options(), now == null ? -1 : choice.options().indexOf(now));
            }
            case ControlSetting.Slider<T> slider -> new ControlRowsPayload.Kind.Slider(slider.min(target), slider.max(target), slider.step(),
                    slider.bigStep(), slider.read(target));
        };
        if (kind == null) {
            return null;
        }
        Component display = ControlRowsPayload.fit(setting.display(target), player.registryAccess());
        return new ControlRowsPayload.Setting(id, kind, display, setting.active(target));
    }
}
