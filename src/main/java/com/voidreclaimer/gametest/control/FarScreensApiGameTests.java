package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.link.FarScreenCheck;
import com.voidreclaimer.api.link.FarScreenHost;
import com.voidreclaimer.api.link.FarScreenMenu;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.FarMenus;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModMenus;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.weather.WeatherState;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The extension point {@code api.link} (far machine screens, the plan's last step): an addon's block entity and menu that know only
 * {@link FarScreenHost} and {@link FarScreenMenu} open from afar as ours do.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FarScreensApiGameTests {
    private static final String BATCH = "far_screens_api";
    private static final UUID NEAR_ROW = new UUID(178_700L, 1L);
    private static final UUID FAR_ROW = new UUID(178_700L, 2L);

    private FarScreensApiGameTests() {}

    @AfterBatch(batch = BATCH)
    public static void after(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            space.setData(ModAttachments.RELAYS, Relays.of(space).without(NEAR_ROW).without(FAR_ROW));
            space.setData(ModAttachments.WEATHER, WeatherState.NONE);
        }
    }

    /**
     * An addon's machine, written against the api alone, in a Fabricator's place (the block is in {@code #void_reclaimer:far_screens}):
     * its refusal is what the far open says; with none it opens over the relays, its menu made with the check {@link
     * FarScreenMenu#opening} gave, and the client's menu reads the far flag back from the host's bytes; a menu made by hand gets no
     * check and writes none; a far menu that kept the body's slots is shut and refused; and the check closes the screen when the block
     * goes, never handing the menu's own test a missing block. It all runs within one tick, before the borrowed
     * block's own ticker could meet a block entity of another class.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void anAddonsMachineOpensFromAfarThroughTheApi(GameTestHelper helper) {
        BlockPos at = new BlockPos(178_700, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            double r = Signal.relayRange(level.getServer());
            Vec3 body = Vec3.atCenterOf(at).add(0, 0, -1.5 * r);
            BlockPos unloaded = new BlockPos(178_700, 80, 900_000);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, body.x, body.y, body.z);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            // An ion storm left by another test would take the middle hop down.
            level.setData(ModAttachments.WEATHER, WeatherState.NONE);
            Relays.note(level, new RelayList.Entry(NEAR_ROW, unloaded, body.add(0, 0, 0.4 * r), true, Optional.empty()));
            Relays.note(level, new RelayList.Entry(FAR_ROW, unloaded.east(), body.add(0, 0, 1.1 * r), true, Optional.empty()));
            try {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(at, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
                TestHost host = new TestHost(at);
                level.setBlockEntity(host);
                helper.assertTrue(level.getBlockEntity(at) == host, "the addon's block entity did not take the block's place");

                GlobalPos place = GlobalPos.of(level.dimension(), at);
                FarScreenPlaces.note(player, place);
                // A block in the tag whose block entity is not a host says only "can't be opened from afar" to the player: debug far names it.
                level.setBlockEntity(new NotAHost(at));
                FarMenus.Opened notAHost = FarMenus.attempt(player, place);
                level.setBlockEntity(host);
                helper.assertTrue(notAHost.refusal() != null && notAHost.stoppedAt() == 5, "a tagged block that is no host was named as gate "
                        + notAHost.stoppedAt() + " (" + (notAHost.refusal() == null ? "it opened" : notAHost.refusal().getString()) + ")");
                helper.assertTrue(level.getBlockEntity(at) == host, "the addon's block entity did not take the block's place again");
                host.refusal = Component.literal("warming up");
                FarMenus.Opened refusedAt = FarMenus.attempt(player, place);
                Component refused = refusedAt.refusal();
                helper.assertTrue(refused == host.refusal && !(player.containerMenu instanceof TestMenu),
                        "the addon's refusal was not what the far open said: " + (refused == null ? "it opened" : refused.getString()));
                // debug far names the gate (the owner's idea n1117i-debug-far): the host's own refusal, not the network or the tag.
                helper.assertTrue(refusedAt.stoppedAt() == 6, "the addon's refusal was named as gate " + refusedAt.stoppedAt());

                host.refusal = null;
                host.bodySlots = true;
                FarMenus.Opened keptAt = FarMenus.attempt(player, place);
                Component kept = keptAt.refusal();
                helper.assertTrue(kept != null && !(player.containerMenu instanceof TestMenu),
                        "a far menu with the body's slots in it was left open");
                helper.assertTrue(keptAt.stoppedAt() == 8, "a far menu with the body's slots was named as gate " + keptAt.stoppedAt()
                        + ", not the body's slots: an addon maker could not tell it from a host that is none");
                host.bodySlots = false;

                FarMenus.Opened openedAt = FarMenus.attempt(player, place);
                Component refusal = openedAt.refusal();
                helper.assertTrue(refusal == null && player.containerMenu instanceof TestMenu, "the addon's machine did not open from afar: "
                        + (refusal == null ? player.containerMenu : refusal.getString()));
                helper.assertTrue(openedAt.stoppedAt() == FarMenus.GATES.size(), "an open far screen stopped at gate " + openedAt.stoppedAt());
                var menu = (TestMenu) player.containerMenu;
                helper.assertTrue(menu.far() != null && menu.host == host, "the addon's menu got no far check from FarScreenMenu.opening");

                var written = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
                host.writeClientSideData(menu, written);
                var client = new TestMenu(menu.containerId, written);
                helper.assertTrue(client.far() != null && client.pos.equals(at) && written.readableBytes() == 0,
                        "the addon's client menu read no far flag, or left " + written.readableBytes() + " bytes");

                var byHand = new TestMenu(menu.containerId + 1, player, host);
                var handWritten = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
                host.writeClientSideData(byHand, handWritten);
                helper.assertTrue(byHand.far() == null && new TestMenu(byHand.containerId, handWritten).far() == null,
                        "a menu made by hand, outside a far open, was taken as far");

                helper.assertTrue(menu.stillValid(player), "the addon's far screen closed at once");

                // A far screen is controls only, whatever its addon did about a click: the server runs none for it (the owner's idea
                // n1117k-far-click-guard). Its machine slot is picked up by a real click packet, which would carry the stack to the player.
                helper.assertTrue(menu.shelf.getItem(0).getCount() == 5, "the addon's machine slot did not start with its stack");
                click(player, menu);
                helper.assertTrue(menu.clicks == 0 && menu.getCarried().isEmpty() && menu.shelf.getItem(0).getCount() == 5,
                        "a click on an addon's far screen reached its menu (" + menu.clicks + " clicks, " + menu.getCarried() + " on the cursor)");
                // The same menu opened by hand takes the click, so the guard is no blanket refusal.
                player.teleportTo(at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5);
                player.containerMenu = byHand;
                click(player, byHand);
                helper.assertTrue(byHand.clicks == 1 && !byHand.getCarried().isEmpty(),
                        "a click on the same menu opened by hand did not reach it (" + byHand.clicks + " clicks)");
                player.containerMenu = menu;

                level.removeBlock(at, false);
                helper.assertTrue(!menu.stillValid(player), "the addon's far screen stayed open with its block gone");
                boolean[] handedNothing = {false};
                menu.far().stillValid(player, found -> {
                    handedNothing[0] |= found == null;
                    return true;
                });
                helper.assertFalse(handedNothing[0], "the addon's test was handed no block entity, its block gone");
                player.closeContainer();
                helper.succeed();
            } finally {
                level.setData(ModAttachments.RELAYS, Relays.of(level).without(NEAR_ROW).without(FAR_ROW));
                level.setData(ModAttachments.WEATHER, WeatherState.NONE);
                level.removeBlock(at, false);
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    /** A block entity on a block in the tag that is no {@link FarScreenHost}: an addon's that forgot it (its type borrowed). */
    private static final class NotAHost extends BlockEntity {
        private NotAHost(BlockPos pos) {
            super(ModBlockEntities.FABRICATOR.get(), pos, ModBlocks.FABRICATOR.get().defaultBlockState());
        }
    }

    /** An addon's machine: a block entity that knows the api and nothing else of ours (its type borrowed, as an addon registers its own). */
    private static final class TestHost extends BlockEntity implements FarScreenHost {
        @Nullable
        private Component refusal;
        /** Whether its menu, made from afar, keeps a body slot as a careless addon's would. */
        private boolean bodySlots;

        private TestHost(BlockPos pos) {
            super(ModBlockEntities.FABRICATOR.get(), pos, ModBlocks.FABRICATOR.get().defaultBlockState());
        }

        @Nullable
        @Override
        public Component farRefusal() {
            return refusal;
        }

        @Override
        public Component getDisplayName() {
            return Component.literal("An addon's machine");
        }

        @Override
        public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
            return new TestMenu(id, player, this);
        }

        @Override
        public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
            buffer.writeBlockPos(getBlockPos());
            FarScreenMenu.write(menu, buffer);
        }
    }

    /** A pick-up click on the menu's first slot, as the client sends it and the server reads it. */
    private static void click(ServerPlayer player, AbstractContainerMenu menu) {
        player.connection.handleContainerClick(new ServerboundContainerClickPacket(menu.containerId, menu.getStateId(), 0, 0,
                ClickType.PICKUP, ItemStack.EMPTY, new Int2ObjectOpenHashMap<>()));
    }

    /**
     * That machine's menu: one machine slot and none of the body's, so a careless addon's menu that takes every click would hand its stack
     * to the player; open by hand while near, from afar while the check says so. It counts the clicks it is given.
     */
    private static final class TestMenu extends AbstractContainerMenu implements FarScreenMenu {
        @Nullable
        private final TestHost host;
        private final BlockPos pos;
        @Nullable
        private final FarScreenCheck far;
        private final SimpleContainer shelf = new SimpleContainer(1);
        private int clicks;

        /** On the server. */
        private TestMenu(int id, Player player, TestHost host) {
            super(ModMenus.FABRICATOR.get(), id);
            this.host = host;
            this.pos = host.getBlockPos();
            this.far = FarScreenMenu.opening(player);
            shelf.setItem(0, new ItemStack(Items.IRON_INGOT, 5));
            addSlot(new Slot(shelf, 0, 80, 20));
            if (host.bodySlots) {
                addSlot(new Slot(player.getInventory(), 0, 8, 84));
            }
        }

        /** On the client, from what the host wrote. */
        private TestMenu(int id, FriendlyByteBuf buffer) {
            super(ModMenus.FABRICATOR.get(), id);
            this.host = null;
            this.pos = buffer.readBlockPos();
            this.far = FarScreenMenu.read(buffer);
            addSlot(new Slot(shelf, 0, 80, 20));
        }

        @Override
        public void clicked(int slot, int button, ClickType type, Player player) {
            clicks++;
            super.clicked(slot, button, type, player);
        }

        @Nullable
        @Override
        public FarScreenCheck far() {
            return far;
        }

        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(Player player) {
            if (far != null) {
                return far.stillValid(player, found -> host != null && found == host && !host.isRemoved());
            }
            return player.distanceToSqr(Vec3.atCenterOf(pos)) <= 64.0;
        }
    }
}
