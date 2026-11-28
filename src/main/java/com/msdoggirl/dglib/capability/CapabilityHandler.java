package com.msdoggirl.dglib.capability;

import com.msdoggirl.dglib.DGLib;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import java.util.function.Supplier;

public class CapabilityHandler {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, DGLib.MODID);
    public static final Supplier<AttachmentType<GlowData>> GLOW_DATA = ATTACHMENTS.register("glow_data",
            () -> AttachmentType.builder(GlowData::new).serialize(CompoundTag.CODEC.xmap(tag -> {
                GlowData data = new GlowData();
                data.deserializeNBT(tag);
                return data;
            }, GlowData::serializeNBT)).build());
}
