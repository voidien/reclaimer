package com.voidreclaimer.gametest;

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.PonderStructures;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.ShowcaseBuilder;
import com.voidreclaimer.debug.showcase.ShowcaseGrid;
import com.voidreclaimer.debug.showcase.ShowcaseState;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The showcase's builder (the owner's plan of 2026-11-04): an exhibit built a little at a time, labelled, supplied, idle, and the same built again. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class ShowcaseBuilderGameTests {
    /** A small exhibit with a floor, a block, a Ponder rig, a spawned entity, a label and supplies. */
    private static final Exhibit SAMPLE = new Exhibit() {
        @Override
        public String id() {
            return "test_sample";
        }

        @Override
        public Wing wing() {
            return Wing.HUB;
        }

        @Override
        public int slot() {
            return 0;
        }

        @Override
        public Footprint bounds() {
            return new Footprint(-8, -2, -8, 7, 8, 7);
        }

        @Override
        public boolean needsEntities() {
            return true;
        }

        @Override
        public List<String> label() {
            return List.of("A sample exhibit", "Scroll the motor up");
        }

        @Override
        public List<ItemStack> supplies(ServerLevel level) {
            return List.of(new ItemStack(Items.WATER_BUCKET), Supplies.creativeMotor(1));
        }

        @Override
        public void plan(Site site, Plan plan) {
            plan.floor(6, 6).block(0, 0, 0, Blocks.GOLD_BLOCK.defaultBlockState()).rig("press", new BlockPos(-3, 0, 1))
                    .spawn("a stand", at -> {
                        ArmorStand stand = EntityType.ARMOR_STAND.create(at.level());
                        stand.moveTo(at.at(4, 0, 4).getCenter());
                        return stand;
                    });
        }
    };

    private static Site site(ServerLevel level, BlockPos anchor) {
        return new Site(level, anchor, SAMPLE, null, Set.of());
    }

    /** Calls {@code then} once the showcase's queue has nothing left to do. */
    private static void whenBuilt(GameTestHelper helper, int left, Runnable then) {
        if (ShowcaseBuilder.queue().idle()) {
            then.run();
        } else if (left <= 0) {
            helper.fail("the showcase never finished building: still on " + ShowcaseBuilder.queue().working());
        } else {
            helper.runAfterDelay(1, () -> whenBuilt(helper, left - 1, then));
        }
    }

    /** What the sample left in the world: its blocks, its motor's speed, its stands, its label and its chest. */
    private static String census(ServerLevel level, BlockPos anchor) {
        long solid = BlockPos.betweenClosedStream(anchor.offset(-8, -2, -8), anchor.offset(7, 8, 7)).filter(at -> !level.getBlockState(at).isAir()).count();
        List<String> motors = new ArrayList<>();
        BlockPos.betweenClosed(anchor.offset(-8, -2, -8), anchor.offset(7, 8, 7)).forEach(at -> {
            if (level.getBlockEntity(at) instanceof CreativeMotorBlockEntity motor) {
                motors.add(String.valueOf(motor.generatedSpeed.getValue()));
            }
        });
        int stands = level.getEntitiesOfClass(ArmorStand.class, new net.minecraft.world.phys.AABB(anchor).inflate(10), e -> e.getTags().contains(Plan.TAG)).size();
        Site site = site(level, anchor);
        String label = level.getBlockEntity(site.labelPos().above()) instanceof HoloProjectorBlockEntity holo ? String.join("|", holo.display().lines().stream().map(line -> line.text()).toList()) : "none";
        String chest = level.getBlockEntity(site.chestPos().above()) instanceof ChestBlockEntity box ? box.getItem(0) + "," + box.getItem(1) : "none";
        return "blocks " + solid + ", motors " + motors + ", stands " + stands + ", label " + label + ", chest " + chest;
    }

    /** The kit (the owner's answer: the player's choice) gives a full Mech, every milestone, and dust and energy to the brim. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theKitUnlocksEverything(GameTestHelper helper) {
        net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 400_100.5, 600, 0.5);
        try {
            com.voidreclaimer.debug.showcase.ShowcaseKit.apply(player, com.voidreclaimer.body.BuiltinBodies.MECH);
            var body = com.voidreclaimer.body.Bodies.data(player);
            helper.assertTrue(body.equals(com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH, true)), "the kit's body is a full Mech: " + body.core());
            var data = com.voidreclaimer.replicator.Replicator.data(player);
            List<String> locked = com.voidreclaimer.replicator.Milestones.all(player.registryAccess()).stream()
                    .filter(entry -> !data.isUnlocked(entry.key())).map(entry -> entry.key().location().toString()).toList();
            helper.assertTrue(locked.isEmpty(), "every milestone is unlocked, not: " + locked);
            float capacity = com.voidreclaimer.dust.DustData.capacity(player);
            var dust = player.getData(com.voidreclaimer.registry.ModAttachments.DUST);
            List<String> short_ = com.voidreclaimer.dust.DustKinds.all(player.registryAccess()).stream()
                    .filter(kind -> dust.get(kind.id()) < capacity).map(kind -> kind.id() + " " + dust.get(kind.id())).toList();
            helper.assertTrue(capacity > 0 && short_.isEmpty(), "every dust is full at " + capacity + ", not: " + short_);
            var energy = player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY);
            helper.assertTrue(energy.energy() == energy.capacity() && energy.capacity() > 0, "energy is full: " + energy);
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /**
     * The sample builds through the real queue: its floor, block and rig are down, its rig's motor stopped (the showcase is idle), its
     * entity spawned, its label and chest up, and it is recorded. Built again it is the same, with one stand, not two.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void anExhibitBuildsIdleAndTheSameTwice(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        BlockPos anchor = new ShowcaseGrid(new BlockPos(400_000, 600, 0)).anchor(Wing.HUB, 0, 1);
        List<String> said = new ArrayList<>();
        ShowcaseBuilder.build(site(level, anchor), said::add);
        whenBuilt(helper, 500, () -> {
            String first = census(level, anchor);
            helper.assertTrue(said.size() == 1 && said.get(0).startsWith("Built test_sample"), "the build reports: " + said);
            helper.assertTrue(level.getBlockState(anchor).is(Blocks.GOLD_BLOCK), "the sample's block is down: " + first);
            helper.assertTrue(first.contains("motors [0]") && first.contains("stands 1") && first.contains("A sample exhibit|Scroll the motor up")
                    && first.contains("water_bucket") && first.contains("creative_motor"), "idle, spawned, labelled and supplied: " + first);
            int parts = PonderStructures.load(level, "press").size();
            helper.assertTrue(ShowcaseState.of(level.getServer()).of("test_sample").filter(built -> built.anchor().equals(anchor)).isPresent(),
                    "the build is recorded");
            // Something left in its room since: a rebuild clears it, and empties the old chest rather than spilling it.
            level.setBlock(anchor.offset(5, 3, 5), Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
            ShowcaseBuilder.build(site(level, anchor), said::add);
            whenBuilt(helper, 500, () -> {
                String second = census(level, anchor);
                helper.assertTrue(second.equals(first), "built again it is the same (" + parts + " rig parts):\n" + first + "\n" + second);
                helper.assertTrue(level.getBlockState(anchor.offset(5, 3, 5)).isAir(), "a rebuild clears what was left in its room");
                int spilled = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(anchor).inflate(12)).size();
                helper.assertTrue(spilled == 0, "a rebuild spills nothing from the old chest: " + spilled + " items lie about");
                BlockPos.betweenClosed(anchor.offset(-8, -2, -8), anchor.offset(7, 8, 7)).forEach(at -> level.removeBlock(at, false));
                helper.succeed();
            });
        });
    }
}
