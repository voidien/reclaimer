package com.voidreclaimer.gametest.ui;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.FarMenus;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModMenus;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.weather.WeatherState;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * One round trip for every menu of ours that a block opens (the owner's idea n1117a-menu-round-trip): what the block writes for the
 * client's menu, read as the client reads it, by hand and from afar. Each comes back as the same kind of menu with the same slots, every
 * byte read and the far flag as it was sent ({@code /vrphoto} once broke on exactly this, and a menu found out only when one screen
 * was opened). A menu type of ours that is in neither list below fails the test by name, so a new one gets its round trip.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MenuRoundTripGameTests {
    private static final String BATCH = "menu_round_trip";
    private static final UUID NEAR_ROW = new UUID(178_800L, 1L);
    private static final UUID FAR_ROW = new UUID(178_800L, 2L);

    /** A menu a block opens, and the block. */
    private record Host(String name, Supplier<? extends Block> block) {}

    /** Every block of ours whose menu this test round-trips, both ways. */
    private static final List<Host> HOSTS = List.of(
            new Host("fabricator", ModBlocks.FABRICATOR),
            new Host("gravity_generator", ModBlocks.GRAVITY_GENERATOR),
            new Host("artificial_mass", ModBlocks.ARTIFICIAL_MASS),
            new Host("probe_launcher", ModBlocks.PROBE_LAUNCHER),
            new Host("station_core", ModBlocks.STATION_CORE),
            new Host("station_anchor", ModBlocks.STATION_ANCHOR));

    /**
     * The menu types left out, each with why: the body's inventory has no block, and the Data Monolith's block is a raised multiblock on
     * Earth, which {@code MonolithGameTests} round-trips from afar and by hand where it stands; the Matter Extractor's opens by hand only,
     * and {@code MatterExtractorMenuGameTests} round-trips it on a formed casing; the Repair Bay's opens by hand only, and
     * {@code RepairBayGameTests.aRepairBayOpensItsScreenAndSendsItsBoxToTheClient} round-trips it on a formed bay; the Runner's
     * has no block, only the pack on the body, and opens by hand only: {@code RunnerGameTests.itsScreenIsReadBackAsItWasSent} round-trips it.
     */
    private static final Set<String> ELSEWHERE = Set.of("body_inventory", "monolith", "matter_extractor", "repair_bay", "runner");

    private MenuRoundTripGameTests() {}

    @AfterBatch(batch = BATCH)
    public static void after(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            space.setData(ModAttachments.RELAYS, Relays.of(space).without(NEAR_ROW).without(FAR_ROW));
            space.setData(ModAttachments.WEATHER, WeatherState.NONE);
        }
    }

    /**
     * Each host's menu is made for a player standing at it, written and read back; then the same menu opened from afar over two relays,
     * written and read back with the far flag set. Last, every menu type registered in {@code ModMenus} is one of those round-tripped or
     * named in {@link #ELSEWHERE}.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void everyMenuIsReadBackAsItWasSentByHandAndFromAfar(GameTestHelper helper) {
        BlockPos at = new BlockPos(178_800, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            double r = Signal.relayRange(level.getServer());
            Vec3 body = Vec3.atCenterOf(at).add(0, 0, -1.5 * r);
            BlockPos unloaded = new BlockPos(178_800, 80, 900_000);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, body.x, body.y, body.z);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            // An ion storm left by another test would take the middle hop down.
            level.setData(ModAttachments.WEATHER, WeatherState.NONE);
            Relays.note(level, new RelayList.Entry(NEAR_ROW, unloaded, body.add(0, 0, 0.4 * r), true, Optional.empty()));
            Relays.note(level, new RelayList.Entry(FAR_ROW, unloaded.east(), body.add(0, 0, 1.1 * r), true, Optional.empty()));
            List<BlockPos> placed = new ArrayList<>();
            try {
                Set<String> seen = new HashSet<>();
                for (int i = 0; i < HOSTS.size(); i++) {
                    Host host = HOSTS.get(i);
                    BlockPos pos = at.offset(2 * i, 0, 0);
                    placed.add(pos);
                    level.setBlock(pos, host.block().get().defaultBlockState(), 3);
                    helper.assertTrue(level.getBlockEntity(pos) instanceof MenuProvider, "the " + host.name() + " has no menu to make at " + pos);
                    MenuProvider block = (MenuProvider) level.getBlockEntity(pos);

                    AbstractContainerMenu byHand = block.createMenu(40 + i, player.getInventory(), player);
                    helper.assertTrue(byHand != null, "the " + host.name() + " made no menu for a player at it");
                    seen.add(typeName(byHand));
                    helper.assertTrue(!FarMenus.far(byHand), "the " + host.name() + "'s menu, made by hand, was taken as opened from afar");
                    roundTrip(helper, level, player, host.name() + " by hand", block, byHand, false);

                    GlobalPos place = GlobalPos.of(level.dimension(), pos);
                    FarScreenPlaces.note(player, place);
                    FarMenus.Opened opened = FarMenus.attempt(player, place);
                    helper.assertTrue(opened.refusal() == null && FarMenus.far(player.containerMenu),
                            "the " + host.name() + " did not open from afar: " + (opened.refusal() == null ? "no far menu" : opened.refusal().getString()));
                    roundTrip(helper, level, player, host.name() + " from afar", block, player.containerMenu, true);
                    player.closeContainer();
                }
                for (var entry : ModMenus.MENUS.getEntries()) {
                    String name = entry.getId().getPath();
                    helper.assertTrue(seen.contains(name) || ELSEWHERE.contains(name), "the menu type " + name + " is round-tripped by neither this test nor "
                            + "a test named in ELSEWHERE: add its block to HOSTS");
                }
                helper.succeed();
            } finally {
                level.setData(ModAttachments.RELAYS, Relays.of(level).without(NEAR_ROW).without(FAR_ROW));
                level.setData(ModAttachments.WEATHER, WeatherState.NONE);
                for (BlockPos pos : placed) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    /** The registered name of a menu's type, as {@link ModMenus} gives it. */
    private static String typeName(AbstractContainerMenu menu) {
        return net.minecraft.core.registries.BuiltInRegistries.MENU.getKey(menu.getType()).getPath();
    }

    /** What the host writes for the client's menu, read as the client's constructor reads it: the same kind of menu, slots and far flag, every byte read. */
    public static void roundTrip(GameTestHelper helper, ServerLevel level, ServerPlayer player, String what, MenuProvider block, AbstractContainerMenu server,
            boolean far) {
        var written = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
        block.writeClientSideData(server, written);
        MenuType<?> type = server.getType();
        AbstractContainerMenu client = type.create(server.containerId, player.getInventory(), written);
        helper.assertTrue(client.getClass() == server.getClass(), what + ": the client's menu is a " + client.getClass().getSimpleName()
                + ", not the server's " + server.getClass().getSimpleName());
        helper.assertTrue(client.slots.size() == server.slots.size(), what + ": the client's menu has " + client.slots.size() + " slots against the server's "
                + server.slots.size());
        helper.assertTrue(written.readableBytes() == 0, what + ": " + written.readableBytes() + " bytes the client's menu left unread");
        helper.assertTrue(FarMenus.far(client) == far, what + ": the client's menu was " + (FarMenus.far(client) ? "far" : "not far") + ", want " + (far ? "far" : "not far"));
    }
}
