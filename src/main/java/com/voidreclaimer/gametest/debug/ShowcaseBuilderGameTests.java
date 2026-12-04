package com.voidreclaimer.gametest.debug;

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
import com.voidreclaimer.debug.showcase.Tour;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.gametest.ShowcaseChecks;
import com.voidreclaimer.gametest.TestPlayers;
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

    /**
     * {@code showcase what} (i090): the ore looked at is named and lit on its group's projector, the rest plain; asking about one in another
     * group puts the first back. Each projector names its group left to right as a visitor at the front sees it: east first.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void showcaseWhatNamesTheBlockLookedAt(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        Exhibit ores = com.voidreclaimer.debug.showcase.Showcase.byId("blocks_ores").orElseThrow();
        Site site = com.voidreclaimer.debug.showcase.Showcase.site(level.getServer(), ores, new ShowcaseGrid(new BlockPos(400_000, 600, 60_000)), null, Set.of());
        ShowcaseChecks.build(helper, site, said -> {
            java.util.Map<String, BlockPos> named = new java.util.HashMap<>();
            List<HoloProjectorBlockEntity> projectors = new ArrayList<>();
            net.minecraft.world.level.levelgen.structure.BoundingBox room = site.bounds();
            BlockPos.betweenClosed(room.minX(), room.minY(), room.minZ(), room.maxX(), room.maxY(), room.maxZ()).forEach(at -> {
                String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).getPath();
                if (path.startsWith("asteroid_") && path.endsWith("_ore")) {
                    named.put(new ItemStack(level.getBlockState(at).getBlock()).getHoverName().getString(), at.immutable());
                }
                if (level.getBlockEntity(at) instanceof HoloProjectorBlockEntity holo && !holo.display().lines().isEmpty()
                        && holo.display().lines().get(0).text().equals("Left to right:")) {
                    projectors.add(holo);
                }
            });
            projectors.sort(java.util.Comparator.comparingInt((HoloProjectorBlockEntity holo) -> holo.getBlockPos().getZ()).thenComparingInt(holo -> -holo.getBlockPos().getX()));
            helper.assertTrue(projectors.size() >= 2, "the ores gallery has two groups or more: " + projectors.size() + " projectors, ores " + named.keySet());
            List<String> first = texts(projectors.get(0));
            List<String> second = texts(projectors.get(1));
            BlockPos leftmost = named.get(first.get(1));
            BlockPos rightmost = named.get(first.get(first.size() - 1));
            helper.assertTrue(leftmost != null && rightmost != null && leftmost.getX() > rightmost.getX(),
                    "a group is named from the visitor's left (east) to their right: " + first + " at " + leftmost + " and " + rightmost);
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 600, 0.5);
            try {
                String middle = first.get(2);
                helper.assertTrue(lookAt(player, named.get(middle), site).equals(new Tour.Answer(true, middle + " (blocks_ores, lit on its label)")),
                        "the second ore is named: " + Tour.what(player, exhibit -> exhibit.id().equals("blocks_ores") ? site : null));
                helper.assertTrue(colours(projectors.get(0)).equals(List.of(false, false, true, false).subList(0, first.size())) && !colours(projectors.get(1)).contains(true),
                        "only its line is lit: " + colours(projectors.get(0)) + " and " + colours(projectors.get(1)));
                String other = second.get(1);
                Tour.Answer next = lookAt(player, named.get(other), site);
                helper.assertTrue(next.named() && next.text().startsWith(other), "an ore of the next group is named: " + next);
                helper.assertTrue(!colours(projectors.get(0)).contains(true) && colours(projectors.get(1)).get(1),
                        "the first is plain again and the new one lit: " + colours(projectors.get(0)) + " and " + colours(projectors.get(1)));
                player.moveTo(player.getX(), player.getY(), player.getZ(), 0f, -90f);
                Tour.Answer none = Tour.what(player, exhibit -> exhibit.id().equals("blocks_ores") ? site : null);
                helper.assertTrue(!none.named(), "looking at the sky names nothing: " + none);
            } finally {
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /** Stands {@code player} three blocks in front (north) of {@code block}, its eyes level with it, looking at it, and asks what it is. */
    private static Tour.Answer lookAt(net.minecraft.server.level.ServerPlayer player, BlockPos block, Site site) {
        player.moveTo(block.getX() + 0.5, block.getY() + 0.5 - player.getEyeHeight(), block.getZ() - 2.5, 0f, 0f);
        return Tour.what(player, exhibit -> exhibit.id().equals(site.exhibit().id()) ? site : null);
    }

    private static List<String> texts(HoloProjectorBlockEntity holo) {
        return holo.display().lines().stream().map(line -> line.text()).toList();
    }

    /** Which of its lines are lit. */
    private static List<Boolean> colours(HoloProjectorBlockEntity holo) {
        return holo.display().lines().stream().map(line -> line.color() == Tour.WHAT_LIT).toList();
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
