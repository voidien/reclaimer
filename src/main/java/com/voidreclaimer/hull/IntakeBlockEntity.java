package com.voidreclaimer.hull;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.voidreclaimer.Config;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustSources;
import com.voidreclaimer.discovery.WreckSurfacings;
import com.voidreclaimer.discovery.bloom.CloudBlooms;
import com.voidreclaimer.discovery.comet.CometTails;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dust.DustFluid;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.Ships;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * What an {@link IntakeBlock} scoops (the owner's answer of 2026-12-25: "a little dust into a tank it touches while a ship flies through a dust
 * cloud"). Once a second it looks how far it came with its mouth ahead, and puts that way's dust, by the cloud's density and
 * {@code dust.intakeScoop}, into a tank beside it; in a comet's tail Comet Dust, and the cloud's only where no tank takes that. A tank is one that offers dust ({@link DustSources#BLOCK}) or any that takes the dust fluid. The block it
 * lies on is asked first. It holds nothing itself, so nothing is saved, and what no tank takes stays in the cloud.
 */
public class IntakeBlockEntity extends BlockEntity implements IHaveGoggleInformation, MachineGoggles.Readout {
    /** Ticks between two looks. */
    static final int EVERY = 20;

    /** What it does, as its goggles and a computer read it: the end of a {@code goggles.void_reclaimer.intake.*} key. */
    public static final String NO_TANK = "no_tank", COVERED = "covered", NO_CLOUD = "no_cloud", STILL = "still", FULL = "full", SCOOPING = "scooping";

    private static final String STATUS = "intake_status", KIND = "dust_kind", RATE = "rate";

    @Nullable
    private Vec3 last;
    private long lastAt;
    /** Dust of {@link #kind} on its way into a fluid tank, less than a millibucket. */
    private float crumb;
    private String status = NO_CLOUD;
    @Nullable
    private ResourceLocation kind;
    private float rate;

    public IntakeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.INTAKE.get(), pos, state);
    }

    /** What it does, one of the words above. */
    public String status() {
        return status;
    }

    /** The kind it scoops now, or null when it scoops none. */
    @Nullable
    public ResourceLocation kind() {
        return kind;
    }

    /** Dust a second it put into its tank over the last look. */
    public float rate() {
        return rate;
    }

    /** Whether a tank is beside it now. */
    public boolean hasTank() {
        return level instanceof ServerLevel server && tank(server, IntakeBlock.mouth(getBlockState())) != null;
    }

    void serverTick(ServerLevel level) {
        long now = level.getGameTime();
        if ((now + worldPosition.asLong()) % EVERY == 0) {
            look(level, now);
        }
    }

    private void look(ServerLevel level, long now) {
        Vec3 at = Ships.worldCentre(level, worldPosition);
        // Its chunk was away between, or its ship is: how it came here is not known.
        Vec3 from = last != null && now - lastAt <= EVERY ? last : at;
        last = at;
        lastAt = now;
        if (at == null) {
            return;
        }
        Direction mouth = IntakeBlock.mouth(getBlockState());
        if (!level.getBlockState(worldPosition.relative(mouth)).getCollisionShape(level, worldPosition.relative(mouth)).isEmpty()) {
            tell(COVERED, null, 0f);
            return;
        }
        DustField field = DustField.of(level);
        DustField.Sample sample = field == null ? DustField.Sample.NONE : field.sample(at);
        double tail = CometTails.density(level, at);
        Tank tank = tank(level, mouth);
        if (tank == null || !sample.inCloud() && tail <= 0) {
            tell(tank == null ? NO_TANK : NO_CLOUD, null, 0f);
            return;
        }
        Vec3 ahead = Ships.inWorld(level, worldPosition, Vec3.atCenterOf(worldPosition).add(Vec3.atLowerCornerOf(mouth.getNormal())));
        Vec3 moved = at.subtract(from);
        float way = ahead == null ? 0f : IntakeScoop.dust(moved.length(), moved.dot(ahead.subtract(at)), 1, Config.INTAKE_SCOOP.get());
        if (way <= 0f) {
            tell(STILL, null, 0f);
            return;
        }
        if (tail > 0 && scooped(tank, DustKinds.COMET, (float) (way * tail))) {
            return;
        }
        // A cloud bloom thickens the cloud and a wreck surfacing thins it, as for a body (DustTicker).
        if (!sample.inCloud() || !scooped(tank, sample.cloud().kind(), (float) (way * CloudBlooms.boost(level, at, WreckSurfacings.thin(level, at, sample.density()))))) {
            tell(FULL, null, 0f);
        }
    }

    /** Whether {@code tank} took {@code dust} of {@code found}, or some of it. */
    private boolean scooped(Tank tank, ResourceLocation found, float dust) {
        float put = put(tank, found, dust);
        if (put > 0f) {
            tell(SCOOPING, found, put * 20 / EVERY);
        }
        return put > 0f;
    }

    /** A tank beside it: what takes dust as dust, or else as a fluid. */
    private record Tank(@Nullable DustSource dust, @Nullable IFluidHandler fluid) {}

    /** The tank beside it, the block it lies on asked first and the side its mouth is on never; null for none. */
    @Nullable
    private Tank tank(ServerLevel level, Direction mouth) {
        Direction under = getBlockState().getValue(IntakeBlock.FACING).getOpposite();
        Tank found = tankOn(level, under);
        for (Direction side : Direction.values()) {
            if (found != null) {
                return found;
            }
            found = side == under || side == mouth ? null : tankOn(level, side);
        }
        return found;
    }

    @Nullable
    private Tank tankOn(ServerLevel level, Direction side) {
        BlockPos at = worldPosition.relative(side);
        DustSource dust = level.getCapability(DustSources.BLOCK, at, side.getOpposite());
        if (dust != null) {
            return new Tank(dust, null);
        }
        IFluidHandler fluid = level.getCapability(Capabilities.FluidHandler.BLOCK, at, side.getOpposite());
        return fluid == null ? null : new Tank(null, fluid);
    }

    /** Puts {@code dust} of {@code found} into {@code tank}: how much of it went in, what is too little for a whole millibucket counted as in. */
    private float put(Tank tank, ResourceLocation found, float dust) {
        if (tank.dust != null) {
            return tank.dust.give(Map.of(found, dust), false) ? dust : 0f;
        }
        float all = dust + (found.equals(kind) ? crumb : 0f);
        FluidStack stack = DustFluid.stack(found, all);
        if (stack.isEmpty()) {
            FluidStack least = DustFluid.stack(found, DustFluid.dust(1) * 1.5f);
            if (tank.fluid.fill(least, IFluidHandler.FluidAction.SIMULATE) <= 0) {
                return 0f;
            }
            crumb = all;
            return dust;
        }
        int filled = tank.fluid.fill(stack, IFluidHandler.FluidAction.EXECUTE);
        if (filled <= 0) {
            return 0f;
        }
        crumb = filled == stack.getAmount() ? all - DustFluid.dust(filled) : 0f;
        return Math.min(dust, DustFluid.dust(filled) + crumb);
    }

    /** Keeps what it does now, and sends it to the clients when its goggles would say something else. */
    private void tell(String status, @Nullable ResourceLocation kind, float rate) {
        int before = MachineGoggles.shown(this::addMachineLines);
        this.status = status;
        this.kind = kind;
        this.rate = rate;
        if (level != null && MachineGoggles.shown(this::addMachineLines) != before) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        if (kind != null) {
            MachineGoggles.say(lines, ChatFormatting.GRAY, "intake." + SCOOPING, DustFluid.kindName(kind), String.format(Locale.ROOT, "%.1f", Math.max(0.1f, rate)));
        } else {
            MachineGoggles.say(lines, status.equals(NO_CLOUD) || status.equals(STILL) ? ChatFormatting.GRAY : ChatFormatting.GOLD, "intake." + status);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.putString(STATUS, status);
        tag.putFloat(RATE, rate);
        if (kind != null) {
            tag.putString(KIND, kind.toString());
        }
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains(STATUS)) {
            status = tag.getString(STATUS);
            rate = tag.getFloat(RATE);
            kind = tag.contains(KIND) ? ResourceLocation.tryParse(tag.getString(KIND)) : null;
        }
    }
}
