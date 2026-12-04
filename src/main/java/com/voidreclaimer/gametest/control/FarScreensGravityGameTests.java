package com.voidreclaimer.gametest.control;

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
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.ArtificialMassBlockEntity;
import com.voidreclaimer.station.ArtificialMassMenu;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.station.GravityGeneratorMenu;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Gravity Generator's and the Artificial Mass block's screens from afar (far machine screens, after PR 2b): their numbers travel in
 * the menu, since a far client has no copy of the block, so what the screen shows is checked as the client gets it, each number cut to the
 * 16 bits the wire carries.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FarScreensGravityGameTests {
    private static final String BATCH = "far_screens_gravity";
    private static final UUID NEAR_ROW = new UUID(178_100L, 1L);
    private static final UUID FAR_ROW = new UUID(178_100L, 2L);

    private FarScreensGravityGameTests() {
    }

    @AfterBatch(batch = BATCH)
    public static void afterGravity(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            space.setData(ModAttachments.RELAYS, Relays.of(space).without(NEAR_ROW).without(FAR_ROW));
        }
    }

    /**
     * A listed Gravity Generator and Artificial Mass open from afar over the relays: no slots, the client's menu read from the same bytes,
     * every setting the screen shows matching the block's as the client gets it (a field that pushes away among them), the buttons
     * working, and closed when the block goes.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void theGravityScreensOpenFromAfarWithTheirNumbers(GameTestHelper helper) {
        BlockPos generatorAt = new BlockPos(178_100, 80, 0);
        BlockPos massAt = generatorAt.east(3);
        TestAreas.inLoadedArea(helper, generatorAt, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            double r = Signal.relayRange(level.getServer());
            Vec3 body = Vec3.atCenterOf(generatorAt).add(0, 0, -1.5 * r);
            BlockPos unloaded = new BlockPos(178_100, 80, 900_000);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, body.x, body.y, body.z);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            Relays.note(level, new RelayList.Entry(NEAR_ROW, unloaded, body.add(0, 0, 0.4 * r), true, Optional.empty()));
            Relays.note(level, new RelayList.Entry(FAR_ROW, unloaded.east(), body.add(0, 0, 1.1 * r), true, Optional.empty()));
            try {
                level.setBlock(generatorAt, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(generatorAt, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
                var generator = (GravityGeneratorBlockEntity) level.getBlockEntity(generatorAt);
                generator.setMode(GravityMode.PLANE);
                generator.setBoxShape(true);
                generator.setBox(5, 7, 9);
                generator.setStrength(-0.6);

                player.openMenu(generator);
                helper.assertTrue(player.containerMenu instanceof GravityGeneratorMenu hand && hand.far() == null, "the generator did not open by hand");
                roundTrip(helper, level, generator, player, false, buffer -> new GravityGeneratorMenu(0, player.getInventory(), buffer));
                player.closeContainer();

                GlobalPos generatorPlace = GlobalPos.of(level.dimension(), generatorAt);
                FarScreenPlaces.note(player, generatorPlace);
                Component refusal = FarMenus.open(player, generatorPlace);
                helper.assertTrue(refusal == null && player.containerMenu instanceof GravityGeneratorMenu, "the generator did not open from afar: " + key(refusal));
                var menu = (GravityGeneratorMenu) player.containerMenu;
                helper.assertTrue(menu.far() != null && menu.slots.isEmpty(), "the generator from afar has " + menu.slots.size() + " slots");
                var client = (GravityGeneratorMenu) roundTrip(helper, level, generator, player, true, buffer -> new GravityGeneratorMenu(0, player.getInventory(), buffer));
                wire(new GravityGeneratorMenu(1, player.getInventory(), generator), client);
                helper.assertTrue(client.mode() == generator.mode() && client.isBox() == generator.isBox() && client.radius() == generator.radius()
                        && client.width() == generator.width() && client.height() == generator.height() && client.depth() == generator.depth()
                        && Math.abs(client.strength() - generator.strength()) < 1e-3 && client.strength() < 0.0
                        && client.isLit() == generator.isLit() && client.isPowered() == generator.isPowered()
                        && client.energyPerTick() == generator.energyPerTick() && client.energyPerTick() > 0,
                        "the far client's generator shows " + client.mode() + " box " + client.isBox() + " " + client.width() + "x" + client.height() + "x"
                                + client.depth() + " strength " + client.strength() + " use " + client.energyPerTick() + ", the block " + generator.mode() + " box "
                                + generator.isBox() + " " + generator.width() + "x" + generator.height() + "x" + generator.depth() + " strength " + generator.strength()
                                + " use " + generator.energyPerTick());
                helper.assertTrue(menu.clickMenuButton(player, GravityGeneratorMenu.MODE) && generator.mode() == GravityMode.POINT, "the mode button did nothing from afar");
                helper.assertTrue(menu.clickMenuButton(player, GravityGeneratorMenu.button(GravityGeneratorMenu.WIDTH, true, false)) && generator.width() == 6,
                        "the width stepper did nothing from afar: " + generator.width());
                helper.assertTrue(menu.stillValid(player), "the generator's far screen closed at once");
                level.removeBlock(generatorAt, false);
                helper.assertTrue(!menu.stillValid(player), "the generator's far screen stayed open with the block gone");
                player.closeContainer();

                level.setBlock(massAt, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(massAt, ModBlocks.ARTIFICIAL_MASS.get().defaultBlockState(), 3);
                var mass = (ArtificialMassBlockEntity) level.getBlockEntity(massAt);
                mass.setMass(0.35);
                mass.energy().receiveEnergy(mass.energyCapacity() / 2, false);
                GlobalPos massPlace = GlobalPos.of(level.dimension(), massAt);
                FarScreenPlaces.note(player, massPlace);
                refusal = FarMenus.open(player, massPlace);
                helper.assertTrue(refusal == null && player.containerMenu instanceof ArtificialMassMenu, "the mass did not open from afar: " + key(refusal));
                var massMenu = (ArtificialMassMenu) player.containerMenu;
                helper.assertTrue(massMenu.far() != null && massMenu.slots.isEmpty(), "the mass from afar has " + massMenu.slots.size() + " slots");
                var massClient = (ArtificialMassMenu) roundTrip(helper, level, mass, player, true, buffer -> new ArtificialMassMenu(0, player.getInventory(), buffer));
                wire(new ArtificialMassMenu(1, player.getInventory(), mass), massClient);
                helper.assertTrue(Math.abs(massClient.mass() - mass.mass()) < 1e-4 && massClient.isLit() == mass.isLit() && massClient.isPowered() == mass.isPowered()
                        && massClient.gravityPercent() == mass.gravityPercent() && massClient.pullFace() == mass.pullFace()
                        && massClient.storedEnergy() == mass.storedEnergy() && massClient.storedEnergy() > 0
                        && massClient.energyCapacity() == mass.energyCapacity() && massClient.energyPerTick() == mass.energyPerTick(),
                        "the far client's mass shows " + massClient.mass() + " gravity " + massClient.gravityPercent() + " toward " + massClient.pullFace() + " energy "
                                + massClient.storedEnergy() + "/" + massClient.energyCapacity() + " use " + massClient.energyPerTick() + ", the block " + mass.mass()
                                + " gravity " + mass.gravityPercent() + " toward " + mass.pullFace() + " energy " + mass.storedEnergy() + "/" + mass.energyCapacity()
                                + " use " + mass.energyPerTick());
                helper.assertTrue(massMenu.clickMenuButton(player, ArtificialMassMenu.button(true, false)) && Math.abs(mass.mass() - 0.4) < 1e-9,
                        "the mass stepper did nothing from afar: " + mass.mass());
                helper.assertTrue(massMenu.stillValid(player), "the mass's far screen closed at once");
                level.removeBlock(massAt, false);
                helper.assertTrue(!massMenu.stillValid(player), "the mass's far screen stayed open with the block gone");
                player.closeContainer();
                helper.succeed();
            } finally {
                level.setData(ModAttachments.RELAYS, Relays.of(level).without(NEAR_ROW).without(FAR_ROW));
                level.removeBlock(generatorAt, false);
                level.removeBlock(massAt, false);
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    /** What the server writes for the client's menu, read as the client reads it: the same slots, and every byte read. */
    private static AbstractContainerMenu roundTrip(GameTestHelper helper, ServerLevel level, MenuProvider host, ServerPlayer player, boolean far,
            Function<RegistryFriendlyByteBuf, AbstractContainerMenu> client) {
        var written = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
        host.writeClientSideData(player.containerMenu, written);
        AbstractContainerMenu read = client.apply(written);
        boolean readFar = read instanceof com.voidreclaimer.api.link.FarScreenMenu menu && menu.far() != null;
        helper.assertTrue(read.slots.size() == player.containerMenu.slots.size() && written.readableBytes() == 0 && readFar == far,
                "the client's menu has " + read.slots.size() + " slots against the server's " + player.containerMenu.slots.size() + ", "
                        + written.readableBytes() + " bytes unread, far " + readFar + ", want " + far);
        return read;
    }

    /** Sends a fresh server menu's numbers to {@code client} as the wire does: each cut to 16 bits, read back signed. */
    private static void wire(AbstractContainerMenu server, AbstractContainerMenu client) {
        server.addSlotListener(new ContainerListener() {
            @Override
            public void slotChanged(AbstractContainerMenu menu, int slot, ItemStack stack) {}

            @Override
            public void dataChanged(AbstractContainerMenu menu, int index, int value) {
                client.setData(index, (short) value);
            }
        });
    }

    private static String key(Component component) {
        return component == null ? "nothing (it opened)" : component.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : component.getString();
    }
}
