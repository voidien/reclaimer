package com.voidreclaimer.gametest.body;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.lifter.LifterLoad;
import com.voidreclaimer.body.lifter.Lifters;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.GameTestFilter;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import java.util.function.Consumer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A Diver with a Lifter before a chest of diamonds, for the Lifter's tests: the block it lifts, and where every diamond is. */
final class LifterRig {
    static final String BACK = "pack";
    static final int DIAMONDS = 77;
    static final int EMERALDS = 5;

    final GameTestHelper helper;
    final ServerLevel level;
    final ServerPlayer player;
    /** The chest; a stone stands three blocks east of it, to set things down on. */
    final BlockPos home;

    private LifterRig(GameTestHelper helper, ServerPlayer player, BlockPos home) {
        this.helper = helper;
        this.level = player.serverLevel();
        this.player = player;
        this.home = home;
    }

    /** Builds one at {@code home}, the middle of a chunk, and hands it on once the chunks are loaded. */
    static void at(GameTestHelper helper, BlockPos home, Consumer<LifterRig> body) {
        TestAreas.inEntityTickingArea(helper, home, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, home.getX() + 0.5, home.getY(), home.getZ() + 3.5);
            body.accept(of(helper, player, home).build());
        });
    }

    static LifterRig of(GameTestHelper helper, ServerPlayer player, BlockPos home) {
        return new LifterRig(helper, player, home);
    }

    LifterRig build() {
        // A lift writes its chunks itself and goes no further when they can't be, so these are saved on a run that skips saves too.
        ChunkPos middle = new ChunkPos(home);
        ChunkPos.rangeClosed(middle, 1).forEach(chunk -> GameTestFilter.keepSaving(chunk.toLong()));
        clear();
        level.setBlock(home.east(3), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(home, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST), 3);
        ItemStack named = new ItemStack(Items.DIAMOND, DIAMONDS - 64);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("the rest"));
        Container chest = (Container) level.getBlockEntity(home);
        chest.setItem(3, new ItemStack(Items.DIAMOND, 64));
        chest.setItem(26, named);
        player.getInventory().clearContent();
        wear();
        return this;
    }

    /** Makes the chest the left half of a double one, with {@link #EMERALDS} in the other half, which stands north of it. */
    BlockPos pair() {
        BlockState left = level.getBlockState(home).setValue(ChestBlock.TYPE, ChestType.LEFT);
        BlockPos other = home.north();
        level.setBlock(home, left, 2);
        level.setBlock(other, left.setValue(ChestBlock.TYPE, ChestType.RIGHT), 3);
        ((Container) level.getBlockEntity(other)).setItem(5, new ItemStack(Items.EMERALD, EMERALDS));
        helper.assertTrue(whole().getContainerSize() == 54 && whole().countItem(Items.EMERALD) == EMERALDS, "no double chest at " + home);
        return other;
    }

    /** The chest at home as a screen or a funnel sees it, both halves of a double one. */
    Container whole() {
        BlockState state = level.getBlockState(home);
        return ChestBlock.getContainer((ChestBlock) state.getBlock(), state, level, home, true);
    }

    /** Whether the chest at {@code pos} is a single one that holds just the other half's emeralds. */
    boolean leftSingle(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(Blocks.CHEST) && state.getValue(ChestBlock.TYPE) == ChestType.SINGLE && level.getBlockEntity(pos) instanceof Container chest
                && chest.countItem(Items.EMERALD) == EMERALDS && chest.countItem(Items.DIAMOND) == 0;
    }

    /** Empties the place, chests first: one cleared by the next run with its contents in it would leave them lying about. */
    void clear() {
        for (BlockPos pos : BlockPos.betweenClosed(home.offset(-6, -6, -6), home.offset(6, 6, 9))) {
            if (!level.getBlockState(pos).isAir()) {
                level.removeBlockEntity(pos);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(home).inflate(24)).forEach(net.minecraft.world.entity.Entity::discard);
    }

    void wear() {
        Bodies.store(player, Bodies.preset(BuiltinBodies.DIVER).withSection(BACK, new ItemStack(ModItems.LIFTER_PACK.get())));
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        player.setData(ModAttachments.ENERGY, new EnergyData(energy.capacity(), energy.capacity(), false));
    }

    /** An empty hand's click at {@code at}, sneaking to lift. */
    void click(BlockPos at, boolean sneak) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(at));
        Lifters.use(player, sneak, null);
    }

    void lift() {
        click(home, true);
        helper.assertTrue(load() != null && level.getBlockState(home).isAir(), "not lifted: the pack has " + load() + ", the world " + level.getBlockState(home));
    }

    LifterLoad load() {
        return Lifters.load(Bodies.data(player).section(BACK));
    }

    /** The diamonds in what the pack carries. */
    int carried() {
        return diamonds(load());
    }

    static int diamonds(LifterLoad load) {
        int count = 0;
        if (load != null) {
            for (Tag item : load.saved().getCompound("block").getList("Items", Tag.TAG_COMPOUND)) {
                count += ((CompoundTag) item).getString("id").equals("minecraft:diamond") ? ((CompoundTag) item).getInt("count") : 0;
            }
        }
        return count;
    }

    /** The diamonds in the chest at {@code pos}, 0 where none stands. */
    int stored(BlockPos pos) {
        return level.getBlockEntity(pos) instanceof Container chest ? chest.countItem(Items.DIAMOND) : 0;
    }

    /** Every diamond in a chest within {@code reach} of its home, and the chests that hold them. */
    int standing(int reach, java.util.List<BlockPos> chests) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(home.offset(-reach, -reach, -reach), home.offset(reach, reach, reach))) {
            int here = level.isLoaded(pos) ? stored(pos) : 0;
            if (here > 0) {
                chests.add(pos.immutable());
            }
            count += here;
        }
        return count;
    }

    /** The items lying about, of any kind. */
    int loose() {
        return level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(home).inflate(24)).size();
    }

    CompoundTag saved(BlockPos pos) {
        BlockEntity block = level.getBlockEntity(pos);
        CompoundTag tag = block == null ? new CompoundTag() : block.saveWithId(level.registryAccess());
        // Its id is given at its first lift.
        tag.remove("neoforge:attachments");
        return tag;
    }

    void done() {
        clear();
        TestPlayers.remove(player);
        helper.succeed();
    }
}
