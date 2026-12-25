package com.voidreclaimer.client.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.BodyInventoryMenu;
import com.voidreclaimer.client.hud.ContactTarget;
import com.voidreclaimer.client.screen.HudSettingsScreen;
import com.voidreclaimer.client.screen.JumpListScreen;
import com.voidreclaimer.client.screen.ArtificialMassScreen;
import com.voidreclaimer.client.screen.AssemblyScreen;
import com.voidreclaimer.client.screen.BackupCoreScreen;
import com.voidreclaimer.client.screen.BodyInventoryScreen;
import com.voidreclaimer.client.screen.ControlScreen;
import com.voidreclaimer.client.screen.FabricatorScreen;
import com.voidreclaimer.client.screen.GravityGeneratorScreen;
import com.voidreclaimer.client.screen.MonolithScreen;
import com.voidreclaimer.client.screen.ProbeScreen;
import com.voidreclaimer.client.screen.CarveWheelScreen;
import com.voidreclaimer.client.screen.DomeWheelScreen;
import com.voidreclaimer.client.screen.ReplicatorScreen;
import com.voidreclaimer.client.screen.RunnerScreen;
import com.voidreclaimer.client.screen.MarkingWheelScreen;
import com.voidreclaimer.client.screen.ShapeWheelScreen;
import com.voidreclaimer.client.screen.ShellPickerScreen;
import com.voidreclaimer.client.screen.RepairBayScreen;
import com.voidreclaimer.client.screen.StationAnchorScreen;
import com.voidreclaimer.client.screen.StationCoreScreen;
import com.voidreclaimer.client.screen.TargetLabelScreen;
import com.voidreclaimer.client.screen.VesselLogScreen;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.helper.RepairWork;
import com.voidreclaimer.core.CoreCharging;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorJob;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.fabricator.PayFrom;
import com.voidreclaimer.link.ShellRow;
import com.voidreclaimer.monolith.MonolithBlockEntity;
import com.voidreclaimer.monolith.MonolithMenu;
import com.voidreclaimer.network.ProbeChartPayload;
import com.voidreclaimer.network.ShellListPayload;
import com.voidreclaimer.probe.ProbeChart;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.probe.ProbeMenu;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.relic.Archives;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.station.AnchorRules;
import com.voidreclaimer.station.ArtificialMassBlock;
import com.voidreclaimer.station.ArtificialMassBlockEntity;
import com.voidreclaimer.station.ArtificialMassMenu;
import com.voidreclaimer.station.GravityGeneratorBlock;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.station.GravityGeneratorMenu;
import com.voidreclaimer.station.PagedChestMenu;
import com.voidreclaimer.station.StationAnchorMenu;
import com.voidreclaimer.station.RepairBayBlockEntity;
import com.voidreclaimer.station.RepairBayMenu;
import com.voidreclaimer.station.RepairBayView;
import com.voidreclaimer.station.StationCoreMenu;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /vrphoto screen NAME}: opens one of our screens with made-up numbers (i072) or one of vanilla's container screens ({@link VanillaScreens}), so its layout can be looked at, shot and sized
 * with no raised Monolith, no seat with shells and no scene to build first. The screens of the AI's own state (the Replicator and its tabs,
 * the Assembly view, the body inventory) show what the player really has instead: they need no block, and a made-up body would only hide
 * what the real one looks like. Client-only and a picture: a menu made here is not the
 * server's, and its container id stands above the 1 to 100 a server counts its menus by, so a click in it never reaches a real one (the
 * client leaves its own menu alone, and says so in the log). A screen's buttons that send an order, such as the Shell Picker's, still
 * send it, for a shell that does not exist, and the server turns it down as it does anything a client sends.
 */
public final class DebugScreens {
    /** Above anything a server hands out ({@code ServerPlayer.nextContainerCounter} wraps at 100). */
    static final int FAKE_ID = 126;
    /** The made-up core's name: as long as a core's name goes ({@code BackupCoreBlockEntity.MAX_NAME_LENGTH}), so the name box is as full as it gets. */
    static final String BACKUP_CORE_NAME = "Hadar Station Outer Core";
    /** Its charges, two of three: short of full, so the line that says why the bar is still shows when no light reaches it. */
    static final int BACKUP_CORE_CHARGES = 2;
    /** The sky light the "dark" and "sunlit" looks of the Backup Core give the screen to read. */
    static final int BACKUP_CORE_DARK_SKY = 0;
    static final int BACKUP_CORE_SUNLIT_SKY = 15;
    /**
     * What the player holds in the "poor" and "narrow" looks of the Backup Core, in place of the real body's: the first is short of the charge's price in its
     * first kind (a charge takes ten, it holds four) with room for more, the second holds all the room a pack tuned very small has (the config's capacity goes
     * down to one), five, less than the ten a charge takes of a kind, so no dust is enough.
     */
    static final BackupCoreScreen.Purse BACKUP_CORE_POOR = new BackupCoreScreen.Purse(DustData.of(4f, 25f, 0f, 0f), 200f);
    static final BackupCoreScreen.Purse BACKUP_CORE_NARROW = new BackupCoreScreen.Purse(DustData.of(5f, 5f, 0f, 0f), 5f);

    /** One look of a screen: the word after its name in {@code /vrphoto screen NAME STATE}, what it shows, and how it is made. */
    public record State(String name, String about, Function<Minecraft, Screen> make) {}

    /**
     * A screen that can be opened with made-up data: the name after {@code /vrphoto screen}, what it shows, and how it is made; and the looks
     * a word after the name asks for, the ones the plain picture does not show (a line that appears only when the block is dark or full).
     */
    public record Entry(String name, String about, Function<Minecraft, Screen> make, List<State> states) {
        public Entry(String name, String about, Function<Minecraft, Screen> make) {
            this(name, about, make, List.of());
        }
    }

