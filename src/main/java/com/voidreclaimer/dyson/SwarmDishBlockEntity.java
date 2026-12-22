package com.voidreclaimer.dyson;

import com.voidreclaimer.Config;
import com.voidreclaimer.machine.Sunlight;
import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * A Swarm Dish (the owner's answers of 2026-12-06, rows n1206d-swarm-power, n1206d-swarm-tier1 and n1206f-swarm-dish-power): while it
 * sees the sun, it takes its even share of the swarm's power ({@link SwarmDishes}) into a {@code dyson.dishBuffer} buffer, and each tick
 * pushes what it holds into every touching block that takes Forge Energy; cables can pull from it too. It sees the sun when sky light
 * reaches it ({@link Sunlight#at}, read once a second as a Solar Panel does): a block or a hull overhead puts it in the dark, and a dark
 * dish takes no share and is not counted. Nothing from outside can be put in.
 */
public class SwarmDishBlockEntity extends BlockEntity {
    private static final String ENERGY = "energy";
    private final IEnergyStorage energy = new Energy();
    private final com.voidreclaimer.energy.NeighbourEnergy neighbours = new com.voidreclaimer.energy.NeighbourEnergy(this);
    private int stored;
    /** Whether it saw the sun at its last look; false until it first looks. */
    private boolean seesSun;
    private boolean looked;
    /** What it took in its last tick. */
    private int made;

    public SwarmDishBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SWARM_DISH.get(), pos, state);
    }

    /** Forge Energy out: cables can pull it; nothing goes in. */
    public IEnergyStorage energy() {
        return energy;
    }

    public int storedEnergy() {
        return stored;
    }

    public int energyCapacity() {
        return Config.DYSON_DISH_BUFFER.get();
    }

    /** Whether it sees the sun, as it last looked. */
    public boolean seesSun() {
        return seesSun;
    }

    /** Forge Energy it took in its last tick: its share of the swarm's power while it sees the sun. */
    public int generation() {
        return made;
    }

    /** Looks at the sky again; its tick does once a second. */
    public void refresh() {
        if (level != null && !level.isClientSide()) {
            seesSun = Sunlight.at(level, worldPosition) > 0;
            looked = true;
        }
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, SwarmDishBlockEntity dish) {
        if (!dish.looked || Sunlight.looksNow(level.getGameTime(), pos)) {
            dish.refresh();
        }
        int before = dish.stored;
        dish.made = dish.seesSun ? SwarmDishes.share() : 0;
        if (dish.seesSun) {
            SwarmDishes.seeing(dish);
        }
        dish.stored = SwarmDishRules.charge(dish.stored, dish.made, dish.energyCapacity());
        dish.push();
        if (dish.stored != before) {
            dish.setChanged();
        }
    }

    /** Hands what it holds to every touching block that takes Forge Energy. */
    private void push() {
        for (Direction side : Direction.values()) {
            if (stored <= 0) {
                return;
            }
            IEnergyStorage target = neighbours.get(side);
            if (target != null && target.canReceive()) {
                stored -= Math.max(0, Math.min(stored, target.receiveEnergy(stored, false)));
            }
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        neighbours.drop();
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        neighbours.drop();
    }

    /** What a right-click says. */
    public Component readout() {
        if (!seesSun) {
            return Component.translatable("message.void_reclaimer.swarm_dish.dark", stored, energyCapacity()).withStyle(ChatFormatting.GRAY);
        }
        int sharing = Math.max(1, SwarmDishes.sharing());
        return Component.translatable(sharing == 1 ? "message.void_reclaimer.swarm_dish.state_one" : "message.void_reclaimer.swarm_dish.state", made, sharing, stored, energyCapacity())
                .withStyle(made > 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(ENERGY, stored);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stored = Math.max(0, tag.getInt(ENERGY));
    }

    private final class Energy implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            return 0;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            int taken = Math.max(0, Math.min(maxExtract, stored));
            if (!simulate && taken > 0) {
                stored -= taken;
                setChanged();
            }
            return taken;
        }

        @Override
        public int getEnergyStored() {
            return stored;
        }

        @Override
        public int getMaxEnergyStored() {
            return energyCapacity();
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return false;
        }
    }
}
