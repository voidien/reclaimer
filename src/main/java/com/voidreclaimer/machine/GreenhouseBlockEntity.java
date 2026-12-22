package com.voidreclaimer.machine;

import com.voidreclaimer.Config;
import com.voidreclaimer.dyson.MirroredLight;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SkyEra;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.registry.ModTags;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * A Greenhouse (oxygen, PR 2, 2026-11-19, the Oxygen Calls page as recommended): a glass dome over a planted bed that turns water and
 * sunlight on its top face into Oxygen Gas, for the Terraforming Spires. Nothing else runs it. Once a second it reads the light over it
 * as a Solar Panel does ({@link Sunlight}, its ship's turn aboard one) and makes {@code greenhouse.oxygen} mB in full sun, less in
 * dimmer light and, on Ruined Earth, by the sky era ({@link GreenhouseRules}). Pipes fill its water tank (plain or Purified Water,
 * {@code #void_reclaimer:greenhouse/water}) and drain its oxygen ({@link #fluids()}); a bucket does either by hand.
 */
public class GreenhouseBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, MachineGoggles.Readout {
    /** Ticks between looks at the light, each a second's work. */
    static final int SECOND = 20;

    private final FluidTank water = new FluidTank(Config.GREENHOUSE_TANK.getDefault(), stack -> stack.is(ModTags.GREENHOUSE_WATER)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final FluidTank oxygen = new FluidTank(Config.GREENHOUSE_TANK.getDefault(), stack -> stack.is(ModFluids.OXYGEN_GAS.source().get())) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final IFluidHandler handler = new Handler();
    /** The share of full output it worked at in its last second, 0 to 1; -1 until it first looks. */
    private float sun = -1f;
    /** The oxygen it made in its last second, in mB. */
    private int made;
    /** What the client was last sent, so an unchanged greenhouse sends nothing. */
    private int sent = -1;

    public GreenhouseBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GREENHOUSE.get(), pos, state);
    }

    /** What pipes see: water goes in, oxygen comes out. */
    public IFluidHandler fluids() {
        return handler;
    }

    public FluidTank waterTank() {
        return water;
    }

    public FluidTank oxygenTank() {
        return oxygen;
    }

    /** The share of full output it works at, 0 to 1, as of its last second. */
    public float sun() {
        return Math.max(0f, sun);
    }

    /** The oxygen it made in its last second, in mB: 0 in the dark, short of water, with its oxygen tank full or switched off. */
    public int made() {
        return made;
    }

    /** The oxygen it makes each second in full sun, in mB. */
    public int rate() {
        return Config.GREENHOUSE_OXYGEN.get();
    }

    public int capacity() {
        return Config.GREENHOUSE_TANK.get();
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, GreenhouseBlockEntity greenhouse) {
        if (level.getGameTime() % SECOND != 0 || !(level instanceof ServerLevel server)) {
            return;
        }
        greenhouse.work(server);
        int shown = java.util.Objects.hash(Math.round(greenhouse.sun() * 100f), greenhouse.made, greenhouse.water.getFluidAmount() / 100,
                greenhouse.oxygen.getFluidAmount() / 100);
        if (shown != greenhouse.sent) {
            greenhouse.sent = shown;
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    /** One second's work: reads the sun, then turns the second's water into oxygen. */
    public void work(ServerLevel server) {
        applyCapacity();
        sun = GreenhouseRules.sun(Sunlight.at(server, worldPosition), facing(server), planet(server));
        double light = MirroredLight.at(server);
        GreenhouseRules.Second second = Config.isEnabled("greenhouse")
                ? GreenhouseRules.second(sun, (int) Math.round(rate() * light), (int) Math.round(Config.GREENHOUSE_WATER.get() * light),
                        water.getFluidAmount(), oxygen.getSpace())
                : GreenhouseRules.Second.NONE;
        made = second.oxygen();
        if (made > 0) {
            water.drain(second.water(), IFluidHandler.FluidAction.EXECUTE);
            oxygen.fill(new FluidStack(ModFluids.OXYGEN_GAS.source().get(), made), IFluidHandler.FluidAction.EXECUTE);
        }
    }

    /** How its top faces the sky: 1 in the world, and by its ship's turn aboard one, as a Solar Panel reads it. */
    private float facing(ServerLevel server) {
        var ship = com.voidreclaimer.ship.Ships.shipAt(server, worldPosition);
        return ship == null ? 1f
                : SolarPanelRules.facing(com.voidreclaimer.ship.Ships.orientation(ship).transform(new org.joml.Vector3d(0, 1, 0)).y);
    }

    /** How much faster the swarm's mirrored light makes it work on Ruined Earth, water and oxygen both ({@link MirroredLight}); 1 anywhere else. */
    public double mirroredLight() {
        return level instanceof ServerLevel server ? MirroredLight.at(server) : 1.0;
    }

    /** Ruined Earth's share by its sky era; 1 anywhere else. */
    private static float planet(ServerLevel server) {
        return server.dimension().equals(RuinedEarth.DIMENSION)
                ? GreenhouseRules.planet(SkyEra.of(server), Config.GREENHOUSE_EARTH_RUINED.get(), Config.GREENHOUSE_EARTH_HEALING.get())
                : 1f;
    }

    /** The tank size is a config value, which isn't loaded when the block entity is constructed. */
    private void applyCapacity() {
        int capacity = capacity();
        if (water.getCapacity() != capacity) {
            water.setCapacity(capacity);
            oxygen.setCapacity(capacity);
        }
    }

    /** What a right-click says. */
    public Component readout() {
        return Component.translatable("message.void_reclaimer.greenhouse.state", made, water.getFluidAmount(), oxygen.getFluidAmount(), capacity())
                .withStyle(made > 0 ? ChatFormatting.GREEN : ChatFormatting.GRAY);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        for (Component line : goggleLines()) {
            tooltip.add(Component.literal("    ").append(line));
        }
        return true;
    }

    /** The goggle lines without their title, for Jade, which has the block's name already. */
    @Override
    public void addMachineLines(List<Component> lines) {
        List<Component> all = goggleLines();
        lines.addAll(all.subList(1, all.size()));
    }

    /** The goggle lines: a title, the sun and what it makes, or why it makes nothing, then the two tanks. */
    public List<Component> goggleLines() {
        List<Component> lines = new java.util.ArrayList<>();
        lines.add(Component.translatable("block.void_reclaimer.greenhouse"));
        if (!Config.isEnabled("greenhouse")) {
            lines.add(Component.translatable("goggles.void_reclaimer.thruster.off").withStyle(ChatFormatting.GOLD));
        } else if (sun() <= 0f) {
            lines.add(Component.translatable("goggles.void_reclaimer.greenhouse.dark").withStyle(ChatFormatting.GOLD));
        } else if (made <= 0 && oxygen.getFluidAmount() >= capacity()) {
            lines.add(Component.translatable("goggles.void_reclaimer.greenhouse.oxygen_full").withStyle(ChatFormatting.GOLD));
        } else if (made <= 0 && water.getFluidAmount() < Config.GREENHOUSE_WATER.get()) {
            lines.add(Component.translatable("goggles.void_reclaimer.greenhouse.no_water").withStyle(ChatFormatting.GOLD));
        } else {
            lines.add(Component.translatable("goggles.void_reclaimer.greenhouse.sunlight", Math.round(sun() * 100f), made).withStyle(ChatFormatting.GRAY));
        }
        if (sun() > 0f) {
            Sunlight.sayShaded(lines, level, worldPosition);
        }
        MachineGoggles.tank(lines, Component.translatable("goggles.void_reclaimer.water"), water.getFluid(), capacity());
        MachineGoggles.tank(lines, Component.translatable("goggles.void_reclaimer.oxygen"), oxygen.getFluid(), capacity());
        return lines;
    }

    /** The client gets what the goggles show: the sun, what it made and the tanks. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.putFloat("sun", sun());
        tag.putInt("made", made);
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        sun = tag.getFloat("sun");
        made = tag.getInt("made");
    }

    /** Every update after the first reaches a client here, not through {@link #handleUpdateTag}: it reads what that reads. */
    @Override
    public void onDataPacket(net.minecraft.network.Connection connection, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("water", water.writeToNBT(registries, new CompoundTag()));
        tag.put("oxygen", oxygen.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        water.readFromNBT(registries, tag.getCompound("water"));
        oxygen.readFromNBT(registries, tag.getCompound("oxygen"));
    }

    /** Broken, it keeps its tanks on its item (the loot table copies this), water then oxygen, as the Electrolyzer does. */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!water.isEmpty() || !oxygen.isEmpty()) {
            components.set(com.voidreclaimer.registry.ModDataComponents.TANKS.get(), List.of(water.getFluid().copy(), oxygen.getFluid().copy()));
        }
    }

    /** Placed from an item that kept its tanks, it has them again. */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        List<FluidStack> tanks = input.get(com.voidreclaimer.registry.ModDataComponents.TANKS.get());
        if (tanks != null) {
            FluidTank[] mine = {water, oxygen};
            for (int i = 0; i < Math.min(tanks.size(), mine.length); i++) {
                mine[i].setFluid(tanks.get(i).copy());
            }
        }
    }

    /** Tank 0 takes water only; tank 1 gives out oxygen only. */
    private final class Handler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        private FluidTank tank(int index) {
            return index == 0 ? water : oxygen;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank(tank).getFluid();
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank(tank).getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && water.isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return water.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return oxygen.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return oxygen.drain(maxDrain, action);
        }
    }
}
