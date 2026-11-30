package com.msdoggirl.dglib.capability;

import com.msdoggirl.dglib.DGLib;
import com.msdoggirl.dglib.network.SkinAppearance.Kind;
import com.msdoggirl.dglib.network.SkinAppearance.Layer;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = DGLib.MODID)
public class SkinData implements ICapabilitySerializable<CompoundTag> {
    public static final Capability<SkinData> CAPABILITY = CapabilityManager.get(new CapabilityToken<>() {});
    private LazyOptional<SkinData> holder = LazyOptional.of(() -> this);
    private List<Layer> layers = List.of();

    public List<Layer> layers() {
        return layers;
    }

    public void setLayers(List<Layer> layers) {
        this.layers = List.copyOf(layers);
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        return CAPABILITY.orEmpty(cap, holder);
    }

    @Override
    public CompoundTag serializeNBT() {
        ListTag entries = new ListTag();
        for (Layer layer : layers) {
            CompoundTag entry = new CompoundTag();
            entry.putString("kind", layer.kind().name());
            entry.putString("part", layer.part());
            entry.putString("path", layer.path());
            entry.putInt("tint", layer.tint());
            entries.add(entry);
        }
        CompoundTag tag = new CompoundTag();
        tag.put("layers", entries);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        List<Layer> restored = new ArrayList<>();
        ListTag entries = tag.getList("layers", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size() && restored.size() < 21; i++) {
            CompoundTag entry = entries.getCompound(i);
            try {
                Layer layer = new Layer(Kind.valueOf(entry.getString("kind")), entry.getString("part"),
                        entry.getString("path"), entry.getInt("tint"));
                if (layer.isValid()) restored.add(layer);
            } catch (IllegalArgumentException ignored) {
                // Skip unrecognized layer kinds while preserving the remaining selection.
            }
        }
        setLayers(restored);
    }

    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof ServerPlayer) {
            SkinData data = new SkinData();
            event.addCapability(new ResourceLocation(DGLib.MODID, "skin_swapper"), data);
            event.addListener(data::invalidate);
        }
    }

    private void invalidate() {
        holder.invalidate();
        // Forge can temporarily revive the original player during cloning.
        holder = LazyOptional.of(() -> this);
    }

    @SubscribeEvent
    public static void clonePlayer(PlayerEvent.Clone event) {
        if (!(event.getEntity() instanceof ServerPlayer)) return;
        var original = event.getOriginal();
        original.reviveCaps();
        try {
            original.getCapability(CAPABILITY).ifPresent(source ->
                    event.getEntity().getCapability(CAPABILITY).ifPresent(copy -> copy.setLayers(source.layers())));
        } finally {
            original.invalidateCaps();
        }
    }
}