    /** Our own screens, in the order the list says them. */
    public static final List<Entry> OWN = List.of(
            new Entry("shell_picker", "the Uplink Seat's list: eleven shells over two pages, ready, out of range, a wreck, an old copy and another dimension",
                    DebugScreens::shellPicker),
            new Entry("hop_picker", "the same list as the hop picker opens it from inside a shell: no order buttons, and only the shells ready to link to lit",
                    DebugScreens::hopPicker),
            new Entry("far_screens", "an alias of control: the far screens list's machines are the Control tab's REMOTE rows, where the Far Screens key opens",
                    mc -> control(mc, 0)),
            new Entry("control", "the terminal's Control tab: a named vessel's five blocks with a cut line (one named by its player, one ready but not on the far list), then eleven machines under REMOTE (ready, out of reach, not loaded, an unknown kind and another dimension); the named Gravity Generator picked, its detail pane with five state lines, the open button and its eight settings (a box in plane mode: a toggle, two choices and five numbers)",
                    mc -> control(mc, 0),
                    List.of(new State("no_readout", "the Artificial Mass picked: a block with no readout, its pane says so and has no open button",
                                    mc -> control(mc, 1)),
                            new State("not_loaded", "the Probe Launcher picked: not loaded, its pane says so", mc -> control(mc, 3)),
                            new State("point", "the generator in point mode: five settings, the shape greyed (a point's field is a sphere)",
                                    mc -> control(mc, 0, true)),
                            new State("anchor", "the Station Anchor picked: three state lines and its one setting, the Hold toggle", mc -> control(mc, 2)),
                            new State("unpicked", "nothing picked: the list fills the pane, past what fits, with a scroll bar", mc -> control(mc, -1)),
                            new State("drones", "a deck of three blocks and HELPER DRONES under it: your own ferry working from the named chest to the barrel, a LAN guest's miner not loaded (dim, its rock by its place), your collector blocked, and one more cut; then REMOTE",
                                    DebugScreens::controlDrones),
new State("empty", "not aboard a grid and no machine on the list: the not-aboard line, then the line that says how one joins it",
                                    mc -> new ControlScreen(List.of(remoteSection(List.of())), java.util.Set.of())),
                            new State("relay_grids", "not aboard, two grids your relays reach: \"VIA RELAY: Ore Barge\" with three rows and a cut line, a vessel not loaded named by its relay's place with \"Vessel not loaded\", then REMOTE",
                                    DebugScreens::relayGrids),
                            new State("spectator", "a spectator's tab: no section, the spectator line",
                                    mc -> new ControlScreen(List.of(), java.util.Set.of())),
                            new State("reading", "before the server's answer: \"Reading your network...\"", mc -> new ControlScreen(null, java.util.Set.of())))),
            new Entry("jump_list", "the jump list aboard a vessel: ten places over two pages, ready, out of range, not charged, in a pull, a Backup Core, another mod's kind",
                    mc -> jumpList(mc, false)),
            new Entry("jump_list_spooling", "that list while the vessel spools for Home: every row waits, and a Cancel button", mc -> jumpList(mc, true)),
            new Entry("target_label", "the strip a target contact's label is typed in, with a label of the most letters", mc -> new TargetLabelScreen(
                    "W".repeat(ContactTarget.LONGEST_LABEL), ContactTarget.LONGEST_LABEL, typed -> {})),
            new Entry("vessel_log", "a vessel's log with a name of the most letters and full numbers, its transponder off", mc -> new VesselLogScreen(
                    new com.voidreclaimer.network.VesselLogPayload(BlockPos.ZERO, "W".repeat(com.voidreclaimer.ship.identity.VesselRegister.NAME_LENGTH), false,
                            new com.voidreclaimer.network.VesselLogPayload.Log(98_765, 1_234, 123_456_789, 1_234, 567)))),
            new Entry("carve_wheel", "the Plate Carver's wheel: every brush, as the pieces it cuts, open until Esc with no key held", mc -> new CarveWheelScreen(false)),
            new Entry("dome_wheel", "the Dome Builder's wheel: every width, as its ribs, open until Esc with no key held", mc -> new DomeWheelScreen(false)),
            new Entry("marking_wheel", "the Marking's wheel: its kinds and the lines, open until Esc with no key held; the letters, its fullest ring, as a state",
                    mc -> new MarkingWheelScreen(false), List.of(new State("letters", "the 26 letters", mc -> new MarkingWheelScreen(com.voidreclaimer.api.hull.MarkingGroup.LETTERS)))),
            new Entry("shape_wheel", "the shape wheel with a Hull Plate: every shape a plate can go in as, open until Esc with no key held",
                    mc -> new ShapeWheelScreen(com.voidreclaimer.hull.PlateFamily.of(com.voidreclaimer.registry.ModBlocks.HULL.get(com.voidreclaimer.hull.HullGrade.STANDARD.name())), false)),
            new Entry("monolith", "the Data Monolith with full numbers, a tribute row and a Data Core in the archive, its archive line decoding", DebugScreens::monolith,
                    monolithStates()),
            new Entry("monolith_far", "that Monolith opened from afar: its tributes and archive, no body inventory", DebugScreens::monolithFar),
            new Entry("station_core", "the Station Core's chest on its last page: 512 slots over 19 pages, a long name and a closed slot that still holds something",
                    DebugScreens::stationCore),
            new Entry("station_anchor", "the Station Anchor holding, with a nine-digit reserve, a long name and a closed slot that still holds something",
                    mc -> stationAnchor(mc, DebugScreens.STATION_ANCHOR_NUMBERS), stationAnchorStates()),
            new Entry("gravity_generator", "a Gravity Generator with a box field at the largest size and full push strength", mc -> gravityGenerator(mc, true),
                    List.of(new State("off", "switched off by its own switch with a full buffer: the switch says Off, the strip a dim \"Switched off\"",
                            mc -> gravityGeneratorOff(mc)))),
            new Entry("gravity_sphere", "a Gravity Generator pulling to itself: a sphere, its shape button locked", mc -> gravityGenerator(mc, false)),
            new Entry("artificial_mass", "an Artificial Mass block at 65%, gravity here and the face it pulls toward", DebugScreens::artificialMass),
            new Entry("repair_bay", "a Repair Bay 24 x 12 x 32 holding a vessel with a long name, cut to the pane, and its copy",
                    mc -> repairBay(mc, RepairBayBlockEntity.Status.HOLDING, null, 1, bayWork(0, 0, 0, null)),
                    List.of(new State("working", "repairing the vessel it holds: what it put back and mended, its power bar draining",
                                    mc -> repairBay(mc, RepairBayBlockEntity.Status.WORKING, null, 1, bayWork(37, 112, 0, null))),
                            new State("short_power", "repairs wait for Forge Energy: a block's cost, its power bar near empty, in amber",
                                    mc -> repairBay(mc, RepairBayBlockEntity.Status.SHORT, null, 1, bayWork(37, 112, 450, null))),
                            new State("short_dust", "repairs wait for dust of a kind in a Dust Tank beside it",
                                    mc -> repairBay(mc, RepairBayBlockEntity.Status.SHORT, null, 1,
                                            bayWork(37, 112, 0, new RepairWork.Lack(true, VoidReclaimer.id("metallic"))))),
                            new State("short_block", "repairs wait for a block with a long name in storage, cut to the pane",
                                    mc -> repairBay(mc, RepairBayBlockEntity.Status.SHORT, null, 1,
                                            bayWork(37, 112, 0, new RepairWork.Lack(false, VoidReclaimer.id("quantum_receiver"))))),
                            new State("no_helm", "holding a vessel with no Helm: it cannot thrust out, so it says to press Let go",
                                    mc -> repairBay(mc, RepairBayBlockEntity.Status.HOLDING, null, 1, bayWork(0, 0, 0, null), true)),
                            new State("done", "repairs done: the vessel let go, free to fly out",
                                    mc -> repairBay(mc, RepairBayBlockEntity.Status.DONE, null, 1, bayWork(412, 1093, 0, null))),
                            new State("formed", "formed with no vessel inside: how to have one held", mc -> repairBay(mc, RepairBayBlockEntity.Status.FORMED, null, 0, bayWork(0, 0, 0, null))),
                            new State("too_fast", "a vessel inside moves too fast to be held: slow it down, in amber", mc -> repairBay(mc, RepairBayBlockEntity.Status.FORMED, null, 1, bayWork(0, 0, 0, null))),
                            new State("crowded", "three vessels inside: it holds none, in amber", mc -> repairBay(mc, RepairBayBlockEntity.Status.CROWDED, null, 3, bayWork(0, 0, 0, null))),
                            new State("let_go", "the vessel inside let go by its pilot's thrust", mc -> repairBay(mc, RepairBayBlockEntity.Status.LET_GO, null, 1, bayWork(0, 0, 0, null))),
                            new State("gap", "not formed: a gap ten million blocks out, its place whole in red, and how to close it",
                                    mc -> repairBay(mc, RepairBayBlockEntity.Status.OPEN, new BlockPos(-9_999_999, -2_032, 9_999_999), 0, bayWork(0, 0, 0, null))),
                            new State("nowhere", "not formed, with no box round it at all", mc -> repairBay(mc, RepairBayBlockEntity.Status.OPEN, null, 0, bayWork(0, 0, 0, null))),
                            new State("too_big", "not formed: the box past the config's largest side", mc -> repairBay(mc, RepairBayBlockEntity.Status.TOO_BIG, null, 0, bayWork(0, 0, 0, null))),
                            new State("unloaded", "formed, part of its frame not loaded: kept formed, holding nothing until it all loads", mc -> repairBay(mc, RepairBayBlockEntity.Status.UNLOADED, null, 0, bayWork(0, 0, 0, null))),
                            new State("on_ship", "built aboard a vessel: not formed", mc -> repairBay(mc, RepairBayBlockEntity.Status.ON_SHIP, null, 0, bayWork(0, 0, 0, null))))),
            new Entry("runner", "a Runner's pack, the first the body has fitted, else one with no filters and no home", DebugScreens::runner),
            new Entry("matter_extractor", "a Matter Extractor working in orbit at 42% of full output, two kinds of dust in its store and three stacks in its output",
                    mc -> matterExtractor(mc, false),
                    List.of(new State("full", "full: its four kinds of dust at their most and 704 items waiting, nine stacks out; more lines than its rows, so the last is cut",
                            mc -> matterExtractor(mc, true)))),
            new Entry("backup_core", "a Backup Core with the longest name, two of three charges and its sunlight bar at 60%", mc -> backupCore(mc, null),
                    List.of(new State("dark", "no sky light reaches it: the line that says why the bar is still", mc -> backupCore(mc, BACKUP_CORE_DARK_SKY)),
                            new State("sunlit", "full sky light on it: no such line", mc -> backupCore(mc, BACKUP_CORE_SUNLIT_SKY)),
                            new State("full", "all three charges held, the strip's sunlight bar full: \"Full: 3 of 3\", the line that says they are full, and Charge grey",
                                    mc -> backupCore(mc, BACKUP_CORE_SUNLIT_SKY, CoreCharging.MAX_CHARGES, null)),
                            new State("poor", "a charge the player cannot pay for, short of dust: the Needs more line",
                                    mc -> backupCore(mc, BACKUP_CORE_SUNLIT_SKY, BACKUP_CORE_CHARGES, BACKUP_CORE_POOR)),
                            new State("narrow", "a charge the player has no room to hold the dust for: the Needs room line, the longest the screen says",
                                    mc -> backupCore(mc, BACKUP_CORE_SUNLIT_SKY, BACKUP_CORE_CHARGES, BACKUP_CORE_NARROW)))),
            new Entry("probe", "a Probe Launcher ready to fire, at the world's far corner: a Relay, a casing, twelve coils and the widest aim its boxes take",
                    mc -> probe(mc, null, false),
                    probeStates()),
            new Entry("probe_map", "that Probe Launcher with its Map open: the reach as a ring and one mark of each kind", mc -> probe(mc, probeChart(), false)),
            new Entry("fabricator", "a Fabricator working through a full queue, the front job 60% done on Forge Energy, five stacks in its output and the recipe list the player has",
                    mc -> fabricator(mc, false, false, false),
                    List.of(new State("idle", "no job in the queue: the Idle line", mc -> fabricator(mc, false, true, false)),
                            new State("full", "a job done with no room for it: every output slot full and the strip's \"Done, but the output is full\"", mc -> fabricator(mc, false, false, true)))),
            new Entry("fabricator_grid", "that Fabricator on its Grid: an iron pickaxe laid out in the ghost cells, with what it makes and its Make and Clear buttons",
                    mc -> fabricator(mc, true, false, false),
                    List.of(new State("empty", "the Grid with nothing laid out: nine bare cells, nothing it makes, and the line that says how to begin",
                            mc -> fabricator(mc, true, false, false, List.of())))),
            new Entry("fabricator_far", "that Fabricator opened from afar: its output but no body slots, counted from its storage and its dust tanks, the Storage tab shown only",
                    DebugScreens::fabricatorFar,
                    List.of(new State("body_pay", "set to pay from the body, which from afar has nothing to pay with: right-click a recipe, and the tree panel says so in place of 'no saved pattern'",
                            mc -> fabricatorFar(mc, PayFrom.BODY)))),
            new Entry("replicator", "the Replicator on its first recipe tab, with the recipes, items and dust the player really has",
                    mc -> new ReplicatorScreen(ReplicatorScreen.Start.RECIPES)),
            new Entry("journal", "the Codex at its Journal tab, with the logs the player has really read", mc -> new ReplicatorScreen(ReplicatorScreen.Start.JOURNAL)),
            new Entry("codex", "the Codex where the player left it last", mc -> new ReplicatorScreen(ReplicatorScreen.Start.CODEX)),
            new Entry("body", "the Replicator's Body tab, with the body the player really has (body preset @s mech full gives a test player one)",
                    mc -> new ReplicatorScreen(ReplicatorScreen.Start.BODY)),
            new Entry("assembly", "the Assembly view of the body the player really has", mc -> new AssemblyScreen()),
            new Entry("body_inventory", "the body inventory, a survival player's inventory screen, with the slots the body locks", DebugScreens::bodyInventory),
            new Entry("hud_settings", "the HUD screen, with what the client config really hides and the HUD mode it is in; a press there changes them",
                    mc -> new HudSettingsScreen()));

