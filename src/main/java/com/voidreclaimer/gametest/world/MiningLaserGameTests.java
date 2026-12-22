package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.asteroid.Drilling;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What a Mining Laser does that a drill doesn't, and what it costs. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MiningLaserGameTests {
    private MiningLaserGameTests() {}

    private static ServerPlayer withLaser(GameTestHelper helper, BlockPos origin) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
        var view = Bodies.view(player);
        BodyData.Mount mount = view.mounts().stream().filter(found -> found.kind() == ModuleKind.TOOL).findFirst().orElseThrow();
        ItemStack laser = new ItemStack(ModItems.MINING_LASER.get());
        helper.assertTrue(BodyRules.canInstallModule(view, mount, laser) == BodyRules.Check.OK, "a Mech refused a laser: " + BodyRules.canInstallModule(view, mount, laser));
        Bodies.store(player, view.data().withModule(mount, laser));
        Bodies.store(player, Bodies.data(player).withActiveTool(Bodies.view(player).toolMounts().indexOf(mount)));
        helper.assertTrue(Modules.activeType(player) == Parts.toolType(laser), "the laser isn't the active tool");
        return player;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLaserReachesFarOnlyWhileItIsTheActiveTool(GameTestHelper helper) {
        BlockPos origin = new BlockPos(188_400, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerPlayer player = withLaser(helper, origin);
            PlayerTickEvent.Post tick = new PlayerTickEvent.Post(player);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(tick);
            double reach = player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE);
            helper.assertTrue(Math.abs(reach - Config.LASER_REACH.get()) < 0.01, "the reach is " + reach);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT));
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(tick);
            helper.assertTrue(player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE) < reach - 1.0, "the reach stayed with the tool put away");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * Starting on rock with no digging tool chosen says what it needs (drill-needed-line): before, nothing broke and nothing was said. With
     * the laser nothing is said, nor with the laser and a busy hand (the HUD's "EMPTY HAND NEEDED"), nor on a block any hand breaks.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void startingOnRockWithNoDrillSaysWhatItNeeds(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_599_000, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos rock = origin.offset(0, 0, 2);
            space.setBlock(rock, ModBlocks.ASTEROID_METALLIC.get().defaultBlockState(), 3);
            ServerPlayer bare = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            helper.assertTrue(!Drilling.digs(Parts.toolType(Bodies.activeTool(bare))), "a new Drone has a digging tool");
            List<String> said = startOn(bare, space, rock);
            helper.assertTrue(said.equals(List.of("message.void_reclaimer.drill.needed")), "starting on rock with no drill said " + said);
            space.setBlock(rock, Blocks.DIRT.defaultBlockState(), 3);
            said = startOn(bare, space, rock);
            helper.assertTrue(said.isEmpty(), "starting on dirt said " + said);
            space.setBlock(rock, ModBlocks.ASTEROID_METALLIC.get().defaultBlockState(), 3);
            TestPlayers.remove(bare);
            ServerPlayer digger = withLaser(helper, origin);
            said = startOn(digger, space, rock);
            helper.assertTrue(said.isEmpty(), "starting on rock with the laser said " + said);
            digger.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT));
            said = startOn(digger, space, rock);
            helper.assertTrue(said.isEmpty(), "starting on rock with the laser and a busy hand said " + said);
            space.setBlock(rock, Blocks.AIR.defaultBlockState(), 3);
            TestPlayers.remove(digger);
            helper.succeed();
        });
    }

    /** The action-bar lines' keys sent as {@code player} starts breaking {@code at}, as a client's first left click does, and lets go. */
    private static List<String> startOn(ServerPlayer player, ServerLevel level, BlockPos at) {
        var sent = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
        for (var action : List.of(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK)) {
            player.gameMode.handleBlockBreakAction(at, action, Direction.UP, level.getMaxBuildHeight(), 0);
        }
        List<String> keys = sent.stream().map(ClientboundSystemChatPacket.class::cast).filter(ClientboundSystemChatPacket::overlay)
                .map(packet -> packet.content().getContents() instanceof TranslatableContents words ? words.getKey() : packet.content().getString()).toList();
        TestPlayers.stopRecording(player);
        return keys;
    }

    /** The owner's answer of 2026-11-10: a Dense Core needs a drill, as rock does; it comes out whole. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDenseCoreNeedsADrillAndComesOutWhole(GameTestHelper helper) {
        BlockPos origin = new BlockPos(337_000, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = withLaser(helper, origin);
            BlockPos core = origin.offset(0, 0, 8);
            var state = ModBlocks.DENSE_CORE.get().defaultBlockState();
            space.setBlock(core, state, 3);
            ItemStack held = player.getMainHandItem().copy();
            ItemStack laser = new ItemStack(ModItems.MINING_LASER.get());
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT));
            helper.assertTrue(!Drilling.canDig(player), "it can dig with dirt in hand");
            var slow = new net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed(player, state, 1f, core);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(slow);
            helper.assertTrue(slow.getNewSpeed() == 0f, "a bare hand wears a Dense Core down: " + slow.getNewSpeed());
            player.gameMode.destroyBlock(core);
            helper.assertTrue(space.getBlockState(core).is(ModBlocks.DENSE_CORE.get()), "a bare hand broke a Dense Core");
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
            helper.assertTrue(Drilling.canDig(player), "the laser can't dig");
            helper.assertTrue(Parts.toolType(laser).breakSpeed(player, laser, state, 1f) > 1f, "the laser is no faster on a Dense Core than a hand");
            player.gameMode.destroyBlock(core);
            helper.assertTrue(space.getBlockState(core).isAir(), "the laser left the Dense Core");
            boolean dropped = !space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(core).inflate(3.0),
                    item -> item.getItem().is(ModItems.DENSE_CORE.get())).isEmpty();
            helper.assertTrue(dropped, "the Dense Core did not come out whole");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLaserGrindsRockSlowerThanADrillAndForMoreEnergy(GameTestHelper helper) {
        BlockPos origin = new BlockPos(188_800, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = withLaser(helper, origin);
            BlockPos rock = origin.offset(0, 0, 8);
            var block = ModBlocks.ASTEROID_METALLIC.get();
            space.setBlock(rock, block.defaultBlockState(), 3);
            helper.assertTrue(Drilling.canDig(player), "a laser can't dig");
            ItemStack laser = new ItemStack(ModItems.MINING_LASER.get());
            ItemStack drill = new ItemStack(ModItems.MECHANICAL_DRILL.get());
            float laserSpeed = Parts.toolType(laser).breakSpeed(player, laser, block.defaultBlockState(), 1f);
            float drillSpeed = Parts.toolType(drill).breakSpeed(player, drill, block.defaultBlockState(), 1f);
            helper.assertTrue(laserSpeed < drillSpeed, "the laser is as fast as the drill: " + laserSpeed + " against " + drillSpeed);

            DustData dust = player.getData(ModAttachments.DUST);
            float energy = player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(player.gameMode.destroyBlock(rock) || space.getBlockState(rock).isAir(), "the rock stayed");
            helper.assertTrue(space.getBlockState(rock).is(Blocks.AIR), "the rock is still there");
            helper.assertTrue(!player.getData(ModAttachments.DUST).equals(dust), "it gave no dust, as a drill does");
            float spent = energy - player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(Math.abs(spent - Config.LASER_ENERGY.get()) < 0.01, "it spent " + spent);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** The one tool that takes ore whole: it drops the raw ore, and gives no dust for it. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLaserTakesOreWhole(GameTestHelper helper) {
        BlockPos origin = new BlockPos(189_000, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = withLaser(helper, origin);
            BlockPos rock = origin.offset(0, 0, 8);
            space.setBlock(rock, ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
            DustData dust = player.getData(ModAttachments.DUST);
            float energy = player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(player.gameMode.destroyBlock(rock), "the laser couldn't break the ore");
            helper.assertTrue(space.getBlockState(rock).is(Blocks.AIR), "the ore is still there");
            helper.assertTrue(player.getData(ModAttachments.DUST).equals(dust), "it gave dust for ore it took whole");
            helper.assertTrue(energy - player.getData(ModAttachments.ENERGY).energy() > 0f, "it spent no energy");
            var dropped = space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(rock).inflate(2.0));
            helper.assertTrue(dropped.stream().anyMatch(item -> item.getItem().is(net.minecraft.world.item.Items.RAW_IRON)), "no raw iron, only " + dropped);
            dropped.forEach(net.minecraft.world.entity.Entity::discard);

            // What the last tier is built from comes out the same way.
            space.setBlock(rock, ModBlocks.ASTEROID_VOID_ALLOY_ORE.get().defaultBlockState(), 3);
            helper.assertTrue(player.gameMode.destroyBlock(rock), "the laser couldn't break Void Alloy ore");
            var alloy = space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(rock).inflate(2.0));
            helper.assertTrue(alloy.stream().anyMatch(item -> item.getItem().is(com.voidreclaimer.registry.ModMaterials.VOID_ALLOY.get())), "no Void Alloy, only " + alloy);
            alloy.forEach(net.minecraft.world.entity.Entity::discard);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** Redstone, Nether Quartz and platinum ore come out whole too: four or five redstone, one quartz, one raw platinum. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLaserTakesRedstoneQuartzAndPlatinumWhole(GameTestHelper helper) {
        BlockPos origin = new BlockPos(189_200, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = withLaser(helper, origin);
            BlockPos rock = origin.offset(0, 0, 8);
            net.minecraft.world.item.Item platinum = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("createpropulsion:raw_platinum"));
            helper.assertTrue(platinum != Items.AIR, "Create Propulsion has no raw platinum");
            record Ore(net.minecraft.world.level.block.Block block, net.minecraft.world.item.Item drop, int least, int most) {}
            for (Ore ore : java.util.List.of(new Ore(ModBlocks.ASTEROID_REDSTONE_ORE.get(), Items.REDSTONE, 4, 5),
                    new Ore(ModBlocks.ASTEROID_QUARTZ_ORE.get(), Items.QUARTZ, 1, 1), new Ore(ModBlocks.ASTEROID_PLATINUM_ORE.get(), platinum, 1, 1))) {
                space.setBlock(rock, ore.block().defaultBlockState(), 3);
                helper.assertTrue(player.gameMode.destroyBlock(rock), "the laser couldn't break " + ore.block());
                var dropped = space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(rock).inflate(2.0));
                int count = dropped.stream().filter(item -> item.getItem().is(ore.drop())).mapToInt(item -> item.getItem().getCount()).sum();
                helper.assertTrue(count >= ore.least() && count <= ore.most(), ore.block() + " dropped " + count + " " + ore.drop() + ", all: " + dropped);
                dropped.forEach(net.minecraft.world.entity.Entity::discard);
            }
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A Mech and up: a Drone can't carry one. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDroneCantCarryALaser(GameTestHelper helper) {
        BlockPos origin = new BlockPos(189_232, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            var view = Bodies.view(player);
            BodyData.Mount mount = view.mounts().stream().filter(found -> found.kind() == ModuleKind.TOOL).findFirst().orElseThrow();
            helper.assertTrue(BodyRules.canInstallModule(view, mount, new ItemStack(ModItems.MINING_LASER.get())) != BodyRules.Check.OK, "a Drone took one");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
