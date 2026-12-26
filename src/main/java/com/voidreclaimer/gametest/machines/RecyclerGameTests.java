package com.voidreclaimer.gametest.machines;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.contraptions.bearing.BearingContraption;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustFluid;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.recycler.RecyclerBlock;
import com.voidreclaimer.recycler.RecyclerBlockEntity;
import com.voidreclaimer.recycler.RecyclerPages;
import com.voidreclaimer.recycler.RecyclerWork;
import com.voidreclaimer.recycler.Recycling;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataMaps;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.registry.ModSounds;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorData;
import com.voidreclaimer.replicator.ReplicatorJob;
import com.voidreclaimer.replicator.ReplicatorLogic;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** The Recycler ({@link RecyclerBlockEntity}): what it takes and leaves, when it waits, and that no item or dust in it is lost or counted twice. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecyclerGameTests {
    private RecyclerGameTests() {}

    private interface Body {
        void run(ServerLevel level, BlockPos pos, RecyclerBlockEntity recycler);
    }

    /** One with all the power it holds. */
    private static void at(GameTestHelper helper, BlockPos pos, Body body) {
        TestAreas.inLoadedArea(helper, pos, 5, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -2, -1), pos.offset(5, 1, 1))) {
                if (level.getBlockEntity(near) instanceof net.minecraft.world.Clearable holder) {
                    holder.clearContent();
                }
                level.setBlock(near, Blocks.AIR.defaultBlockState(), 3);
            }
            RecyclerBlockEntity recycler = placed(level, pos);
            level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, Direction.NORTH).receiveEnergy(1_000_000, false);
            helper.assertTrue(recycler.storedEnergy() == RecyclerBlockEntity.energyCapacity(), "it took " + recycler.storedEnergy() + " FE");
            body.run(level, pos, recycler);
        });
    }

    private static RecyclerBlockEntity placed(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.RECYCLER.get().defaultBlockState(), 3);
        return (RecyclerBlockEntity) level.getBlockEntity(pos);
    }

    private static IItemHandler items(ServerLevel level, BlockPos pos) {
        return level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
    }

    private static int ticks() {
        return Config.RECYCLER_TICKS.get();
    }

    private static ItemStack item(int count) {
        return new ItemStack(ModItems.DUST_TANK.get(), count);
    }

    /** What the rules say one of {@code stack} gives; the machine must have no other word on it. */
    private static DustCost gives(ServerLevel level, ItemStack stack) {
        return Recycling.of(level.getRecipeManager(), level.registryAccess(), stack).dust();
    }

    private static boolean holds(RecyclerBlockEntity recycler, DustCost each, int times) {
        return Math.abs(recycler.dust().total() - times * each.total()) < 1e-2f
                && each.amounts().entrySet().stream().allMatch(kind -> Math.abs(recycler.dust().get(kind.getKey()) - times * kind.getValue()) < 1e-2f);
    }

    private static int left(RecyclerBlockEntity recycler) {
        return recycler.inventory().getStackInSlot(0).getCount();
    }

    private static int spent(RecyclerBlockEntity recycler) {
        return RecyclerBlockEntity.energyCapacity() - recycler.storedEnergy();
    }

    /** The last word of the key of the first line its goggles say, and Jade too. */
    private static String said(RecyclerBlockEntity recycler) {
        List<Component> lines = new ArrayList<>();
        recycler.addMachineLines(lines);
        String key = ((TranslatableContents) lines.get(0).getContents()).getKey();
        boolean jade = MachineGoggles.forJade(recycler).get(0).equals(lines.get(0));
        return jade ? key.substring(key.lastIndexOf('.') + 1) : "one thing on the goggles and another in Jade";
    }

    /** Puts {@code dust} straight into its tank, by its own save. */
    private static void fill(ServerLevel level, RecyclerBlockEntity recycler, Map<ResourceLocation, Float> dust) {
        CompoundTag tag = recycler.saveWithoutMetadata(level.registryAccess());
        tag.put("held_dust", DustData.CODEC.encodeStart(NbtOps.INSTANCE, new DustData(dust)).getOrThrow());
        recycler.loadWithComponents(tag, level.registryAccess());
    }

    /** Two items: each is used up at the end of its own two seconds and not before, for the rules' dust and 60 FE a tick, and once only. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRecyclerTurnsAnItemIntoItsDustAtTheEndOfItsTime(GameTestHelper helper) {
        at(helper, new BlockPos(1_777_000, 80, 0), (level, pos, recycler) -> {
            DustCost each = gives(level, item(1));
            helper.assertTrue(each.total() > 0f, "a Dust Tank gives nothing");
            helper.assertTrue(items(level, pos).insertItem(0, item(2), false).isEmpty(), "it left some of two Dust Tanks");
            helper.startSequence().thenIdle(ticks() - 5).thenExecute(() -> {
                helper.assertTrue(recycler.status().equals(RecyclerWork.RECYCLING) && left(recycler) == 2 && recycler.dust().total() == 0f,
                        "before its time is up it is " + recycler.status() + " with " + left(recycler) + " left and " + recycler.dust().amounts());
                helper.assertTrue(items(level, pos).extractItem(0, 1, false).isEmpty(), "a pipe took out what is waiting its turn");
            }).thenIdle(10).thenExecute(() -> helper.assertTrue(left(recycler) == 1 && holds(recycler, each, 1),
                    "after one item's time " + left(recycler) + " are left and it holds " + recycler.dust().amounts() + ", not " + each.amounts())
            ).thenIdle(2 * ticks()).thenExecute(() -> {
                helper.assertTrue(left(recycler) == 0 && holds(recycler, each, 2), "in the end " + left(recycler) + " are left and it holds " + recycler.dust().amounts());
                helper.assertTrue(spent(recycler) == 2 * ticks() * Config.RECYCLER_ENERGY.get(), "two items, and idling after them, took " + spent(recycler) + " FE");
                helper.assertTrue(said(recycler).equals(RecyclerWork.EMPTY), "empty, it says " + said(recycler));
            }).thenSucceed();
        });
    }

    /**
     * Its lights are on and it is silent while it works; it grinds and drops its gravel once as an item ends, and the clients
     * are told of that end at once, or their rollers would turn on an item that is gone. After its work the lights go out.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRecyclerIsLitAtWorkAndHeardAsAnItemEnds(GameTestHelper helper) {
        at(helper, new BlockPos(1_988_000, 80, 0), (level, pos, recycler) -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 0.5);
            var heard = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSoundPacket.class);
            List<CompoundTag> told = TestPlayers.blockEntityUpdates(player, pos);
            int[] tellings = new int[1];
            int[] loudest = new int[1];
            helper.startSequence().thenIdle(3).thenExecute(() -> {
                helper.assertTrue(!level.getBlockState(pos).getValue(RecyclerBlock.LIT) && heard.isEmpty(), "with nothing to do it is lit, or heard: " + heard.size());
                items(level, pos).insertItem(0, item(1), false);
            }).thenIdle(3).thenExecute(() -> {
                helper.assertTrue(level.getBlockState(pos).getValue(RecyclerBlock.LIT), "it is dark at work");
                helper.assertTrue(level.getBlockEntity(pos) == recycler && left(recycler) == 1, "lit, it lost its item");
            }).thenWaitUntil(() -> {
                loudest[0] = left(recycler) == 0 ? loudest[0] : heard.size();
                tellings[0] = left(recycler) == 0 ? tellings[0] : told.size();
                helper.assertTrue(left(recycler) == 0, "it is still " + recycler.status());
            }).thenIdle(2).thenExecute(() -> {
                helper.assertTrue(told.size() > tellings[0] && told.getLast().getString("recycler_status").equals(RecyclerWork.EMPTY),
                        "two ticks after the item's end the clients were told " + (told.isEmpty() ? "nothing" : told.getLast().getString("recycler_status")));
                helper.assertTrue(loudest[0] == 0, "at work, before its item ended, it was heard " + loudest[0] + " times");
                int ground = times(heard, ModSounds.RECYCLER_GRIND.get());
                helper.assertTrue(ground == 1 && times(heard, ModSounds.RECYCLER_DONE.get()) == 1,
                        "for one item it ground " + ground + " times and ended " + times(heard, ModSounds.RECYCLER_DONE.get()) + " times");
                helper.assertTrue(level.getBlockState(pos).getValue(RecyclerBlock.LIT), "its lights went out at once: a slow feed would flicker");
            }).thenIdle(com.voidreclaimer.machine.press.PressMotion.LIGHT_TICKS + 3).thenExecute(() -> {
                helper.assertTrue(!level.getBlockState(pos).getValue(RecyclerBlock.LIT), "it stays lit after its work");
                TestPlayers.stopRecording(player);
                level.getServer().getPlayerList().remove(player);
            }).thenSucceed();
        });
    }

    private static int times(List<net.minecraft.network.protocol.Packet<?>> heard, net.minecraft.sounds.SoundEvent sound) {
        return (int) heard.stream().filter(packet -> packet instanceof net.minecraft.network.protocol.game.ClientboundSoundPacket played && played.getSound().value() == sound).count();
    }

    /** Each thing it refuses stays whole in the slot at no cost, its goggles say which reason it is, and a hopper below takes it out. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aRecyclerLeavesWhatItRefusesAndSaysWhy(GameTestHelper helper) {
        at(helper, new BlockPos(1_777_040, 80, 0), (level, pos, recycler) -> {
            ItemStack full = item(1);
            full.set(ModDataComponents.HELD_DUST.get(), DustData.of(1f, 0f, 0f, 0f));
            Map<String, ItemStack> refused = new LinkedHashMap<>();
            refused.put(RecyclerWork.HOLDS_SOMETHING, full);
            refused.put(RecyclerWork.NO_WORTH, new ItemStack(Items.STONE, 3));
            refused.put(RecyclerWork.KEPT_OUT, new ItemStack(ModItems.SURVEY_PROBE.get()));
            GameTestSequence steps = helper.startSequence();
            refused.forEach((why, stack) -> steps.thenExecute(() -> {
                level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 3);
                recycler.inventory().setStackInSlot(0, stack.copy());
            }).thenIdle(ticks() + 5).thenExecute(() -> {
                helper.assertTrue(said(recycler).equals(why) && recycler.status().equals(why), "of " + stack + " it says " + said(recycler) + ", not " + why);
                helper.assertTrue(ItemStack.matches(recycler.inventory().getStackInSlot(0), stack), "it left " + recycler.inventory().getStackInSlot(0) + " of " + stack);
                helper.assertTrue(recycler.dust().total() == 0f && spent(recycler) == 0, stack + " gave " + recycler.dust().amounts() + " for " + spent(recycler) + " FE");
                level.setBlock(pos.below(), Blocks.HOPPER.defaultBlockState(), 3);
            }).thenWaitUntil(() -> {
                HopperBlockEntity hopper = (HopperBlockEntity) level.getBlockEntity(pos.below());
                helper.assertTrue(left(recycler) == 0 && hopper.countItem(stack.getItem()) == stack.getCount(), "the hopper below has not taken out " + stack);
            }));
            steps.thenSucceed();
        });
    }

    /** An issued part is the one thing used up for no dust, and it says so while it works. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRecyclerTakesAnIssuedPartForNothing(GameTestHelper helper) {
        at(helper, new BlockPos(1_777_080, 80, 0), (level, pos, recycler) -> {
            recycler.inventory().setStackInSlot(0, IssuedParts.issue(new ItemStack(ModItems.DUST_SENSOR.get()), 3));
            helper.startSequence().thenIdle(ticks() - 5)
                    .thenExecute(() -> helper.assertTrue(left(recycler) == 1 && said(recycler).equals(RecyclerWork.TAKING_ISSUED), "at work on an issued part it says " + said(recycler)))
                    .thenIdle(10).thenExecute(() -> helper.assertTrue(left(recycler) == 0 && recycler.dust().total() == 0f,
                            left(recycler) + " issued parts are left, for " + recycler.dust().amounts())).thenSucceed();
        });
    }

    /** With room for half an item's dust it takes neither the item nor power, and says so; once a pipe has made room it takes it for all of its dust. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRecyclerTakesNothingUntilAllOfTheDustFits(GameTestHelper helper) {
        at(helper, new BlockPos(1_777_120, 80, 0), (level, pos, recycler) -> {
            DustCost each = gives(level, item(1));
            ResourceLocation kind = each.amounts().keySet().iterator().next();
            float before = RecyclerBlockEntity.capacity() - each.get(kind) / 2f;
            fill(level, recycler, Map.of(kind, before));
            items(level, pos).insertItem(0, item(1), false);
            helper.startSequence().thenIdle(ticks() + 5).thenExecute(() -> {
                helper.assertTrue(said(recycler).equals(RecyclerWork.FULL), "with no room for the dust it says " + said(recycler));
                helper.assertTrue(left(recycler) == 1 && recycler.dust().total() == before && spent(recycler) == 0,
                        left(recycler) + " items left, " + recycler.dust().amounts() + " held, " + spent(recycler) + " FE spent");
                FluidStack out = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.DOWN).drain(DustFluid.stack(kind, 100f), IFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(out.getAmount() == DustFluid.millibuckets(100f), "a pipe drew " + out);
            }).thenIdle(ticks() + 5).thenExecute(() -> helper.assertTrue(left(recycler) == 0 && Math.abs(recycler.dust().total() - (before - 100f + each.total())) < 1e-2f,
                    "with room again " + left(recycler) + " items are left and it holds " + recycler.dust().amounts())).thenSucceed();
        });
    }

    /** A redstone signal holds the work where it is, and it goes on when the signal ends. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void redstoneStopsARecycler(GameTestHelper helper) {
        at(helper, new BlockPos(1_777_160, 80, 0), (level, pos, recycler) -> {
            items(level, pos).insertItem(0, item(1), false);
            float[] at = new float[1];
            helper.startSequence().thenIdle(ticks() / 2).thenExecute(() -> {
                level.setBlock(pos.north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                at[0] = recycler.progress();
            }).thenIdle(ticks()).thenExecute(() -> {
                helper.assertTrue(left(recycler) == 1 && said(recycler).equals(RecyclerWork.REDSTONE) && at[0] > 0f && recycler.progress() <= at[0] + 0.05f,
                        "with a signal it says " + said(recycler) + ", from " + at[0] + " to " + recycler.progress());
                level.setBlock(pos.north(), Blocks.AIR.defaultBlockState(), 3);
            }).thenIdle(ticks() / 2 + 5).thenExecute(() -> helper.assertTrue(left(recycler) == 0, "the signal gone, it did not go on from where it was")).thenSucceed();
        });
    }

    /** Power that runs out in the middle of an item leaves the item whole and the work where it is; with power again it goes on. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRecyclerWaitsForPower(GameTestHelper helper) {
        at(helper, new BlockPos(1_777_520, 80, 0), (level, pos, full) -> {
            RecyclerBlockEntity recycler = placed(level, pos);
            int half = ticks() / 2;
            recycler.energy().receiveEnergy(half * Config.RECYCLER_ENERGY.get(), false);
            items(level, pos).insertItem(0, item(1), false);
            helper.startSequence().thenIdle(ticks() + 5).thenExecute(() -> {
                helper.assertTrue(said(recycler).equals(RecyclerWork.NO_POWER) && left(recycler) == 1 && recycler.dust().total() == 0f && recycler.progress() == half / (float) ticks(),
                        "with power for half an item it says " + said(recycler) + " at " + recycler.progress() + ", " + left(recycler) + " left");
                recycler.energy().receiveEnergy(half * Config.RECYCLER_ENERGY.get(), false);
            }).thenIdle(half + 5).thenExecute(() -> helper.assertTrue(left(recycler) == 0 && recycler.storedEnergy() == 0, "with the rest of its power it is " + recycler.status())).thenSucceed();
        });
    }

    /** {@code ItemRecycleEvent}: a listener refuses an item, is asked again and lets it go, gives it other dust, or takes all of its dust away, which refuses it. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void anAddonRefusesAnItemOrChangesItsDust(GameTestHelper helper) {
        at(helper, new BlockPos(1_777_200, 80, 0), (level, pos, recycler) -> {
            List<String> asked = new CopyOnWriteArrayList<>();
            TestEventListeners.RECYCLE_ASKED.put(pos, asked);
            TestEventListeners.RECYCLE_REFUSED.add(pos);
            TestEventListeners.RECYCLE_DUST.remove(pos);
            recycler.inventory().setStackInSlot(0, new ItemStack(Items.STONE));
            helper.startSequence().thenIdle(3).thenExecute(() -> {
                helper.assertTrue(asked.isEmpty(), "it was asked about stone: " + asked);
                recycler.inventory().setStackInSlot(0, item(2));
            }).thenIdle(ticks() + 5).thenExecute(() -> {
                helper.assertTrue(said(recycler).equals(RecyclerWork.REFUSED) && left(recycler) == 2 && spent(recycler) == 0, "refused, it says " + said(recycler) + " with " + left(recycler) + " left");
                helper.assertTrue(asked.equals(List.of(item(1) + " " + new java.util.TreeMap<>(gives(level, item(1)).amounts()))), "it was asked " + asked);
                TestEventListeners.RECYCLE_REFUSED.remove(pos);
                TestEventListeners.RECYCLE_DUST.put(pos, Map.of(DustKinds.COMET, 5f));
            }).thenWaitUntil(() -> helper.assertTrue(left(recycler) == 1, "let go, it is " + recycler.status())).thenExecute(() -> {
                helper.assertTrue(recycler.dust().amounts().equals(Map.of(DustKinds.COMET, 5f)), "it gave " + recycler.dust().amounts() + ", not the listener's");
                TestEventListeners.RECYCLE_DUST.put(pos, Map.of());
                recycler.inventory().setStackInSlot(0, item(3));
                recycler.inventory().setStackInSlot(0, new ItemStack(ModItems.RELIC_SCRAP.get()));
            }).thenIdle(ticks() + 5).thenExecute(() -> {
                helper.assertTrue(said(recycler).equals(RecyclerWork.REFUSED) && left(recycler) == 1 && recycler.dust().total() == 5f,
                        "with its dust taken away it says " + said(recycler) + ", " + left(recycler) + " left");
                TestEventListeners.RECYCLE_DUST.remove(pos);
                TestEventListeners.RECYCLE_ASKED.remove(pos);
            }).thenSucceed();
        });
    }

    /** A hopper feeds it, and a Create pump carries its dust into a Create tank with its kind; none of it is lost on the way. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aHopperFeedsARecyclerAndAPumpEmptiesIt(GameTestHelper helper) {
        at(helper, new BlockPos(1_777_240, 80, 0), (level, pos, recycler) -> {
            TestEventListeners.RECYCLE_DUST.put(pos, Map.of(DustKinds.CARBON, 5f));
            level.setBlock(pos.above(), Blocks.HOPPER.defaultBlockState(), 3);
            HopperBlockEntity in = (HopperBlockEntity) level.getBlockEntity(pos.above());
            in.setItem(0, item(2));
            BlockPos pipe = pos.east(), pump = pipe.east(), into = pump.east(), cog = pump.below(), motor = cog.east();
            level.setBlock(pipe, AllBlocks.FLUID_PIPE.getDefaultState(), 3);
            level.setBlock(into, AllBlocks.FLUID_TANK.getDefaultState(), 3);
            level.setBlock(pump, AllBlocks.MECHANICAL_PUMP.getDefaultState().setValue(PumpBlock.FACING, Direction.EAST), 3);
            level.setBlock(cog, AllBlocks.COGWHEEL.getDefaultState().setValue(CogWheelBlock.AXIS, Direction.Axis.X), 3);
            level.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.WEST), 3);
            helper.startSequence().thenWaitUntil(() -> {
                FluidStack got = level.getCapability(Capabilities.FluidHandler.BLOCK, into, null).getFluidInTank(0);
                helper.assertTrue(in.isEmpty() && left(recycler) == 0 && recycler.dust().total() < 0.05f && DustFluid.dust(got.getAmount()) > 9.9f,
                        "the Create tank holds " + got.getAmount() + " mB, the Recycler " + recycler.dust().amounts() + " and " + left(recycler) + " items");
                helper.assertTrue(DustFluid.kindOf(got).equals(java.util.Optional.of(DustKinds.CARBON)), "the Create tank holds " + DustFluid.kindOf(got));
            }).thenExecute(() -> {
                TestEventListeners.RECYCLE_DUST.remove(pos);
                IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
                helper.assertTrue(tank.fill(DustFluid.stack(DustKinds.CARBON, 1f), IFluidHandler.FluidAction.EXECUTE) == 0, "a pipe put dust into it");
                for (BlockPos at : List.of(pump, motor, cog, pipe, into, pos.above())) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            }).thenSucceed();
        });
    }

    /** Saved in the middle of an item, the slot, the work done, the power and the dust come back, dust of a kind no mod here knows too; the item is taken once. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRecyclerLoadsAsItWasSavedInTheMiddleOfAnItem(GameTestHelper helper) {
        at(helper, new BlockPos(1_777_280, 80, 0), (level, pos, recycler) -> {
            ResourceLocation gone = ResourceLocation.fromNamespaceAndPath("gone_mod", "glitter");
            DustCost each = gives(level, item(1));
            fill(level, recycler, Map.of(gone, 3f));
            items(level, pos).insertItem(0, item(2), false);
            helper.startSequence().thenIdle(ticks() / 2 + 5).thenExecute(() -> {
                recycler.setEnabled(false);
                CompoundTag saved = recycler.saveWithoutMetadata(level.registryAccess());
                float progress = recycler.progress();
                int energy = recycler.storedEnergy();
                helper.assertTrue(progress > 0.4f && left(recycler) == 2, "the item to save is at " + progress);
                recycler.clearContent();
                RecyclerBlockEntity loaded = placed(level, pos);
                helper.assertTrue(loaded != recycler && loaded.storedEnergy() == 0, "the new Recycler is the old one");
                loaded.loadWithComponents(saved, level.registryAccess());
                helper.assertTrue(loaded.progress() == progress && loaded.storedEnergy() == energy && !loaded.enabled() && left(loaded) == 2,
                        "it came back at " + loaded.progress() + " with " + loaded.storedEnergy() + " FE and " + left(loaded) + " items");
                loaded.setEnabled(true);
            }).thenIdle(ticks() / 2 + 2).thenExecute(() -> {
                RecyclerBlockEntity loaded = (RecyclerBlockEntity) level.getBlockEntity(pos);
                helper.assertTrue(left(loaded) == 1, "the item did not go on from where it was: " + loaded.status() + " at " + loaded.progress() + ", " + left(loaded) + " left");
                helper.assertTrue(loaded.dust().get(gone) == 3f && Math.abs(loaded.dust().total() - 3f - each.total()) < 1e-2f, "it holds " + loaded.dust().amounts());
            }).thenSucceed();
        });
    }

    /** Taken up by a bearing in the middle of an item and set down again, it has all it had, and nothing fell out. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRecyclerOnAContraptionKeepsWhatItHolds(GameTestHelper helper) {
        at(helper, new BlockPos(1_777_320, 80, 0), (level, pos, recycler) -> {
            fill(level, recycler, Map.of(DustKinds.ICE, 7f));
            items(level, pos).insertItem(0, item(4), false);
            helper.startSequence().thenIdle(ticks() / 2).thenExecute(() -> {
                float progress = recycler.progress();
                BlockPos bearing = pos.below();
                level.setBlock(bearing, AllBlocks.MECHANICAL_BEARING.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP), 3);
                BearingContraption contraption = new BearingContraption(false, Direction.UP);
                try {
                    helper.assertTrue(contraption.assemble(level, bearing), "the bearing took nothing up");
                } catch (AssemblyException e) {
                    helper.fail("the bearing could not take it up: " + e.getMessage());
                }
                contraption.removeBlocksFromWorld(level, BlockPos.ZERO);
                contraption.getStorage().initialize();
                helper.assertTrue(level.getBlockState(pos).isAir(), "it stayed in the world");
                contraption.addBlocksToWorld(level, new StructureTransform(contraption.anchor, Direction.Axis.Y, Rotation.NONE, Mirror.NONE));
                RecyclerBlockEntity back = (RecyclerBlockEntity) level.getBlockEntity(pos);
                helper.assertTrue(back != recycler && left(back) == 4 && back.dust().get(DustKinds.ICE) == 7f && back.progress() == progress && progress > 0f,
                        "it came back with " + left(back) + " items, " + back.dust().amounts() + ", at " + back.progress() + ", not " + progress);
                var fell = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(4));
                level.setBlock(bearing, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(fell.isEmpty(), "it dropped " + fell);
            }).thenSucceed();
        });
    }

    /** Broken by a player, its item carries its dust, and placed again it holds it. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBrokenRecyclerKeepsItsDustOnItsItem(GameTestHelper helper) {
        at(helper, new BlockPos(1_777_360, 80, 0), (level, pos, recycler) -> {
            fill(level, recycler, Map.of(DustKinds.CARBON, 12f));
            var drops = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(pos), level, pos, recycler);
            helper.assertTrue(drops.size() == 1 && drops.get(0).is(ModItems.RECYCLER.get()), "it drops " + drops);
            DustData carried = drops.get(0).get(ModDataComponents.HELD_DUST.get());
            helper.assertTrue(carried != null && carried.get(DustKinds.CARBON) == 12f, "its item carries " + carried);
            RecyclerBlockEntity again = placed(level, pos);
            again.applyComponentsFromItemStack(drops.get(0));
            helper.assertTrue(again.dust().get(DustKinds.CARBON) == 12f, "placed again it holds " + again.dust().amounts());
            helper.succeed();
        });
    }

    private static void click(ServerPlayer player, ServerLevel level, BlockPos pos) {
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false));
    }

    /** A click puts in what is held; an empty hand takes back what is refused, before the dust, and then the dust into the reserve. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRecyclerIsWorkedByHand(GameTestHelper helper) {
        at(helper, new BlockPos(1_777_400, 80, 0), (level, pos, recycler) -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            player.setData(ModAttachments.DUST, DustData.EMPTY);
            DustCost each = gives(level, item(1));
            player.setItemInHand(InteractionHand.MAIN_HAND, item(1));
            click(player, level, pos);
            helper.assertTrue(left(recycler) == 1 && player.getMainHandItem().isEmpty(), "a click left " + player.getMainHandItem() + " in the hand");
            helper.startSequence().thenIdle(ticks() + 5).thenExecute(() -> {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 5));
                click(player, level, pos);
            }).thenIdle(2).thenExecute(() -> {
                click(player, level, pos);
                helper.assertTrue(player.getMainHandItem().is(Items.STONE) && player.getMainHandItem().getCount() == 5 && left(recycler) == 0 && holds(recycler, each, 1),
                        "an empty hand took back " + player.getMainHandItem() + " and left " + recycler.dust().amounts());
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                click(player, level, pos);
                float got = player.getData(ModAttachments.DUST).total();
                helper.assertTrue(recycler.dust().total() < 1e-3f && Math.abs(got - each.total()) < 1e-2f, "the body took " + got + " dust, " + recycler.dust().amounts() + " is left");
                level.getServer().getPlayerList().remove(player);
            }).thenSucceed();
        });
    }

    /** Taken off and changed for another, the work done on the first item counts for nothing on the second. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void workOnOneItemCountsForNothingOnAnother(GameTestHelper helper) {
        at(helper, new BlockPos(1_777_440, 80, 0), (level, pos, recycler) -> {
            items(level, pos).insertItem(0, item(1), false);
            helper.startSequence().thenIdle(ticks() - 8).thenExecute(() -> {
                helper.assertTrue(recycler.progress() > 0.6f, "it is only at " + recycler.progress());
                recycler.inventory().setStackInSlot(0, new ItemStack(ModItems.RELIC_SCRAP.get()));
            }).thenIdle(ticks() - 8).thenExecute(() -> helper.assertTrue(left(recycler) == 1 && recycler.dust().total() == 0f, "the second item went on the first one's time"))
                    .thenIdle(12).thenExecute(() -> helper.assertTrue(left(recycler) == 0 && holds(recycler, gives(level, new ItemStack(ModItems.RELIC_SCRAP.get())), 1),
                            "it holds " + recycler.dust().amounts() + " for the second item")).thenSucceed();
        });
    }

    /** A stack in the off hand stays there when an empty main hand clicks; the action bar says why an item put in is refused, or that an issued part gives nothing. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aRecyclerLeavesTheOffHandAloneAndSaysWhatAClickDid(GameTestHelper helper) {
        at(helper, new BlockPos(1_777_560, 80, 0), (level, pos, recycler) -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            var hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, true);
            player.setItemInHand(InteractionHand.OFF_HAND, item(64));
            click(player, level, pos);
            player.gameMode.useItemOn(player, level, player.getOffhandItem(), InteractionHand.OFF_HAND, hit);
            helper.assertTrue(left(recycler) == 0, "the off hand put " + left(recycler) + " in");
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            var said = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE));
            click(player, level, pos);
            helper.assertTrue(told(said, "Not taken: it gives no dust"), "for stone the action bar said " + said);
            click(player, level, pos);
            helper.assertTrue(player.getMainHandItem().is(Items.STONE) && left(recycler) == 0, "an empty hand left the stone in");
            said.clear();
            player.setItemInHand(InteractionHand.MAIN_HAND, item(1));
            click(player, level, pos);
            helper.assertTrue(said.isEmpty(), "for an item that gives dust the action bar said " + said);
            // Nothing refused and no dust to take: the hand has back what waits its turn.
            click(player, level, pos);
            helper.assertTrue(left(recycler) == 0 && player.getMainHandItem().getCount() == 1, "an empty hand did not take back the item that waits");
            TestPlayers.stopRecording(player);
            level.getServer().getPlayerList().remove(player);
            helper.succeed();
        });
    }

    private static boolean told(List<net.minecraft.network.protocol.Packet<?>> said, String line) {
        return said.stream().anyMatch(packet -> packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket chat
                && chat.overlay() && chat.content().getString().equals(line));
    }

    /** A listener that throws at a click leaves no answer: not the last item's, by which this one would be used up, and it is asked again. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aListenerThatThrowsLeavesNoOldAnswer(GameTestHelper helper) {
        at(helper, new BlockPos(1_777_600, 80, 0), (level, pos, recycler) -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            ItemStack scrap = new ItemStack(ModItems.RELIC_SCRAP.get());
            recycler.inventory().setStackInSlot(0, item(1));
            helper.startSequence().thenIdle(5).thenExecute(() -> {
                recycler.inventory().setStackInSlot(0, ItemStack.EMPTY);
                TestEventListeners.RECYCLE_THROWS.add(pos);
                player.setItemInHand(InteractionHand.MAIN_HAND, scrap.copy());
                try {
                    click(player, level, pos);
                    helper.fail("the listener did not throw");
                } catch (IllegalStateException thrown) {
                    // the game logs it and carries on, as it does for a click
                }
                level.getServer().getPlayerList().remove(player);
            }).thenIdle(ticks() + 5).thenExecute(() -> helper.assertTrue(left(recycler) == 0 && holds(recycler, gives(level, scrap), 1),
                    "it says " + recycler.status() + ", holds " + left(recycler) + " and gave " + recycler.dust().amounts())).thenSucceed();
        });
    }

    /** The Replicator refuses it before Expansion, and then makes one Recycler for the wheel, the components and the 40 dust, all of them used. */
    @GameTest(template = "empty")
    public static void theReplicatorMakesARecyclerFromExpansionOn(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_961_000.5, 80, 0.5);
        try {
            ResourceLocation recipe = VoidReclaimer.id("replicator/recycler");
            player.getInventory().clearContent();
            List.of(new ItemStack(ModMaterials.POWER_CELL.get()), new ItemStack(ModMaterials.CIRCUIT.get(), 2), new ItemStack(ModMaterials.PLATE.get(), 4))
                    .forEach(player.getInventory()::add);
            player.setData(ModAttachments.DUST, DustData.of(20, 10, 0, 10));
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.AWAKENING).withUnlocked(Milestones.FIRST_DUST)
                    .withUnlocked(Milestones.FIRST_STRUCTURE).withUnlocked(Milestones.DIVERSIFIED));
            ReplicatorLogic.QueueResult early = Replicator.queue(player, recipe);
            helper.assertTrue(early == ReplicatorLogic.QueueResult.LOCKED, "before Expansion: " + early);
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.EXPANSION));
            ReplicatorLogic.QueueResult noWheel = Replicator.queue(player, recipe);
            helper.assertTrue(noWheel == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS && player.getInventory().countItem(ModMaterials.PLATE.get()) == 4,
                    "with no Crushing Wheel: " + noWheel + ", plates left " + player.getInventory().countItem(ModMaterials.PLATE.get()));
            player.getInventory().add(new ItemStack(AllBlocks.CRUSHING_WHEEL.get()));
            ReplicatorLogic.QueueResult whole = Replicator.queue(player, recipe);
            helper.assertTrue(whole == ReplicatorLogic.QueueResult.QUEUED, "with all of it: " + whole);
            // Skip to the last tick of the job.
            ReplicatorData data = Replicator.data(player);
            ReplicatorJob job = data.jobs().get(0);
            Replicator.store(player, data.withJobs(List.of(job.withProgress(job.total() - 1))));
            player.doTick();
            player.doTick();
            helper.assertTrue(player.getInventory().countItem(ModItems.RECYCLER.get()) == 1, "no Recycler was delivered");
            for (Item used : List.of(AllBlocks.CRUSHING_WHEEL.get().asItem(), ModMaterials.POWER_CELL.get(), ModMaterials.CIRCUIT.get(), ModMaterials.PLATE.get())) {
                helper.assertTrue(player.getInventory().countItem(used) == 0, used + " was not used");
            }
            helper.assertTrue(player.getData(ModAttachments.DUST).total() < 1e-3f, "dust left: " + player.getData(ModAttachments.DUST).amounts());
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** JEI's page of the Recycler itself, which no longer comes from the Creative inventory alone: the block takes one and gives that dust for that energy. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRecyclerGivesWhatItsJeiPageSays(GameTestHelper helper) {
        at(helper, new BlockPos(1_962_000, 80, 0), (level, pos, recycler) -> {
            List<RecyclerPages.Entry> pages = pages(level, RecyclerBlockEntity.capacity()).stream().filter(entry -> entry.item().is(ModItems.RECYCLER.get())).toList();
            helper.assertTrue(pages.size() == 1, pages.size() + " pages for the Recycler");
            RecyclerPages.Entry page = pages.get(0);
            recycler.inventory().setStackInSlot(0, page.item().copy());
            helper.startSequence().thenIdle(ticks() + 10).thenExecute(() -> {
                helper.assertTrue(left(recycler) == 0 && holds(recycler, page.dust(), 1), "it gave " + recycler.dust().amounts() + ", and its page says " + page.dust().amounts());
                helper.assertTrue(spent(recycler) == RecyclerPages.energy(), "it took " + spent(recycler) + " FE, and its page says " + RecyclerPages.energy());
                helper.assertTrue(RecyclerPages.seconds() * 20f == ticks(), "its page says " + RecyclerPages.seconds() + " s");
            }).thenSucceed();
        });
    }

    /** JEI lists nothing the Recycler would leave or take for nothing: not what the tag keeps out, has no worth, or gives more than the tank holds. */
    @GameTest(template = "empty")
    public static void jeiListsNothingTheRecyclerRefuses(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long start = System.nanoTime();
        List<RecyclerPages.Entry> pages = pages(level, RecyclerBlockEntity.capacity());
        VoidReclaimer.LOGGER.info("[recycler] {} pages in {} ms, the most kinds in one {}", pages.size(), (System.nanoTime() - start) / 1_000_000,
                pages.stream().mapToInt(entry -> entry.dust().amounts().size()).max().orElse(0));
        List<Item> listed = pages.stream().map(entry -> entry.item().getItem()).toList();
        helper.assertTrue(listed.contains(ModItems.DUST_TANK.get()) && listed.contains(AllBlocks.CRUSHING_WHEEL.get().asItem()), "a Dust Tank or a Crushing Wheel is not listed");
        for (Item refused : List.of(ModItems.SURVEY_PROBE.get(), Items.GOLD_INGOT, Items.AIR)) {
            helper.assertTrue(!listed.contains(refused), refused + " is listed");
        }
        for (RecyclerPages.Entry entry : pages) {
            helper.assertTrue(entry.dust().total() > 0f, entry.item() + " is listed for no dust");
        }
        float most = gives(level, item(1)).amounts().values().stream().max(Float::compare).orElseThrow();
        helper.assertTrue(pages(level, most * 0.9f).stream().noneMatch(entry -> entry.item().is(ModItems.DUST_TANK.get())),
                "a Dust Tank is listed for a tank that can't hold what it gives");
        helper.succeed();
    }

    private static List<RecyclerPages.Entry> pages(ServerLevel level, float capacity) {
        return RecyclerPages.list(level.getRecipeManager(), level.registryAccess(), capacity);
    }

    /** What no recipe makes is priced by a data map the server alone reads from its packs: a client is sent it, or a server's players miss those pages. */
    @GameTest(template = "empty")
    public static void clientsAreSentTheSalvageValues(GameTestHelper helper) {
        helper.assertTrue(ModDataMaps.SALVAGE_VALUE.networkCodec() != null, "salvage_value is not sent to clients");
        helper.assertTrue(!ModDataMaps.SALVAGE_VALUE.mandatorySync(), "a client without it could not join");
        helper.succeed();
    }
}
