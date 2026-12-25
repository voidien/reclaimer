package com.voidreclaimer.shipcam;

import com.voidreclaimer.registry.ModBlockEntities;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A {@link WallScreenBlock}'s own data: a Video Screen's, and the picture its joined screen shows while no camera is on, the same in every screen of it. */
public class WallScreenBlockEntity extends VideoScreenBlockEntity {
    static final String PICTURE = "screen_picture";

    /** By name, so one this version does not have is kept as saved. */
    private String picture = WallPicture.ORBITS.id();

    public WallScreenBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WALL_SCREEN.get(), pos, state);
    }

    /** What it shows while no camera is on: nothing for a picture this version does not have. */
    public WallPicture picture() {
        WallPicture known = WallPicture.of(picture);
        return known == null ? WallPicture.OFF : known;
    }

    /** Shows the picture of that name on the whole joined screen. Server side. */
    public void showPicture(String id) {
        for (VideoScreenBlockEntity one : ScreenJoin.screensOf(this)) {
            if (one instanceof WallScreenBlockEntity screen && !screen.picture.equals(id)) {
                screen.picture = id;
                screen.setChanged();
                if (screen.level != null) {
                    screen.level.sendBlockUpdated(screen.worldPosition, screen.getBlockState(), screen.getBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Just set down and joined: the whole screen shows what most of the others showed. */
    void joinPicture() {
        Map<String, Long> shown = ScreenJoin.screensOf(this).stream().filter(one -> one != this && one instanceof WallScreenBlockEntity)
                .collect(Collectors.groupingBy(one -> ((WallScreenBlockEntity) one).picture, Collectors.counting()));
        shown.entrySet().stream().max(Map.Entry.<String, Long>comparingByValue().thenComparing(Map.Entry.comparingByKey())).ifPresent(most -> showPicture(most.getKey()));
    }

    @Override
    public Component readout() {
        return feed() != CameraRules.NO_ID ? super.readout()
                : Component.translatable("message.void_reclaimer.wall_screen.readout", wide(), high(), picture().label());
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        int first = lines.size();
        super.addMachineLines(lines);
        if (feed() == CameraRules.NO_ID) {
            lines.set(first, Component.translatable("goggles.void_reclaimer.wall_screen.picture", picture().label()).withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString(PICTURE, picture);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains(PICTURE, Tag.TAG_STRING)) {
            picture = tag.getString(PICTURE);
        }
    }
}