    /** Every screen the command opens: ours, then vanilla's twins ({@link VanillaScreens}). */
    public static final List<Entry> ENTRIES = java.util.stream.Stream.concat(OWN.stream(), VanillaScreens.ENTRIES.stream()).toList();

    private DebugScreens() {}

    public static List<String> names() {
        return ENTRIES.stream().map(Entry::name).toList();
    }

    /** The words that screen takes after its name: none for most. */
    public static List<String> states(String name) {
        return ENTRIES.stream().filter(entry -> entry.name().equals(name)).flatMap(entry -> entry.states().stream()).map(State::name).toList();
    }

    /** Opens the named screen as its plain picture shows it. */
    public static void open(String name) {
        open(name, null);
    }

    /**
     * Opens the named screen on the next tick, after a chat screen has closed itself: a screen set inside the command would be shut with it.
     * With {@code state}, the look that word asks for ({@link Entry#states}).
     */
    public static void open(String name, @javax.annotation.Nullable String state) {
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (mc.player == null || mc.level == null) {
                say(mc, "Not in a world");
                return;
            }
            Optional<Entry> found = ENTRIES.stream().filter(entry -> entry.name().equals(name)).findFirst();
            if (found.isEmpty()) {
                say(mc, "No screen called " + name + ": " + String.join(", ", names()));
                return;
            }
            if (state == null) {
                TwinOptions.show(mc, found.get().make().apply(mc));
                return;
            }
            Optional<State> look = found.get().states().stream().filter(candidate -> candidate.name().equals(state)).findFirst();
            if (look.isEmpty()) {
                List<String> words = states(name);
                say(mc, words.isEmpty() ? name + " has no states, only its plain picture"
                        : "No state called " + state + " for " + name + ": " + String.join(", ", words));
                return;
            }
            TwinOptions.show(mc, look.get().make().apply(mc));
        });
    }

    /** Every name, with what it shows, in chat and the log. */
    public static void list() {
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            for (Entry entry : ENTRIES) {
                say(mc, entry.name() + ": " + entry.about());
                for (State state : entry.states()) {
                    say(mc, "    " + entry.name() + " " + state.name() + ": " + state.about());
                }
            }
        });
    }

    private static void say(Minecraft mc, String line) {
        mc.gui.getChat().addMessage(Component.literal(line));
        VoidReclaimer.LOGGER.info("[screen] {}", line);
    }

    /** Eleven rows, so the second page and its Next button show, one of each status, one in another dimension, and two helper drones, one with its battery. */
    static List<ShellRow> shellRows() {
        String here = "void_reclaimer:deep_space";
        String earth = "void_reclaimer:ruined_earth";
        List<ShellRow> rows = new ArrayList<>();
        rows.add(row(1, here, 42, ShellRow.READY, 0.92f));
        rows.add(row(2, here, 1840, ShellRow.READY, 0.35f));
        rows.add(row(3, here, 9120, ShellRow.OUT_OF_RANGE, 0f));
        rows.add(row(4, here, 310, ShellRow.WRECK, 0f));
        rows.add(row(5, here, 126500, ShellRow.OLD_COPY, 0f));
        rows.add(row(6, earth, -1, ShellRow.READY, 0.6f));
        rows.add(row(7, earth, -1, ShellRow.OUT_OF_RANGE, 0f));
        rows.add(new ShellRow(new UUID(0xD3B06L, 8), 8, here, 64, ShellRow.READY, 0.8f, true, 0.45f));
        // A drone the server hasn't loaded: no battery to show.
        rows.add(new ShellRow(new UUID(0xD3B06L, 9), 9, earth, -1, ShellRow.READY, 0.4f, true, ShellRow.NO_BATTERY));
        for (int number = 10; number <= 11; number++) {
            rows.add(row(number, here, number * 130, ShellRow.READY, 0.5f));
        }
        return rows;
    }

    private static ShellRow row(int number, String dimension, double distance, String status, float strength) {
        return new ShellRow(new UUID(0xD3B06L, number), number, dimension, distance, status, strength);
    }

    private static Screen shellPicker(Minecraft mc) {
        // No seat, so the picker does not close itself when the player is far from one.
        return new ShellPickerScreen(new ShellListPayload(Optional.empty(), shellRows()));
    }

    /** The Control tab's made-up REMOTE rows: every machine kind with a far screen, each status, a kind not known yet, one no mod here has, and Earth. */
    private static java.util.List<com.voidreclaimer.link.FarScreenRow> farRows() {
        var space = com.voidreclaimer.space.ModDimensions.DEEP_SPACE;
        var earth = com.voidreclaimer.earth.RuinedEarth.DIMENSION;
        java.util.List<com.voidreclaimer.link.FarScreenRow> rows = new java.util.ArrayList<>();
        rows.add(farRow(space, 1, "station_core", 1240, com.voidreclaimer.link.FarScreenRow.READY, 0.8f));
        rows.add(farRow(space, 2, "station_anchor", 3080, com.voidreclaimer.link.FarScreenRow.READY, 0.35f));
        rows.add(farRow(space, 3, "probe_launcher", 15400, com.voidreclaimer.link.FarScreenRow.OUT_OF_REACH, 0f));
        rows.add(farRow(space, 4, "gravity_generator", -1, com.voidreclaimer.link.FarScreenRow.NOT_LOADED, 0f));
        rows.add(farRow(space, 5, "artificial_mass", 126500, com.voidreclaimer.link.FarScreenRow.OUT_OF_REACH, 0f));
        rows.add(farRow(earth, 6, "data_monolith", -1, com.voidreclaimer.link.FarScreenRow.READY, 0.6f));
        rows.add(farRow(earth, 7, "fabricator", -1, com.voidreclaimer.link.FarScreenRow.OUT_OF_REACH, 0f));
        rows.add(farRow(space, 8, null, 905000, com.voidreclaimer.link.FarScreenRow.OUT_OF_REACH, 0f));
        rows.add(new com.voidreclaimer.link.FarScreenRow(net.minecraft.core.GlobalPos.of(space, new BlockPos(9_000, 80, 0)),
                Optional.of(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("gone_mod", "machine")), 9000, com.voidreclaimer.link.FarScreenRow.OUT_OF_REACH, 0f));
        for (int number = 10; number <= 11; number++) {
            rows.add(farRow(space, number, "fabricator", number * 130, com.voidreclaimer.link.FarScreenRow.READY, 0.5f));
        }
        return rows;
    }

    /**
     * The Control tab aboard a named ship: its blocks, three more cut, then the far list as REMOTE; the far list's ready rows open. The
     * ship's {@code picked}th row is picked (-1 none): the generator, named and with five state lines; the Artificial Mass with none.
     */
    private static Screen control(Minecraft mc, int picked) {
        return control(mc, picked, false);
    }

    /** A setting as a row carries it, its value's words already built. */
    private static com.voidreclaimer.network.ControlRowsPayload.Setting setting(String id, com.voidreclaimer.network.ControlRowsPayload.Kind kind,
            Component display, boolean active) {
        return new com.voidreclaimer.network.ControlRowsPayload.Setting(com.voidreclaimer.VoidReclaimer.id(id), kind, display, active);
    }

    /** The generator's settings as the server sends them: a box in plane mode (eight), or in point mode (five, the shape greyed). */
    private static List<com.voidreclaimer.network.ControlRowsPayload.Setting> generatorSettings(boolean point) {
        String key = "screen.void_reclaimer.gravity_generator.";
        java.util.List<com.voidreclaimer.network.ControlRowsPayload.Setting> settings = new java.util.ArrayList<>();
        settings.add(setting("gravity_generator/on", new com.voidreclaimer.network.ControlRowsPayload.Kind.Toggle(true),
                Component.translatable(key + "switch_on"), true));
        settings.add(setting("gravity_generator/mode", new com.voidreclaimer.network.ControlRowsPayload.Kind.Choice(List.of("point", "plane"), point ? 0 : 1),
                Component.translatable("control_setting.void_reclaimer.gravity_generator.mode." + (point ? "point" : "plane")), true));
        settings.add(setting("gravity_generator/shape", new com.voidreclaimer.network.ControlRowsPayload.Kind.Choice(List.of("sphere", "box"), 1),
                Component.translatable(key + "shape." + (point ? "sphere" : "box")), !point));
        settings.add(setting("gravity_generator/radius", new com.voidreclaimer.network.ControlRowsPayload.Kind.Slider(1, 32, 1, 8, 6),
                Component.translatable(key + "blocks", 6), true));
        settings.add(setting("gravity_generator/strength", new com.voidreclaimer.network.ControlRowsPayload.Kind.Slider(-1, 1, 0.1, 0.5, 0.8),
                Component.translatable(key + "percent", 80), true));
        if (!point) {
            int[] sides = {9, 9, 6};
            String[] names = {"width", "height", "depth"};
            for (int i = 0; i < 3; i++) {
                settings.add(setting("gravity_generator/" + names[i], new com.voidreclaimer.network.ControlRowsPayload.Kind.Slider(1, 32, 1, 8, sides[i]),
                        Component.translatable(key + "blocks", sides[i]), true));
            }
        }
        return settings;
    }

    private static Screen control(Minecraft mc, int picked, boolean point) {
        var space = com.voidreclaimer.space.ModDimensions.DEEP_SPACE;
        java.util.List<com.voidreclaimer.network.ControlRowsPayload.Row> ship = new java.util.ArrayList<>();
        var generator = farRow(space, 101, "gravity_generator", 4, com.voidreclaimer.link.FarScreenRow.READY, 1f);
        ship.add(com.voidreclaimer.network.ControlRowsPayload.Row.of(generator).withName("Deck Gravity")
                .withLines(List.of("Field: box, 9 x 9 x 6", "Pull: 0.80 g down", "Energy: 12,400 / 20,000 FE", "Use: 64 FE/t", "Switch: On"))
                .withSettings(generatorSettings(point)));
        ship.add(controlRow(farRow(space, 102, "artificial_mass", 7, com.voidreclaimer.link.FarScreenRow.READY, 1f)));
        var anchor = farRow(space, 103, "station_anchor", 12, com.voidreclaimer.link.FarScreenRow.READY, 1f);
        ship.add(com.voidreclaimer.network.ControlRowsPayload.Row.of(anchor).withLines(List.of("Holding", "Reserve: 2,400 / 3,000", "Cost: 2 a minute"))
                .withSettings(List.of(setting("station_anchor/hold", new com.voidreclaimer.network.ControlRowsPayload.Kind.Toggle(true),
                        Component.translatable("screen.void_reclaimer.gravity_generator.switch_on"), true))));
        ship.add(controlRow(farRow(space, 104, "probe_launcher", -1, com.voidreclaimer.link.FarScreenRow.NOT_LOADED, 0f)));
        ship.add(controlRow(farRow(space, 105, "fabricator", 9, com.voidreclaimer.link.FarScreenRow.OUT_OF_REACH, 0f)));
        var sections = List.of(new com.voidreclaimer.network.ControlRowsPayload.Section(com.voidreclaimer.api.control.GridInfo.SHIP,
                Optional.of("Test Deck"), ship, 3), remoteSection(farRows()));
        java.util.Set<net.minecraft.core.GlobalPos> openable = new java.util.HashSet<>();
        farRows().stream().filter(com.voidreclaimer.link.FarScreenRow::ready).forEach(row -> openable.add(row.place()));
        // The generator and the anchor are on the far list too; the Artificial Mass, ready, is not, so it never lights.
        openable.add(ship.get(0).place());
        openable.add(ship.get(2).place());
        return new ControlScreen(sections, openable, picked < 0 ? null : ship.get(picked).place());
    }

    /** The Control tab off any grid with two far grids (grid-relays): a loaded ship's, cut, and one whose ship is not loaded. */
    private static Screen relayGrids(Minecraft mc) {
        var space = com.voidreclaimer.space.ModDimensions.DEEP_SPACE;
        java.util.List<com.voidreclaimer.network.ControlRowsPayload.Row> barge = List.of(
                controlRow(farRow(space, 201, "fabricator", 620, com.voidreclaimer.link.FarScreenRow.READY, 0.6f)),
                controlRow(farRow(space, 202, "gravity_generator", 624, com.voidreclaimer.link.FarScreenRow.READY, 0.6f)),
                controlRow(farRow(space, 203, "artificial_mass", 631, com.voidreclaimer.link.FarScreenRow.OUT_OF_REACH, 0f)));
        var sections = List.of(
                new com.voidreclaimer.network.ControlRowsPayload.Section(com.voidreclaimer.network.ControlRowsPayload.RELAY_GRID, Optional.of("Ore Barge"), barge, 41),
                new com.voidreclaimer.network.ControlRowsPayload.Section(com.voidreclaimer.network.ControlRowsPayload.RELAY_GRID_UNLOADED,
                        Optional.of("1840, 96, -1215"), List.of(), 0),
                remoteSection(farRows().subList(0, 3)));
        return new ControlScreen(sections, java.util.Set.of());
    }

    /** The Control tab on a deck with three blocks and four drones linked to it, one cut ({@code /vrphoto screen control drones}). */
    private static Screen controlDrones(Minecraft mc) {
        var space = com.voidreclaimer.space.ModDimensions.DEEP_SPACE;
        BlockPos chest = new BlockPos(10, 80, 4);
        BlockPos barrel = new BlockPos(14, 80, 4);
        java.util.List<com.voidreclaimer.network.ControlRowsPayload.Row> deck = new java.util.ArrayList<>();
        deck.add(com.voidreclaimer.network.ControlRowsPayload.Row.of(net.minecraft.core.GlobalPos.of(space, chest),
                Optional.of(net.minecraft.resources.ResourceLocation.withDefaultNamespace("chest")), 5, com.voidreclaimer.link.FarScreenRow.READY, 1f)
                .withName("Ore In"));
        deck.add(com.voidreclaimer.network.ControlRowsPayload.Row.of(net.minecraft.core.GlobalPos.of(space, barrel),
                Optional.of(net.minecraft.resources.ResourceLocation.withDefaultNamespace("barrel")), 7, com.voidreclaimer.link.FarScreenRow.READY, 1f));
        deck.add(controlRow(farRow(space, 102, "artificial_mass", 7, com.voidreclaimer.link.FarScreenRow.READY, 1f)));
        Optional<String> self = Optional.ofNullable(mc.player).map(player -> player.getGameProfile().getName());
        var drones = new com.voidreclaimer.network.GridDronesPayload(List.of(
                new com.voidreclaimer.network.GridDronesPayload.Drone(new java.util.UUID(0, 1), self, net.minecraft.core.GlobalPos.of(space, new BlockPos(12, 81, 4)),
                        3, "working", "world", 1f, List.of(new com.voidreclaimer.network.GridDronesPayload.Link("source", chest, true),
                                new com.voidreclaimer.network.GridDronesPayload.Link("destination", barrel, true))),
                new com.voidreclaimer.network.GridDronesPayload.Drone(new java.util.UUID(0, 2), self, net.minecraft.core.GlobalPos.of(space, new BlockPos(9, 82, 2)),
                        6, "blocked", "world", 0.9f, List.of(new com.voidreclaimer.network.GridDronesPayload.Link("collect", new BlockPos(9, 90, 0), false),
                                new com.voidreclaimer.network.GridDronesPayload.Link("destination", chest, true))),
                new com.voidreclaimer.network.GridDronesPayload.Drone(new java.util.UUID(0, 3), Optional.of("Alex"),
                        net.minecraft.core.GlobalPos.of(space, new BlockPos(2400, 64, -1800)), -1, com.voidreclaimer.network.GridDronesPayload.NOT_LOADED, "", -1f,
                        List.of(new com.voidreclaimer.network.GridDronesPayload.Link("mine", new BlockPos(2410, 60, -1790), false),
                                new com.voidreclaimer.network.GridDronesPayload.Link("destination", barrel, true)))), 1);
        var sections = List.of(new com.voidreclaimer.network.ControlRowsPayload.Section(com.voidreclaimer.api.control.GridInfo.STATION,
                Optional.of("Ore Deck"), deck, 0), remoteSection(farRows().subList(0, 3)));
        return new ControlScreen(sections, java.util.Set.of(), null, drones);
    }

    private static com.voidreclaimer.network.ControlRowsPayload.Section remoteSection(java.util.List<com.voidreclaimer.link.FarScreenRow> rows) {
        return new com.voidreclaimer.network.ControlRowsPayload.Section(com.voidreclaimer.network.ControlRowsPayload.REMOTE, Optional.empty(),
                rows.stream().map(DebugScreens::controlRow).toList(), 0);
    }

    private static com.voidreclaimer.network.ControlRowsPayload.Row controlRow(com.voidreclaimer.link.FarScreenRow row) {
        return com.voidreclaimer.network.ControlRowsPayload.Row.of(row);
    }

    private static Screen jumpList(Minecraft mc, boolean spooling) {
        java.util.List<com.voidreclaimer.ship.jump.JumpList.Row> rows = new java.util.ArrayList<>();
        String mark = com.voidreclaimer.ship.jump.JumpList.MARK;
        String ready = spooling ? "spooling" : "";
        rows.add(new com.voidreclaimer.ship.jump.JumpList.Row("Home", mark, 1240, 124_000, ready));
        rows.add(new com.voidreclaimer.ship.jump.JumpList.Row("Asteroid field 7", mark, 8_350, 835_000, ready));
        rows.add(new com.voidreclaimer.ship.jump.JumpList.Row("Beyond the rim", mark, 100_000_000, Long.MAX_VALUE / 4, "too_far"));
        rows.add(new com.voidreclaimer.ship.jump.JumpList.Row("Hadar Station", "void_reclaimer:station", 52_300, 5_230_000, "not_charged"));
        rows.add(new com.voidreclaimer.ship.jump.JumpList.Row("Relay 3", "void_reclaimer:relay", 2_900, 290_000, ready));
        rows.add(new com.voidreclaimer.ship.jump.JumpList.Row("Near the dark", mark, 4_100, 410_000, "target_in_pull"));
        rows.add(new com.voidreclaimer.ship.jump.JumpList.Row(BACKUP_CORE_NAME, com.voidreclaimer.ship.jump.JumpList.BACKUP_CORE.toString(), 610, 61_000, ready));
        rows.add(new com.voidreclaimer.ship.jump.JumpList.Row("Ruined Earth gate", mark, 3_000, 300_000, "other_dimension"));
        rows.add(new com.voidreclaimer.ship.jump.JumpList.Row("Old wreck", "some_mod:wreck", 990, 99_000, ready));
        rows.add(new com.voidreclaimer.ship.jump.JumpList.Row("Last mark", mark, 12_000, 1_200_000, ready));
        if (!spooling) {
            // The two jumps that ask first, one before its question and one after it.
            rows.add(2, new com.voidreclaimer.ship.jump.JumpList.Row("Roped to a rock", mark, 5_120, 512_000, "ask_tied"));
            rows.add(3, new com.voidreclaimer.ship.jump.JumpList.Row("Station in tow", mark, 6_300, 2_630_000, "ask_station_again"));
        }
        return new JumpListScreen(new com.voidreclaimer.network.JumpListPayload(rows, true,
                new com.voidreclaimer.ship.jump.JumpDrives.Pool(2, 1_850_000, 4_000_000), spooling ? "Home" : "", spooling ? 140 : 0, java.util.Optional.empty()));
    }

    private static com.voidreclaimer.link.FarScreenRow farRow(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension, int number,
            @javax.annotation.Nullable String kind, double distance, String status, float strength) {
        return new com.voidreclaimer.link.FarScreenRow(net.minecraft.core.GlobalPos.of(dimension, new BlockPos(number * 1000, 80, -number * 500)),
                Optional.ofNullable(kind).map(com.voidreclaimer.VoidReclaimer::id), distance, status, strength);
    }

    private static Screen hopPicker(Minecraft mc) {
        return new ShellPickerScreen(new ShellListPayload(Optional.empty(), shellRows(), true));
    }

    /** The numbers of a Monolith as the menu's client side holds them, with the widest text each line can say. */
    static final int[][] MONOLITH_NUMBERS = {
            {MonolithMenu.POWER, 100}, {MonolithMenu.TRUST, 100}, {MonolithMenu.HOUSES, 12}, {MonolithMenu.HOUSES_ALLOWED, 16},
            {MonolithMenu.VILLAGERS, 24}, {MonolithMenu.SHIELD_READY, 1}, {MonolithMenu.ARCHIVE_PERCENT, 100},
            {MonolithMenu.ARCHIVE_STATE, Archives.State.DECODING.ordinal()}, {MonolithMenu.LOGS_READ, 12}, {MonolithMenu.LOGS_ALL, 24},
            {MonolithMenu.SHARDS, 12}, {MonolithMenu.LIT, 1}};

    private static Screen monolith(Minecraft mc) {
        return monolith(mc, atOrigin(), MONOLITH_NUMBERS);
    }

    /** The archive line says one thing for each state the archive can be in: a look for every one, named as the state is. */
    private static List<State> monolithStates() {
        List<State> states = new ArrayList<>();
        for (Archives.State archive : Archives.State.values()) {
            states.add(new State(archive.name().toLowerCase(java.util.Locale.ROOT), "the archive line when the archive is " + archive.name().toLowerCase(java.util.Locale.ROOT),
                    mc -> monolith(mc, atOrigin(), monolithNumbers(archive))));
        }
        return states;
    }

    /** The shards the "needs shards" look holds: short of a log's worth on any config (a log takes at least one more), where the plain picture holds twelve. */
    static final int SHARDS_SHORT = 0;

    /** The Monolith's numbers with the archive in {@code archive}; with too few shards to decode when that is the state ("0 of 4 shards", not "12 of 4"). */
    static int[][] monolithNumbers(Archives.State archive) {
        int[][] numbers = with(MONOLITH_NUMBERS, MonolithMenu.ARCHIVE_STATE, archive.ordinal());
        if (archive == Archives.State.DARK) {
            // Dark: no power, so not lit, and the strip says so.
            return with(with(numbers, MonolithMenu.LIT, 0), MonolithMenu.POWER, 0);
        }
        return archive == Archives.State.NEEDS_SHARDS ? with(numbers, MonolithMenu.SHARDS, SHARDS_SHORT) : numbers;
    }

    /** That Monolith opened from afar: its tributes and archive, and no body inventory. */
    private static Screen monolithFar(Minecraft mc) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeBlockPos(BlockPos.ZERO);
        buffer.writeBoolean(true);
        return monolith(mc, buffer, MONOLITH_NUMBERS);
    }

    private static Screen monolith(Minecraft mc, FriendlyByteBuf placed, int[][] numbers) {
        MonolithMenu menu = new MonolithMenu(FAKE_ID, mc.player.getInventory(), placed);
        setNumbers(menu, numbers);
        ItemStack[] tributes = {new ItemStack(Items.EMERALD, 64), new ItemStack(ModItems.DATA_SHARD.get(), 12), new ItemStack(Items.BREAD, 16),
                new ItemStack(Items.IRON_INGOT, 32), new ItemStack(Items.WHEAT, 3)};
        for (int slot = 0; slot < tributes.length && slot < MonolithBlockEntity.SLOTS; slot++) {
            menu.getSlot(slot).set(tributes[slot]);
        }
        menu.getSlot(menu.slots.size() - 1).set(new ItemStack(ModItems.DATA_CORE.get()));
        return new MonolithScreen(menu, mc.player.getInventory(), ModBlocks.DATA_MONOLITH.get().getName());
    }

    /** A station's name long enough to be cut: the screens fit a player's own name to the room beside their buttons. */
    private static final String STATION_NAME = "Hadar Deep Orbital Foundry Complex";
    /** The widest a chest can grow: a Core's 512 slots (the config's largest) on 19 pages of 27, the last page open for 26 of them. */
    static final int CORE_SLOTS = 512;
    /** An Anchor's reserve and capacity: the config lets the capacity reach nine digits, which is what the line has to carry. */
    static final int ANCHOR_RESERVE = 98_765_432;
    static final int ANCHOR_CAPACITY = 100_000_000;
    static final int ANCHOR_SLOTS = 128;
    static final int ANCHOR_UPKEEP = 1234;
    static final int ANCHOR_MAX_BLOCKS = 4096;

    /** A Core's numbers as its menu's client side holds them: the chest on the last page. */
    static final int[][] STATION_CORE_NUMBERS = {
            {PagedChestMenu.PAGE, PagedChestMenu.pages(CORE_SLOTS, 0) - 1}, {PagedChestMenu.OPEN, CORE_SLOTS},
            {PagedChestMenu.PAGES, PagedChestMenu.pages(CORE_SLOTS, 0)}};

    /** An Anchor's: the same paging for its own chest, then the reserve, what it is doing and its switch. Two halves for what is over 16 bits. */
    static final int[][] STATION_ANCHOR_NUMBERS = {
            {PagedChestMenu.PAGE, PagedChestMenu.pages(ANCHOR_SLOTS, 0) - 1}, {PagedChestMenu.OPEN, ANCHOR_SLOTS},
            {PagedChestMenu.PAGES, PagedChestMenu.pages(ANCHOR_SLOTS, 0)},
            {StationAnchorMenu.RESERVE_LOW, StationAnchorMenu.low(ANCHOR_RESERVE)}, {StationAnchorMenu.RESERVE_HIGH, StationAnchorMenu.high(ANCHOR_RESERVE)},
            {StationAnchorMenu.CAPACITY_LOW, StationAnchorMenu.low(ANCHOR_CAPACITY)}, {StationAnchorMenu.CAPACITY_HIGH, StationAnchorMenu.high(ANCHOR_CAPACITY)},
            {StationAnchorMenu.UPKEEP, ANCHOR_UPKEEP}, {StationAnchorMenu.STATE, AnchorRules.HOLDING},
            {StationAnchorMenu.MAX_LOW, StationAnchorMenu.low(ANCHOR_MAX_BLOCKS)}, {StationAnchorMenu.MAX_HIGH, StationAnchorMenu.high(ANCHOR_MAX_BLOCKS)},
            {StationAnchorMenu.SWITCH, 1}, {StationAnchorMenu.LOW_SHARE, StationAnchorMenu.thousandths(0.25)},
            {StationAnchorMenu.HOLD_COST, 0}};

    /** {@code numbers} with the data slot {@code slot} given {@code value}: a look that changes one number leaves the rest of the picture as it is. */
    static int[][] with(int[][] numbers, int slot, int value) {
        int[][] changed = new int[numbers.length][];
        boolean found = false;
        for (int i = 0; i < numbers.length; i++) {
            found |= numbers[i][0] == slot;
            changed[i] = numbers[i][0] == slot ? new int[] {slot, value} : numbers[i];
        }
        if (!found) {
            throw new IllegalArgumentException("data slot " + slot + " is not one the picture sets");
        }
        return changed;
    }

    private static void setNumbers(AbstractContainerMenu menu, int[][] numbers) {
        for (int[] number : numbers) {
            menu.setData(number[0], number[1]);
        }
    }

    /** Some stacks into the chest's first {@code count} slots, so the slot frames show with things in them, and one into {@code closed}, a closed slot (none for -1). */
    private static void stock(PagedChestMenu menu, int count, int closed) {
        ItemStack[] pool = {new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.COPPER_INGOT, 48), new ItemStack(Items.REDSTONE, 37),
                new ItemStack(ModItems.DATA_SHARD.get(), 12), new ItemStack(Items.OAK_LOG, 7), new ItemStack(Items.BREAD, 1)};
        for (int slot = 0; slot < count; slot++) {
            menu.getSlot(slot).set(pool[slot % pool.length].copy());
        }
        if (closed >= 0) {
            menu.getSlot(closed).set(new ItemStack(Items.GOLD_INGOT, 5));
        }
    }

    private static Screen stationCore(Minecraft mc) {
        StationCoreMenu menu = new StationCoreMenu(FAKE_ID, mc.player.getInventory(), atOrigin());
        setNumbers(menu, STATION_CORE_NUMBERS);
        // The last page of 512: 26 slots open, the 27th closed.
        stock(menu, 14, PagedChestMenu.PAGE_SLOTS - 1);
        return new StationCoreScreen(menu, mc.player.getInventory(), Component.literal(STATION_NAME));
    }

    private static Screen stationAnchor(Minecraft mc, int[][] numbers) {
        StationAnchorMenu menu = new StationAnchorMenu(FAKE_ID, mc.player.getInventory(), atOrigin());
        setNumbers(menu, numbers);
        // The last page of 128: 20 slots open, the rest closed; a chest of one page holds a few things in its open slots.
        boolean paged = java.util.Arrays.stream(numbers).anyMatch(number -> number[0] == PagedChestMenu.PAGES && number[1] > 1);
        stock(menu, paged ? 10 : 3, paged ? 22 : -1);
        return new StationAnchorScreen(menu, mc.player.getInventory(), Component.literal(STATION_NAME));
    }

    /**
     * The Anchor's other looks (the UI redo's machine standard, {@code ui-station-anchor}): each strip it can show, and a new Anchor's
     * chest of one page, where the page buttons are gone.
     */
    private static List<State> stationAnchorStates() {
        return List.of(
                new State("low", "holding with a tenth of its reserve: the strip's ▲ and the bar amber, under the share the server warns at",
                        mc -> stationAnchor(mc, anchorNumbers(AnchorRules.HOLDING, ANCHOR_CAPACITY / 10, 1))),
                new State("empty", "its reserve empty: ■ in red, \"No charge: drifting\"", mc -> stationAnchor(mc, anchorNumbers(AnchorRules.EMPTY, 0, 1))),
                new State("off", "switched off: a dim ■, and the upkeep holding would cost", mc -> stationAnchor(mc, anchorNumbers(AnchorRules.SWITCHED_OFF, ANCHOR_RESERVE, 0))),
                new State("not_its_station", "aboard a vessel that is not its station: ▲, \"Not its station\"",
                        mc -> stationAnchor(mc, anchorNumbers(AnchorRules.NOT_ITS_STATION, ANCHOR_RESERVE, 1))),
                new State("unassembled", "not a station yet: a dim ■", mc -> stationAnchor(mc, anchorNumbers(AnchorRules.NOT_A_STATION, ANCHOR_RESERVE, 1))),
                new State("small", "a new Anchor's chest: five slots on one page, no page buttons", mc -> stationAnchor(mc, smallAnchorNumbers())));
    }

    /** The Anchor's numbers in {@code state}, with {@code reserve} FE and its switch at {@code hold}. */
    static int[][] anchorNumbers(int state, int reserve, int hold) {
        int[][] numbers = with(STATION_ANCHOR_NUMBERS, StationAnchorMenu.STATE, state);
        numbers = with(numbers, StationAnchorMenu.RESERVE_LOW, StationAnchorMenu.low(reserve));
        numbers = with(numbers, StationAnchorMenu.RESERVE_HIGH, StationAnchorMenu.high(reserve));
        return with(numbers, StationAnchorMenu.SWITCH, hold);
    }

    /** The open slots of a new Anchor's chest, as its look shows them. */
    static final int SMALL_ANCHOR_SLOTS = 5;

    /** The Anchor holding with a chest of {@link #SMALL_ANCHOR_SLOTS} on one page. */
    static int[][] smallAnchorNumbers() {
        int[][] numbers = with(STATION_ANCHOR_NUMBERS, PagedChestMenu.PAGE, 0);
        numbers = with(numbers, PagedChestMenu.OPEN, SMALL_ANCHOR_SLOTS);
        return with(numbers, PagedChestMenu.PAGES, PagedChestMenu.pages(SMALL_ANCHOR_SLOTS, 0));
    }

    /** The box generator switched off by its own switch, dark with a full buffer and no signal. */
    private static Screen gravityGeneratorOff(Minecraft mc) {
        GravityGeneratorBlockEntity generator = new GravityGeneratorBlockEntity(BlockPos.ZERO,
                ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState().setValue(GravityGeneratorBlock.LIT, false));
        generator.setOn(false);
        generator.energy().receiveEnergy(generator.energyCapacity(), false);
        GravityGeneratorMenu menu = new GravityGeneratorMenu(FAKE_ID, mc.player.getInventory(), atOrigin());
        return GravityGeneratorScreen.picture(menu, mc.player.getInventory(), ModBlocks.GRAVITY_GENERATOR.get().getName(), generator);
    }

    /** A generator that stands in no world, set the way the picture wants it: the screen is shown it in place of one at the menu's place. */
    private static Screen gravityGenerator(Minecraft mc, boolean box) {
        GravityGeneratorBlockEntity generator = new GravityGeneratorBlockEntity(BlockPos.ZERO,
                ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState().setValue(GravityGeneratorBlock.LIT, true));
        generator.setMode(box ? GravityMode.PLANE : GravityMode.POINT);
        generator.setBoxShape(box);
        int largest = GravityGeneratorBlockEntity.maxRadius();
        generator.setBox(largest, largest, largest);
        generator.setRadius(largest);
        generator.setStrength(-1.0);
        generator.energy().receiveEnergy(generator.energyCapacity(), false);
        GravityGeneratorMenu menu = new GravityGeneratorMenu(FAKE_ID, mc.player.getInventory(), atOrigin());
        return GravityGeneratorScreen.picture(menu, mc.player.getInventory(), ModBlocks.GRAVITY_GENERATOR.get().getName(), generator);
    }

    /**
     * Where the made-up core stands: the origin, a fixed place (the owner's answer of 2026-11-12), as the Artificial Mass picture's block does, so the picture
     * is the same wherever the player is. The sky light its "dark" line explains is that place's, which may not be loaded and so reads dark whatever the light is.
     */
    static final BlockPos BACKUP_CORE_AT = BlockPos.ZERO;

    /**
     * A core as the server would send it, standing at {@link #BACKUP_CORE_AT}. With {@code skyLight} the screen reads that light in place of the
     * place's own, which may not be loaded and so reads dark whatever it is.
     */
    private static Screen backupCore(Minecraft mc, @javax.annotation.Nullable Integer skyLight) {
        return backupCore(mc, skyLight, BACKUP_CORE_CHARGES, null);
    }

    /** As above with {@code charges} held, and the dust the player holds read from {@code purse} when it is not null, not from the body. */
    private static Screen backupCore(Minecraft mc, @javax.annotation.Nullable Integer skyLight, int charges, @javax.annotation.Nullable BackupCoreScreen.Purse purse) {
        BackupCoreBlockEntity core = new BackupCoreBlockEntity(BACKUP_CORE_AT, ModBlocks.BACKUP_CORE.get().defaultBlockState());
        core.setName(BACKUP_CORE_NAME);
        core.setCharges(charges);
        // The sunlight progress has no setter: it reaches a client in the update tag, as the server sends it.
        HolderLookup.Provider registries = mc.level.registryAccess();
        CompoundTag tag = core.saveCustomOnly(registries);
        tag.putInt("sun_progress", charges >= CoreCharging.MAX_CHARGES ? 0 : backupCoreSunProgress(Config.CORE_SUN_TICKS.get()));
        core.loadWithComponents(tag, registries);
        return BackupCoreScreen.picture(core, skyLight, purse);
    }

    /** Three fifths of the way to a core's next charge. The progress counts light-ticks: a full charge is the config's ticks times full sky light. */
    static int backupCoreSunProgress(int ticksPerCharge) {
        return (int) ((long) ticksPerCharge * CoreCharging.FULL_SKY_LIGHT * 3 / 5);
    }

    /** The most a launcher fires on the default config: 250 blocks with no coils, and 500 more for each of its twelve. */
    static final int PROBE_RANGE = 250 + ProbeLauncherBlockEntity.COIL_SLOTS * 500;
    /** Where the made-up launcher stands, near the world's far corner, so every coordinate on its screen and its map has the most characters it can. */
    static final BlockPos PROBE_AT = new BlockPos(-29_995_000, 319, 29_995_000);
    /** Its aim: the widest the boxes take, a minus sign and eight digits, and 5,098 blocks off, inside the reach. */
    static final BlockPos PROBE_AIM = new BlockPos(-29_999_999, 319, 29_996_000);
    /** A launcher's numbers as its menu's client side holds them: ready to fire, each line as wide as it goes. A data slot carries 16 bits, so none is over 32,767. */
    static final int[][] PROBE_NUMBERS = {
            {ProbeMenu.ENERGY_PERCENT, 100}, {ProbeMenu.SPEED, 256}, {ProbeMenu.RANGE, PROBE_RANGE}, {ProbeMenu.STATUS, 0},
            {ProbeMenu.FLIGHT_SECONDS, Short.MAX_VALUE}, {ProbeMenu.BLIND, 0}, {ProbeMenu.COMPASS, 359}, {ProbeMenu.ELEVATION, -90}};
    /** The map's marks as east and south of the launcher, and their kind: one of each, all inside the ring. */
    static final int[][] PROBE_MARKS = {
            {3000, -2200, ProbeChart.RELAY_LIT}, {-4200, 1500, ProbeChart.RELAY_DARK}, {-1800, -3900, ProbeChart.SHELL}, {900, 2400, ProbeChart.WRECK}};

    /** The launcher's menu on the client, with the payload and casing in and every coil, over the player's own slots. */
    private static ProbeMenu probeMenu(Minecraft mc, int[][] numbers) {
        ProbeMenu menu = new ProbeMenu(FAKE_ID, mc.player.getInventory(), atOrigin());
        setNumbers(menu, numbers);
        menu.getSlot(ProbeMenu.PAYLOAD_SLOT).set(new ItemStack(ModItems.RELAY.get()));
        menu.getSlot(ProbeMenu.CASING_SLOT).set(new ItemStack(ModItems.PROBE_CASING.get()));
        for (int coil = 0; coil < ProbeLauncherBlockEntity.COIL_SLOTS; coil++) {
            menu.getSlot(ProbeMenu.COILS_START + coil).set(new ItemStack(ModItems.LAUNCHER_COIL.get()));
        }
        return menu;
    }

    /** One look for each reason the launcher's status line gives for not firing, named as the block names it ({@code WHY_NOT}), then the Blind one. */
    private static List<State> probeStates() {
        List<State> states = new ArrayList<>();
        states.add(new State("blind", "the same launcher set to Blind: a heading and an elevation in place of the three aim boxes", mc -> probe(mc, null, true)));
        for (String reason : ProbeLauncherBlockEntity.WHY_NOT) {
            states.add(new State(reason, "its status line saying why it will not fire: " + reason.replace('_', ' '),
                    mc -> probe(mc, null, probeMenu(mc, probeNumbersFor(reason)))));
        }
        return states;
    }

    /** The launcher's numbers when it will not fire for {@code reason}, one of {@code WHY_NOT}: the plain picture's with only the status changed (0 is "ready"). */
    static int[][] probeNumbersFor(String reason) {
        int index = ProbeLauncherBlockEntity.WHY_NOT.indexOf(reason);
        if (index < 0) {
            throw new IllegalArgumentException("not a reason a launcher gives: " + reason);
        }
        return with(PROBE_NUMBERS, ProbeMenu.STATUS, index + 1);
    }

    /** The launcher's numbers as they are with its Blind switch {@code blind}: the three aim boxes give way to a heading and an elevation. */
    static int[][] probeNumbers(boolean blind) {
        return with(PROBE_NUMBERS, ProbeMenu.BLIND, blind ? 1 : 0);
    }

    /** What the server answers to the Map button: where the launcher is, and the marks round it as x, z and kind. */
    static ProbeChartPayload probeChart() {
        List<ProbeChart.Point> marks = new ArrayList<>();
        for (int[] mark : PROBE_MARKS) {
            marks.add(new ProbeChart.Point(PROBE_AT.getX() + mark[0], PROBE_AT.getZ() + mark[1], mark[2]));
        }
        return ProbeChartPayload.of(Vec3.atCenterOf(PROBE_AT), marks);
    }

    /** The launcher's screen over the made-up menu, with the map open when {@code chart} is given. */
    private static Screen probe(Minecraft mc, ProbeChartPayload chart, boolean blind) {
        return probe(mc, chart, probeMenu(mc, blind ? probeNumbers(true) : PROBE_NUMBERS));
    }

    private static Screen probe(Minecraft mc, ProbeChartPayload chart, ProbeMenu menu) {
        return ProbeScreen.picture(menu, mc.player.getInventory(), ModBlocks.PROBE_LAUNCHER.get().getName(), PROBE_AIM, chart);
    }

    /** A Fabricator's numbers as its menu's client side holds them: the front job 60% done and working on Forge Energy, with room in the output. */
    static final int FABRICATOR_PROGRESS = 36;
    static final int FABRICATOR_TOTAL = 60;

    /** A full queue: a job for every place the config gives the Fabricator, and never more than the nine cells its screen draws ("Queue 8/8", not 9/8). */
    static int fabricatorJobCount(int queueSize) {
        return Math.max(0, Math.min(queueSize, FabricatorScreen.QUEUE_CELLS));
    }
    static final int[][] FABRICATOR_NUMBERS = {{FabricatorMenu.PROGRESS, FABRICATOR_PROGRESS}, {FabricatorMenu.TOTAL, FABRICATOR_TOTAL},
            {FabricatorMenu.WAITING, 0}, {FabricatorMenu.POWERED, 1}};

    /** The made-up queue, full, with the counts a cell's corner number has to fit; the front job is the one at work. */
    private static List<FabricatorJob> fabricatorJobs() {
        ItemStack[] made = {new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.PISTON, 2), new ItemStack(Items.BREAD, 3), new ItemStack(Items.GLASS_PANE, 16),
                new ItemStack(Items.LEVER), new ItemStack(Items.CHEST, 4), new ItemStack(Items.TORCH, 64), new ItemStack(Items.REPEATER), new ItemStack(Items.RAIL, 16)};
        List<FabricatorJob> jobs = new ArrayList<>();
        for (int cell = 0; cell < fabricatorJobCount(Config.FABRICATOR_QUEUE.get()); cell++) {
            jobs.add(new FabricatorJob(VoidReclaimer.id("picture_" + cell), List.of(made[cell % made.length]), List.of(), Optional.empty(), DustCost.NONE,
                    cell == 0 ? FABRICATOR_PROGRESS : 0, FABRICATOR_TOTAL, List.of(), List.of()));
        }
        return jobs;
    }

    /** An iron pickaxe laid out in the ghost cells: three ingots over two sticks. */
    private static List<ItemStack> fabricatorPattern() {
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        ItemStack stick = new ItemStack(Items.STICK);
        return List.of(iron, iron, iron, ItemStack.EMPTY, stick, ItemStack.EMPTY, ItemStack.EMPTY, stick, ItemStack.EMPTY);
    }

    /**
     * The Fabricator's numbers for what its status strip says: working through the queue (the plain picture), an empty queue ({@code idle}: no job
     * part done) or a job with no room for its output ({@code full}: waiting).
     */
    static int[][] fabricatorNumbers(boolean idle, boolean full) {
        int[][] numbers = idle ? with(with(FABRICATOR_NUMBERS, FabricatorMenu.PROGRESS, 0), FabricatorMenu.TOTAL, 0) : FABRICATOR_NUMBERS;
        return full ? with(numbers, FabricatorMenu.WAITING, 1) : numbers;
    }

    /** The Fabricator over its made-up menu: five stacks in the output (every slot when it is full), a full queue (none when it is idle) and a pickaxe laid out, on its Grid or on its list. */
    private static Screen fabricator(Minecraft mc, boolean grid, boolean idle, boolean full) {
        return fabricator(mc, grid, idle, full, fabricatorPattern());
    }

    /** As above with {@code pattern} laid out on the Grid in place of the pickaxe. */
    private static Screen fabricator(Minecraft mc, boolean grid, boolean idle, boolean full, List<ItemStack> pattern) {
        FabricatorMenu menu = new FabricatorMenu(FAKE_ID, mc.player.getInventory(), atOrigin());
        setNumbers(menu, fabricatorNumbers(idle, full));
        ItemStack[] output = {new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.BREAD, 64), new ItemStack(Items.TORCH, 37), new ItemStack(Items.PISTON),
                new ItemStack(Items.GLASS_PANE, 16)};
        int stacks = full ? FabricatorBlockEntity.OUTPUT_SLOTS : Math.min(output.length, FabricatorBlockEntity.OUTPUT_SLOTS);
        for (int slot = 0; slot < stacks; slot++) {
            menu.getSlot(slot).set(output[slot % output.length].copy());
        }
        List<FabricatorJob> jobs = idle ? List.of() : fabricatorJobs();
        return FabricatorScreen.picture(menu, mc.player.getInventory(), ModBlocks.FABRICATOR.get().getName(), pattern, jobs, grid);
    }

    /**
     * The Fabricator opened from afar: its output slots but none of the body's, and every recipe counted from what its storage and its
     * dust tanks hold (some iron, wood and redstone, and dust of every built-in kind), as a far job is paid. The block is a stand-in given
     * as the server sends a far screen one, set to pay from both.
     */
    private static Screen fabricatorFar(Minecraft mc) {
        return fabricatorFar(mc, PayFrom.BOTH);
    }

    /** As above, with the stand-in block set to pay from {@code pay}. */
    private static Screen fabricatorFar(Minecraft mc, PayFrom pay) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeBlockPos(BlockPos.ZERO);
        buffer.writeBoolean(true);
        FabricatorMenu menu = new FabricatorMenu(FAKE_ID, mc.player.getInventory(), buffer);
        setNumbers(menu, FABRICATOR_NUMBERS);
        menu.getSlot(0).set(new ItemStack(Items.IRON_PICKAXE));
        menu.getSlot(1).set(new ItemStack(Items.TORCH, 37));
        menu.setStorage(List.of(new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.OAK_PLANKS, 64), new ItemStack(Items.STICK, 32),
                new ItemStack(Items.REDSTONE, 24), new ItemStack(Items.COBBLESTONE, 64)));
        CompoundTag block = new CompoundTag();
        block.putString(FabricatorBlockEntity.PAY, pay.getSerializedName());
        menu.setFarBlock(block, DustData.of(400f, 250f, 120f, 60f), mc.level.registryAccess());
        return FabricatorScreen.picture(menu, mc.player.getInventory(), ModBlocks.FABRICATOR.get().getName(), fabricatorPattern(), fabricatorJobs(), false);
    }

    /** The vessel a made-up Repair Bay holds: a long name, cut to its pane. */
    static final String REPAIR_BAY_VESSEL = "Kestrel Deep Salvage Tug Number Nine";

    /**
     * A made-up Repair Bay's work: {@code filled} put back and {@code mended} mended, waiting for {@code feShort} FE a block or for
     * {@code lack}; its buffer near empty while it waits for power, else part full; a block's cost 200 FE; its held vessel's copy 12,480 blocks.
     */
    private static RepairBayView.Work bayWork(int filled, int mended, int feShort, @javax.annotation.Nullable RepairWork.Lack lack) {
        return new RepairBayView.Work(filled, mended, feShort > 0 ? 120 : 9_600, 16_000, 200, feShort, 12_480, lack);
    }

    /**
     * A made-up Repair Bay's screen: {@code status}, a 24 x 12 x 32 box when formed, {@code at} as its gap, {@code inside} vessels in it and
     * {@code work}; the copy shows only while it holds one.
     */
    private static Screen repairBay(Minecraft mc, RepairBayBlockEntity.Status status, @javax.annotation.Nullable BlockPos at, int inside,
            RepairBayView.Work work) {
        return repairBay(mc, status, at, inside, work, false);
    }

    private static Screen repairBay(Minecraft mc, RepairBayBlockEntity.Status status, @javax.annotation.Nullable BlockPos at, int inside,
            RepairBayView.Work work, boolean helmless) {
        boolean formed = switch (status) {
            case FORMED, HOLDING, WORKING, SHORT, DONE, CROWDED, LET_GO, UNLOADED -> true;
            default -> false;
        };
        RepairBayView view = new RepairBayView(status, formed ? 24 : 0, formed ? 12 : 0, formed ? 32 : 0, at, inside, "", 256, work);
        if (view.holding()) {
            view = new RepairBayView(status, 24, 12, 32, at, inside, REPAIR_BAY_VESSEL, 256, work, helmless);
        }
        RepairBayMenu menu = new RepairBayMenu(FAKE_ID, mc.player.getInventory(), atOrigin());
        return RepairBayScreen.picture(menu, mc.player.getInventory(), ModBlocks.REPAIR_BAY.get().getName(), view);
    }

    private static Screen artificialMass(Minecraft mc) {
        ArtificialMassBlockEntity mass = new ArtificialMassBlockEntity(BlockPos.ZERO,
                ModBlocks.ARTIFICIAL_MASS.get().defaultBlockState().setValue(ArtificialMassBlock.LIT, true));
        mass.setMass(0.65);
        mass.energy().receiveEnergy(mass.energyCapacity() * 3 / 4, false);
        // The gravity where it stands and which way it pulls reach a client in the update tag, as the server sends them.
        HolderLookup.Provider registries = mc.level.registryAccess();
        CompoundTag tag = mass.saveCustomOnly(registries);
        tag.putInt(ArtificialMassBlockEntity.GRAVITY, 100);
        tag.putInt(ArtificialMassBlockEntity.PULL_FACE, Direction.SOUTH.get3DDataValue());
        mass.loadWithComponents(tag, registries);
        ArtificialMassMenu menu = new ArtificialMassMenu(FAKE_ID, mc.player.getInventory(), atOrigin());
        return ArtificialMassScreen.picture(menu, mc.player.getInventory(), ModBlocks.ARTIFICIAL_MASS.get().getName(), mass);
    }

    /** A Runner's screen: what the body's pack says of itself, or a bare one's; its clicks reach no server menu. */
    private static Screen runner(Minecraft mc) {
        var fitted = com.voidreclaimer.body.runner.Runners.fitted(com.voidreclaimer.body.Bodies.data(mc.player));
        var menu = new com.voidreclaimer.body.runner.RunnerMenu(FAKE_ID, mc.player.getInventory(), fitted == null ? "" : fitted.socket());
        return new RunnerScreen(menu, mc.player.getInventory(), com.voidreclaimer.registry.ModItems.RUNNER_PACK.get().getDescription());
    }

    /**
     * A made-up Matter Extractor at the origin, loaded from what a client is sent ({@code MatterExtractorBlockEntity.shownTag}): working in
     * orbit, or full with every dust at its most and items waiting. Its level is the client's, as a real one's, so the waiting count shown is
     * the one sent. The output's slots are the client menu's own, filled here.
     */
    private static Screen matterExtractor(Minecraft mc, boolean full) {
        var extractor = new com.voidreclaimer.blackhole.MatterExtractorBlockEntity(BlockPos.ZERO, ModBlocks.MATTER_EXTRACTOR.get().defaultBlockState());
        extractor.setLevel(mc.level);
        float most = com.voidreclaimer.blackhole.MatterExtractorBlockEntity.dustCapacity();
        var dust = full ? com.voidreclaimer.dust.DustData.of(most, most, most, most)
                : com.voidreclaimer.dust.DustData.EMPTY.with(com.voidreclaimer.dust.DustKinds.METALLIC, 120.5f).with(com.voidreclaimer.dust.DustKinds.ICE, 40f);
        var why = full ? com.voidreclaimer.blackhole.ExtractorReading.Why.FULL : com.voidreclaimer.blackhole.ExtractorReading.Why.WORKING;
        var reading = new com.voidreclaimer.blackhole.ExtractorReading(why, com.voidreclaimer.api.blackhole.VesselStanding.Standing.ORBIT, 1.4, 7L,
                full ? 0.0 : 0.42, 2, 4.0, 2.5);
        extractor.loadWithComponents(com.voidreclaimer.blackhole.MatterExtractorBlockEntity.shownTag(true, 64_000L, dust, reading, full ? 704 : 0),
                mc.level.registryAccess());
        var menu = new com.voidreclaimer.blackhole.MatterExtractorMenu(FAKE_ID, mc.player.getInventory(), atOrigin());
        net.minecraft.world.item.Item[] made = {net.minecraft.world.item.Items.RAW_IRON, net.minecraft.world.item.Items.DIAMOND, net.minecraft.world.item.Items.AMETHYST_SHARD};
        for (int slot = 0; slot < (full ? com.voidreclaimer.blackhole.MatterExtractorBlockEntity.OUTPUT_SLOTS : 3); slot++) {
            menu.getSlot(slot).set(new net.minecraft.world.item.ItemStack(made[slot % made.length], full ? 64 : 12 + slot * 7));
        }
        return com.voidreclaimer.client.screen.MatterExtractorScreen.picture(menu, mc.player.getInventory(), ModBlocks.MATTER_EXTRACTOR.get().getName(), extractor);
    }

    /** The body inventory over the player's own slots: a menu of the client's, as the others, so its break-down button reaches no real one. */
    private static Screen bodyInventory(Minecraft mc) {
        BodyInventoryMenu menu = new BodyInventoryMenu(FAKE_ID, mc.player.getInventory());
        return new BodyInventoryScreen(menu, mc.player.getInventory(), Component.translatable("menu.void_reclaimer.inventory"));
    }

    /**
     * What the server writes after a block's menu opens: where the block is, which a client menu reads and a made-up one does not use, and
     * that it was opened by hand ({@code FarMenus.write}), which a far-screen menu reads next.
     */
    private static FriendlyByteBuf atOrigin() {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeBlockPos(BlockPos.ZERO);
        buffer.writeBoolean(false);
        return buffer;
    }
}
