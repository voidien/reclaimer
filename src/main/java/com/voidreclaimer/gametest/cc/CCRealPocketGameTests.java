package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.compat.cc.CortexPocketUpgrade;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.weather.WeatherState;
import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.filesystem.WritableMount;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.pocket.IPocketAccess;
import dan200.computercraft.api.pocket.IPocketUpgrade;
import dan200.computercraft.api.upgrades.UpgradeData;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * CC track, item 9: the cortex. CC's own Pocket Computer item, with our Cortex as its upgrade, in a test player's pack, run by a real CC computer:
 * the item's own {@code inventoryTick} (what a player's pack does every tick) makes and turns on the computer, a {@code startup.lua} in its
 * folder in the save runs a program, the program finds the peripheral on the pocket computer's back with the real {@code peripheral.find}, and
 * every table it gets is converted to Lua by CC's own code. A pocket computer is made as the crafting recipe makes one: the item with the upgrade
 * component, here set by hand (CC's recipe is CC's, and not ours to test).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCRealPocketGameTests {
    /** The computer's id: its folder in the save is {@code computercraft/computer/<id>}. High, so it is no computer a player made. */
    private static final int POCKET_COMPUTER = 5_228_000;

    private static final String READINGS = """
            local cortex = peripheral.find("void_reclaimer:cortex")
            if not cortex then error("no cortex on this computer") end
            print("held " .. tostring(cortex.isHeld()))
            local e = cortex.getEnergy()
            print(("energy %.1f %.1f %s"):format(e.energy, e.capacity, tostring(e.lowPower)))
            local d = cortex.getDust()
            print(("dust %.1f %.1f %.1f %.1f"):format(d.total, d.capacity, d.kinds["void_reclaimer:metallic"], d.kinds["void_reclaimer:ice"]))
            local p = cortex.getPosition()
            print(("at %.1f %.1f %.1f"):format(p.x, p.y, p.z))
            print("cloud " .. tostring(cortex.getCloud().inside))
            local b = cortex.getBody()
            print(("body %s %.2f %s"):format(b.size, b.mass, tostring(b.overloaded)))
            local w = cortex.getWeather()
            print(("weather %s %s %s"):format(w.state, tostring(w.id), tostring(w.secondsLeft > 2900)))
            local parts = cortex.getParts()
            local mounts = 0
            for _ in ipairs(parts.modules) do mounts = mounts + 1 end
            local sections = 0
            for _ in pairs(parts.sections) do sections = sections + 1 end
            print(("parts %s %s %d %d %d"):format(parts.coreSocket, parts.sections[parts.coreSocket], sections, mounts, parts.activeTool))
            """;

    private CCRealPocketGameTests() {}

    /** The weather the test sets: a storm of the GameTest-only datapack. */
    private static final ResourceLocation STORM = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_storm");

    /** What the program prints for the body's parts: the core socket, its section's item, how many sections and modules, the active tool. */
    private static String partsLine(ServerPlayer player) {
        BodyData body = player.getData(ModAttachments.BODY);
        long sections = body.sections().values().stream().filter(stack -> !stack.isEmpty()).count();
        long modules = body.modules().values().stream().filter(stack -> !stack.isEmpty()).count();
        return "parts " + body.coreSocket() + " " + BuiltInRegistries.ITEM.getKey(body.core().getItem()) + " " + sections + " " + modules + " "
                + body.activeTool();
    }

    /** CC's Pocket Computer with the Cortex fitted, turned on and with its own id, as a computer that was started and saved is. */
    @SuppressWarnings("unchecked")
    private static ItemStack pocketWithCortex(ServerLevel level, int id) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("computercraft", "pocket_computer_normal"));
        ItemStack stack = new ItemStack(item);
        DataComponentType<Object> computerId = (DataComponentType<Object>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath("computercraft", "computer_id"));
        stack.set(computerId, computerId.codecOrThrow().parse(NbtOps.INSTANCE, IntTag.valueOf(id)).getOrThrow());
        DataComponentType<Boolean> on = (DataComponentType<Boolean>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath("computercraft", "on"));
        stack.set(on, true);
        DataComponentType<UpgradeData<IPocketUpgrade>> upgradeType = (DataComponentType<UpgradeData<IPocketUpgrade>>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath("computercraft", "pocket_upgrade"));
        stack.set(upgradeType, UpgradeData.ofDefault(level.registryAccess().registryOrThrow(IPocketUpgrade.REGISTRY).getHolder(VoidReclaimer.id("cortex")).orElseThrow()));
        return stack;
    }

    /**
     * A pocket computer with the Cortex, in the pack of a player in deep space who has a known charge, dust and body, runs a program that reads
     * all of it: the energy, the dust (by kind, with a kind it has none of reading 0), the place in the world, whether it is in a dust cloud and
     * the body's size and mass. The numbers are the ones the test set or worked out the same way the game does.
     */
    @GameTest(template = "empty", timeoutTicks = 1200, batch = "cc_real_pocket")
    public static void aRealPocketComputerReadsTheBodyThatHoldsItThroughTheCortex(GameTestHelper helper) {
        BlockPos at = new BlockPos(524_608, 80, 0);
        TestAreas.inLoadedArea(helper, at, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.join(helper);
            player.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
            player.setData(ModAttachments.ENERGY, new EnergyData(250f, 1000f, false));
            player.setData(ModAttachments.DUST, DustData.of(30f, 0f, 12.5f, 0f));
            // A storm still 3000 seconds off, so the warning the program reads is the same however long the computer takes to start.
            level.setData(ModAttachments.WEATHER, new WeatherState(java.util.Optional.of(STORM), 3000, 4000, 0.5f, 5000));
            WritableMount folder;
            ItemStack pocket;
            try {
                folder = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + POCKET_COMPUTER, 1_000_000L);
                CCRealComputerGameTests.forgetWhole(folder, "out.txt");
                CCRealComputerGameTests.write(folder, "readings.lua", READINGS);
                CCRealComputerGameTests.write(folder, "startup.lua", CCRealComputerGameTests.startup("readings"));
                pocket = pocketWithCortex(level, POCKET_COMPUTER);
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.assertTrue(pocket.getItem() != net.minecraft.world.item.Items.AIR, "CC's Pocket Computer is not registered");
            player.getInventory().setItem(0, pocket);
            // Ticked in the check itself, which the test runs once a tick until it passes: onEachTick would add a hundred entries to the
            // test's own tick table from inside a call that table is running, and the framework then runs the delayed call that began it twice.
            helper.succeedWhen(() -> {
                CCRealComputerGameTests.pace();
                pocket.getItem().inventoryTick(pocket, level, player, 0, false);
                List<String> lines = CCRealComputerGameTests.printed(helper, folder);
                Vec3 where = player.position();
                DustField field = DustField.of(level);
                boolean inCloud = field != null && field.sample(where).inCloud();
                List<String> expected = List.of(
                        "held true",
                        "energy 250.0 1000.0 false",
                        String.format(Locale.ROOT, "dust 42.5 %.1f 30.0 12.5", DustData.capacity(player)),
                        String.format(Locale.ROOT, "at %.1f %.1f %.1f", where.x, where.y, where.z),
                        "cloud " + inCloud,
                        String.format(Locale.ROOT, "body %s %.2f %s", Bodies.stats(player).size().location(), Bodies.stats(player).mass(),
                                Bodies.stats(player).overloaded()),
                        "weather warning " + STORM + " true",
                        partsLine(player));
                helper.assertTrue(lines.equals(expected), "the program printed " + lines + ", not " + expected);
                level.setData(ModAttachments.WEATHER, WeatherState.NONE);
            });
        });
    }

    /**
     * CC track, item 13: the {@code status} program of our ROM, run by the shell of a real pocket computer with the Cortex fitted, tells what that
     * body is as it is: the program is the shipped file, found by CC's shell on its {@code /rom/programs} path, and it reads the real peripheral.
     * The dust is said by kind in order of id with the kinds it holds none of reading 0, the place in whole blocks, the cloud as the field has it
     * and the body as {@code Bodies.stats} has it. The unit tests ({@code LuaProgramsTest}) run the same file against stand-in tables.
     */
    @GameTest(template = "empty", timeoutTicks = 1200, batch = "cc_real_pocket")
    public static void aRealPocketComputerRunsTheStatusProgramOfTheRom(GameTestHelper helper) {
        BlockPos at = new BlockPos(524_408, 80, 0);
        TestAreas.inLoadedArea(helper, at, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.join(helper);
            // a quarter of a block off a block's middle, so no number to be said in whole blocks is a tie that two roundings could split
            player.teleportTo(level, at.getX() + 0.25, at.getY(), at.getZ() + 0.25, 0f, 0f);
            player.setData(ModAttachments.ENERGY, new EnergyData(250f, 1000f, false));
            player.setData(ModAttachments.DUST, DustData.of(30f, 0f, 12.5f, 0f));
            WritableMount folder;
            ItemStack pocket;
            try {
                folder = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + (POCKET_COMPUTER + 1), 1_000_000L);
                CCRealComputerGameTests.forgetWhole(folder, "out.txt");
                CCRealComputerGameTests.write(folder, "startup.lua", CCRealComputerGameTests.startup("status"));
                pocket = pocketWithCortex(level, POCKET_COMPUTER + 1);
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            player.getInventory().setItem(0, pocket);
            helper.succeedWhen(() -> {
                CCRealComputerGameTests.pace();
                pocket.getItem().inventoryTick(pocket, level, player, 0, false);
                List<String> lines = CCRealComputerGameTests.printed(helper, folder);
                Vec3 where = player.position();
                DustField field = DustField.of(level);
                DustField.Sample sample = field == null ? DustField.Sample.NONE : field.sample(where);
                BodyStats stats = Bodies.stats(player);
                String cloud = sample.inCloud()
                        ? String.format(Locale.ROOT, "Cloud %s, %.0f%% thick", sample.cloud().kind().getPath(), sample.density() * 100)
                        : "Cloud none";
                int placeAt = lines.indexOf(String.format(Locale.ROOT, "At %.0f %.0f %.0f", where.x, where.y, where.z));
                helper.assertTrue(placeAt >= 0, "no line gave the place " + where + ": " + lines);
                helper.assertTrue(lines.subList(0, 2).equals(List.of("Energy 250 of 1000 (25%)",
                        String.format(Locale.ROOT, "Dust 42.5, up to %.0f of each", DustData.capacity(player)))), "the energy and dust lines are " + lines.subList(0, 2));
                List<String> kinds = lines.subList(2, placeAt);
                helper.assertTrue(kinds.contains(String.format(Locale.ROOT, "  %-10s %7.1f", "metallic", 30.0)), "the kinds are " + kinds);
                helper.assertTrue(kinds.contains(String.format(Locale.ROOT, "  %-10s %7.1f", "ice", 12.5)), "the kinds are " + kinds);
                helper.assertTrue(kinds.indexOf(String.format(Locale.ROOT, "  %-10s %7.1f", "ice", 12.5)) < kinds.indexOf(String.format(Locale.ROOT, "  %-10s %7.1f", "metallic", 30.0)),
                        "the kinds are said in the order of their ids: " + kinds);
                List<String> rest = lines.subList(placeAt + 1, lines.size());
                helper.assertTrue(rest.size() == 5 && rest.get(0).equals(cloud)
                        && rest.get(1).equals(String.format(Locale.ROOT, "Body %s, scale %.2f", stats.size().location().getPath(), stats.scale()))
                        && rest.get(2).equals(String.format(Locale.ROOT, "Mass %.1f of %.1f%s", (double) stats.mass(), (double) stats.massBudget(), stats.overloaded() ? " OVERLOADED" : ""))
                        && rest.get(3).equals(String.format(Locale.ROOT, "Core mark %.0f, %.0f health", (double) stats.coreTier(), (double) stats.maxHealth()))
                        && rest.get(4).startsWith("Speed up to "),
                        "the lines after the place are " + rest + ", for the cloud " + cloud + " and the body " + stats);
            });
        });
    }

    /** The Cortex item is the one the datapack entry names: the pocket upgrade's crafting item is ours. */
    @GameTest(template = "empty", batch = "cc_real_pocket")
    public static void theCortexUpgradeIsCraftedFromTheCortexItem(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        IPocketUpgrade upgrade = level.registryAccess().registryOrThrow(IPocketUpgrade.REGISTRY).getHolder(VoidReclaimer.id("cortex")).orElseThrow().value();
        helper.assertTrue(upgrade.getCraftingItem().is(ModItems.CORTEX.get()), "the upgrade's crafting item is " + upgrade.getCraftingItem());
        helper.succeed();
    }

    /** One reading of the cortex, as the peripheral gives it. */
    private interface Reading {
        Object read() throws LuaException;
    }

    /** A pocket computer's access with the holder given (none, or an entity that is no player), as the upgrade sees it. */
    static IPocketAccess heldBy(ServerLevel level, Entity holder) {
        return new IPocketAccess() {
            @Override
            public ServerLevel getLevel() {
                return level;
            }

            @Override
            public Vec3 getPosition() {
                return Vec3.ZERO;
            }

            @Override
            public Entity getEntity() {
                return holder;
            }

            @Override
            public int getColour() {
                return -1;
            }

            @Override
            public void setColour(int colour) {}

            @Override
            public int getLight() {
                return -1;
            }

            @Override
            public void setLight(int colour) {}

            @Override
            public UpgradeData<IPocketUpgrade> getUpgrade() {
                return null;
            }

            @Override
            public void setUpgrade(UpgradeData<IPocketUpgrade> upgrade) {}

            @Override
            public DataComponentPatch getUpgradeData() {
                return DataComponentPatch.EMPTY;
            }

            @Override
            public void setUpgradeData(DataComponentPatch data) {}

            @Override
            public void invalidatePeripheral() {}
        };
    }

    /**
     * A computer no body holds (a pocket computer's access with no holder, and with a holder that is no player) reads nothing: {@code isHeld()} is
     * false and every other function gives the error that says why, not a table, so a program can tell "no body" from "nothing there". CC only
     * ticks a pocket computer a player holds, so this one is told through the upgrade's own peripheral and a stand-in for CC's access.
     */
    @GameTest(template = "empty", batch = "cc_real_pocket")
    public static void aComputerNoBodyHoldsIsToldSoByEveryReadingButIsHeld(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        IPocketUpgrade upgrade = level.registryAccess().registryOrThrow(IPocketUpgrade.REGISTRY).getHolder(VoidReclaimer.id("cortex")).orElseThrow().value();
        Entity stand = EntityType.ARMOR_STAND.create(level);
        for (Entity holder : new Entity[] {null, stand}) {
            CortexPocketUpgrade.Peripheral cortex = (CortexPocketUpgrade.Peripheral) upgrade.createPeripheral(heldBy(level, holder));
            String who = holder == null ? "no holder" : "an armor stand";
            helper.assertTrue(!cortex.isHeld(), "isHeld() is true for " + who);
            List<Reading> readings = List.of(cortex::getEnergy, cortex::getDust, cortex::getPosition, cortex::getCloud, cortex::getBody,
                    cortex::getWeather, cortex::getParts, cortex::getOrbit);
            for (Reading reading : readings) {
                try {
                    Object result = reading.read();
                    helper.fail("a reading gave " + result + " for " + who);
                } catch (LuaException e) {
                    helper.assertTrue(e.getMessage().equals("The cortex is not held by a body"), "the error for " + who + " is " + e.getMessage());
                }
            }
        }
        helper.succeed();
    }
}
